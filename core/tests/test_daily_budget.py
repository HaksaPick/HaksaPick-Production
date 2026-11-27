from datetime import datetime, timedelta, timezone
from fastapi.testclient import TestClient
from app.llm.budget import DailyBudget
from app.main import create_app


def test_paid_dialogue_disabled_by_default(monkeypatch):
    monkeypatch.delenv("HAKSAPICK_PAID_ENABLED", raising=False)
    monkeypatch.setenv("HAKSAPICK_CORE_INTERNAL_TOKEN", "test-only-token")
    with TestClient(create_app()) as client:
        response = client.post("/internal/haksapick/interpret",
            headers={"X-HaksaPick-Internal-Token": "test-only-token"},
            json={"message": "안녕", "preference_version": 0})
    assert response.status_code == 503
    assert response.json()["detail"] == "paid_dialogue_disabled"


def test_daily_budget_is_shared_until_korean_midnight(monkeypatch):
    monkeypatch.setenv("HAKSAPICK_DAILY_MAX_CALLS", "2")
    monkeypatch.setenv("HAKSAPICK_DAILY_BUDGET_USD", "1")
    now = [datetime(2026, 11, 27, 14, 59, tzinfo=timezone.utc)]
    budget = DailyBudget(lambda: now[0])
    first = budget.current()
    first.reserve()
    assert budget.current() is first
    assert budget.current().snapshot()["attempts"] == 1
    now[0] += timedelta(minutes=2)
    second = budget.current()
    assert second is not first and second.snapshot()["attempts"] == 0
    assert first.snapshot()["attempts"] == 1
