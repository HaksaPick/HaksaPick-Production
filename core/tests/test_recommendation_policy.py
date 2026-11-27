from datetime import datetime, timezone

import pytest
from pydantic import ValidationError

from app.notice.analysis import analyze_notice
from app.notice.recommendation import apply_policy, recommendation_sort_key, RecommendationError
from app.schemas.notice import NoticeInput, NoticeInterpretation
from app.schemas.recommendation import RecommendationInput, RecommendationJudgment

NOW = datetime(2026, 11, 26, tzinfo=timezone.utc)
TITLE = {"field": "title", "quote": "현장실습 모집"}
REQ = {"field": "content", "quote": "3학년 이상 재학생"}
DATE = {"field": "content", "quote": "2026년 12월 1일"}


class MockInterpreter:
    def interpret(self, notice):
        return NoticeInterpretation.model_validate({
            "notice_id": notice.notice_id, "kind": "application", "kind_evidence": [TITLE],
            "eligibility_kind": "stated",
            "requirements": [{"text": REQ["quote"], "evidence": [REQ]}],
            "deadline": {"kind": "specified", "date": "2026-12-01",
                         "raw_text": DATE["quote"], "evidence": [DATE]},
        })


def inputs(extra=(), source=True):
    notice = NoticeInput(notice_id="n", title=TITLE["quote"],
                         content="지원 대상: 3학년 이상 재학생\n신청 마감: 2026년 12월 1일",
                         source_url="https://example.edu/n" if source else None)
    return RecommendationInput(
        notice=notice, analysis=analyze_notice(notice, MockInterpreter()), preference_version=3,
        confirmed_preferences={"conditions": [
            {"condition_id": "i", "polarity": "include", "strength": "required", "text": "현장실습"},
            *extra]},
        academic_profile={"year": 4, "enrollment_status": "enrolled"},
    )


def judgment(**changes):
    raw = dict(notice_id="n", relevance="high", relevance_reason="관심 일치",
               relevance_evidence=[TITLE], eligibility="met_stated_requirements",
               eligibility_reason="학년 재학 조건 충족", eligibility_evidence=[REQ],
               profile_fields=["year", "enrollment_status"], condition_conflict=False,
               conditions=[{"condition_id": "i", "match": "matched", "reason": "주제 일치",
                            "evidence": [TITLE]}])
    raw.update(changes)
    return RecommendationJudgment.model_validate(raw)


def test_recommend_and_no_mutation():
    req = inputs()
    before = req.model_dump_json()
    result = apply_policy(req, judgment(), NOW)
    assert result.primary_bucket == "recommend"
    assert result.required_include_match
    assert result.preference_version == 3
    assert result.source_url == req.notice.source_url
    assert req.model_dump_json() == before


@pytest.mark.parametrize("eligibility,bucket", [
    ("unknown", "review"), ("unmet", "ineligible"),
])
def test_relevance_separate_from_eligibility(eligibility, bucket):
    result = apply_policy(inputs(), judgment(eligibility=eligibility), NOW)
    assert result.relevance == "high"
    assert result.primary_bucket == bucket


def test_past_retains_unmet_reason():
    r = apply_policy(inputs(), judgment(eligibility="unmet"),
                     datetime(2026, 12, 2, tzinfo=timezone.utc))
    assert r.primary_bucket == "past"
    assert {"deadline_past", "eligibility_unmet"} <= set(r.reason_codes)


def test_date_only_today_is_uncertain():
    r = apply_policy(inputs(), judgment(), datetime(2026, 12, 1, tzinfo=timezone.utc))
    assert r.deadline_status == "unknown"
    assert r.primary_bucket == "review"


@pytest.mark.parametrize("strength,match,conflict,bucket", [
    ("required", "matched", False, "excluded"),
    ("preferred", "matched", False, "recommend"),
    ("required", "unknown", False, "review"),
    ("required", "matched", True, "review"),
])
def test_exclusion_semantics(strength, match, conflict, bucket):
    req = inputs([{"condition_id": "e", "polarity": "exclude",
                   "strength": strength, "text": "현장실습 모집"}])
    raw = judgment().model_dump()
    raw["conditions"] = [*raw["conditions"],
                         {"condition_id": "e", "match": match, "reason": "범위 판단",
                          "evidence": [TITLE]}]
    raw["condition_conflict"] = conflict
    result = apply_policy(req, RecommendationJudgment.model_validate(raw), NOW)
    assert result.primary_bucket == bucket
    if strength == "preferred":
        assert recommendation_sort_key(result) > recommendation_sort_key(
            apply_policy(inputs(), judgment(), NOW))


def test_missing_source_reviews():
    assert apply_policy(inputs(source=False), judgment(), NOW).primary_bucket == "review"


@pytest.mark.parametrize("changes,error", [
    ({"notice_id": "other"}, "judgment_notice_mismatch"),
    ({"conditions": []}, "condition_coverage_mismatch"),
    ({"conditions": [{"condition_id": "invented", "match": "unknown", "reason": "불명"}]},
     "condition_coverage_mismatch"),
    ({"relevance_evidence": [{"field": "title", "quote": "없는 근거"}]},
     "judgment_evidence_not_in_source"),
    ({"profile_fields": ["completed_credits"]}, "missing_profile_fact"),
    ({"eligibility_evidence": [TITLE]}, "eligibility_requirement_evidence_required"),
    ({"relevance": "low"}, "relevance_condition_conflict"),
])
def test_unsafe_judgment_rejected(changes, error):
    with pytest.raises(RecommendationError, match=error):
        apply_policy(inputs(), judgment(**changes), NOW)


def test_model_cannot_supply_bucket_or_db_operation():
    with pytest.raises(ValidationError):
        judgment(primary_bucket="recommend", operation="delete")


def test_stale_analysis_rejected():
    req = inputs()
    changed = req.model_copy(update={"notice": req.notice.model_copy(update={"version": "2"})})
    with pytest.raises(RecommendationError, match="analysis_source_mismatch"):
        apply_policy(changed, judgment(), NOW)


def test_required_include_is_not_a_global_exclusive_filter():
    req = inputs([{"condition_id": "p", "polarity": "include", "text": "실습"}])
    raw = judgment().model_dump()
    raw["conditions"] = [
        {"condition_id": "i", "match": "not_matched", "reason": "불일치", "evidence": [TITLE]},
        {"condition_id": "p", "match": "matched", "reason": "관련", "evidence": [TITLE]}]
    r = apply_policy(req, RecommendationJudgment.model_validate(raw), NOW)
    assert r.primary_bucket == "recommend"
    assert not r.required_include_match


def test_required_include_unknown_is_not_exclusion():
    raw = judgment().model_dump()
    raw["conditions"] = [{"condition_id": "i", "match": "unknown",
                          "reason": "확인 필요", "evidence": []}]
    raw["relevance"] = "unknown"
    result = apply_policy(inputs(), RecommendationJudgment.model_validate(raw), NOW)
    assert result.exclusion_match == "none"
    assert result.primary_bucket == "review"
    assert "condition_uncertain" in result.reason_codes


@pytest.mark.parametrize("phrase,claimed_date", [
    ("12월 1일", "2026-12-01"),
    ("2026년 12월 1일", "2026-12-02"),
    ("2026년 11월 28일 ~ 2026년 12월 1일", "2026-12-01"),
])
@pytest.mark.parametrize("adapter_name", ["langchain", "sdk"])
def test_provider_unsupported_deadline_downgrades_to_review_without_inference(
        monkeypatch, phrase, claimed_date, adapter_name):
    from app.llm.budget import LocalBudget
    from app.notice.claude import LangChainClaudeNoticeInterpreter, DirectClaudeNoticeInterpreter
    from app.notice.analysis import validate_interpretation, NoticeAnalysisError

    req = inputs()
    notice = req.notice.model_copy(update={
        "content": "지원 대상: 3학년 이상 재학생\n신청 마감: " + phrase})
    raw = MockInterpreter().interpret(notice).model_dump(mode="json")
    raw["deadline"] = {"kind": "specified", "date": claimed_date,
                       "local_time": None, "raw_text": phrase,
                       "evidence": [{"field": "content", "quote": phrase}]}
    # The strict validation boundary still rejects the original claim.
    with pytest.raises(NoticeAnalysisError, match="deadline_date_not_supported"):
        validate_interpretation(notice, NoticeInterpretation.model_validate(raw))
    adapter = {"langchain": LangChainClaudeNoticeInterpreter,
               "sdk": DirectClaudeNoticeInterpreter}[adapter_name]
    interpreter = adapter(budget=LocalBudget(2, 1_000_000))
    monkeypatch.setattr(interpreter, "_invoke", lambda context: (raw, 100, 100, None))
    analysis = analyze_notice(notice, interpreter)
    deadline = analysis.interpretation.deadline
    assert deadline.kind == "unknown"
    assert deadline.date is None and deadline.local_time is None
    assert deadline.raw_text == phrase
    assert analysis.interpretation.requirements[0].text == REQ["quote"]
    result = apply_policy(req.model_copy(update={"notice": notice, "analysis": analysis}),
                          judgment(), NOW)
    assert result.primary_bucket == "review"
    assert result.deadline_status == "unknown"
    assert "deadline_unknown" in result.reason_codes


def test_provider_deadline_downgrade_does_not_accept_fabricated_evidence(monkeypatch):
    from app.llm.budget import LocalBudget
    from app.notice.claude import LangChainClaudeNoticeInterpreter
    from app.notice.analysis import NoticeAnalysisError

    notice = inputs().notice
    raw = MockInterpreter().interpret(notice).model_dump(mode="json")
    raw["deadline"] = {"kind": "specified", "date": "2026-12-02",
                       "local_time": None, "raw_text": "12월 2일",
                       "evidence": [{"field": "content", "quote": "12월 2일"}]}
    interpreter = LangChainClaudeNoticeInterpreter(budget=LocalBudget(2, 1_000_000))
    monkeypatch.setattr(interpreter, "_invoke", lambda context: (raw, 100, 100, None))
    with pytest.raises(NoticeAnalysisError, match="evidence_not_in_source"):
        analyze_notice(notice, interpreter)


def test_provider_supported_deadline_remains_specified(monkeypatch):
    from app.llm.budget import LocalBudget
    from app.notice.claude import LangChainClaudeNoticeInterpreter

    req = inputs()
    raw = MockInterpreter().interpret(req.notice).model_dump(mode="json")
    interpreter = LangChainClaudeNoticeInterpreter(budget=LocalBudget(2, 1_000_000))
    monkeypatch.setattr(interpreter, "_invoke", lambda context: (raw, 100, 100, None))
    analysis = analyze_notice(req.notice, interpreter)
    assert analysis.interpretation.deadline == req.analysis.interpretation.deadline
