import React, { useState } from 'react';
import type { Notice, NoticeFeedback } from '../types';
import { NoticeLink } from '../NoticeLink.tsx';
import { formatPublished, safeSourceUrl } from '../display.ts';
import { BUCKET_TABS, formatDeadline, splitByBucket, type BucketRow, type TabBucket } from '../noticeBuckets.ts';
import { RecommendationProgress } from '../components/RecommendationProgress';
import { recommendationActive, type RecommendationProgress as Progress } from '../recommendationProgress';
import {
  EmptyState, LoadState, PageHeading, PageLink, PreferenceSummary, Reason, type PageProps,
} from '../components/common.tsx';

/**
 * P-02 맞춤 공지: 원문을 열면 그 공지에 연결된 모든 버전의 알림을 읽음 처리한다.
 * 공지에 추천 분류(bucket)가 있으면 분류 탭으로 나눠 보여 준다. 없으면 기존 목록 그대로다.
 */
/** 피드백 버튼. 같은 버튼을 다시 누르면 취소한다. 저장만 하고 목록에서 숨기지 않는다. */
const FEEDBACK_BUTTONS: { value: NoticeFeedback; label: string }[] = [
  { value: 'helpful', label: '도움돼요' },
  { value: 'not_relevant', label: '관련 없어요' },
];

export function NoticesPage(props: PageProps & {
  notices: Notice[]; hasMore?: boolean; totalCount?:number;loadMore?:()=>Promise<unknown>;refresh?:()=>Promise<unknown>;requestRefresh?:()=>Promise<unknown>; readByNotice: (noticeId: string) => Promise<void>;
  setFeedback?: (noticeId: string, feedback: NoticeFeedback | null) => Promise<unknown>;
  recommendationProgress?: Progress | null; recommendationError?: string | null;
}) {
  const { ready, navLink, readOnce, notices, readByNotice, hasMore = false, setFeedback, pending } = props;
  // D-2·D-3b: 선택한 탭과 '지난 공지 포함'은 화면 안에서만 기억한다.
  const [tab, setTab] = useState<TabBucket>('recommend');
  const [includePast, setIncludePast] = useState(false);
  const progress = props.recommendationProgress ?? null;
  const analysing = recommendationActive(progress);
  const requestUnavailable = analysing || progress?.state === 'blocked' || !!props.recommendationError;
  const view = splitByBucket(notices, includePast);

  function row({ notice: n, closed, itemsLabel }: BucketRow) {
    const url = safeSourceUrl(n.sourceUrl);
    const published = formatPublished(n.publishedAt);
    const title = n.title?.trim() || '제목 없음';
    const deadline = formatDeadline(n.deadline);
    const items = n.checkItems?.filter(item => item?.trim()) ?? [];
    return (
      <li key={n.id} className="hw-row">
        <p className="hw-meta">
          {closed && <span className="hw-closed">마감</span>}
          {n.category?.trim() && <span className="hw-topic">{n.category}</span>}
          <span>{n.department?.trim() || '출처 알 수 없음'}</span>
          <span>{published ? <>게시 <time dateTime={n.publishedAt}>{published}</time></> : '게시일 알 수 없음'}</span>
          {deadline && <span>마감 <time dateTime={n.deadline ?? undefined}>{deadline}</time></span>}
        </p>
        <h3 className="hw-title-wrap">
          {url ? (
            <NoticeLink className="hw-title" href={url}
              onOpen={() => readOnce(`notice:${n.id}`, () => readByNotice(n.id))}>{title}</NoticeLink>
          ) : <span className="hw-title">{title}</span>}
        </h3>
        {!url && <p className="hw-warn">원문 링크를 확인할 수 없어요.</p>}
        <Reason text={n.reason} />
        {items.length > 0 && (
          <div className="hw-check-items">
            <p>{itemsLabel}</p>
            <ul>{items.map((item, i) => <li key={i}>{item}</li>)}</ul>
          </div>
        )}
        {n.tags?.length > 0 && <p className="hw-tags">{n.tags.map(t => `#${t}`).join(' ')}</p>}
        {setFeedback && (
          <div className="hw-feedback" role="group" aria-label={`${title} 피드백`}>
            {FEEDBACK_BUTTONS.map(b => {
              const on = n.myFeedback === b.value;
              return (
                <button key={b.value} className="hw-filter" aria-pressed={on} disabled={pending.has(`feedback:${n.id}`)}
                  onClick={() => readOnce(`feedback:${n.id}`, () => setFeedback(n.id, on ? null : b.value))}>
                  {b.label}
                </button>
              );
            })}
          </div>
        )}
      </li>
    );
  }

  const plainRows = (list: Notice[]) => list.map(notice => row({ notice, closed: false, itemsLabel: '참고 사항' }));
  const emptyAll = (
    <EmptyState title="아직 추천된 공지가 없어요" description="관심 조건을 설정하거나 나중에 다시 확인해 보세요."
      action={<PageLink className="hw-button" page="preferences" navLink={navLink}>관심 조건 설정</PageLink>} />
  );

  const current = view.tabs[tab];
  const shownCount = view.hasBuckets ? current.length + view.closedGroup.length : notices.length;
  const currentTab = BUCKET_TABS.find(t => t.id === tab)!;

  function bucketList() {
    if (current.length === 0 && view.closedGroup.length === 0) {
      return (
        <EmptyState title={currentTab.empty} description="다른 탭을 보거나 지난 공지를 함께 확인해 보세요."
          action={<PageLink className="hw-button" page="preferences" navLink={navLink}>관심 조건 설정</PageLink>} />
      );
    }
    return (
      <>
        {current.length > 0 && <ul className="hw-rows">{current.map(row)}</ul>}
        {view.closedGroup.length > 0 && (
          <section aria-label="마감된 공지">
            <h2 className="hw-group-title">마감된 공지</h2>
            <ul className="hw-rows">{view.closedGroup.map(row)}</ul>
          </section>
        )}
      </>
    );
  }

  return (
    <>
      <PageHeading headingRef={props.headingRef} title="맞춤 공지"
        lead="관심 조건에 맞는 공지를 모았어요. 신청 전에는 원문을 확인해 주세요." />
      {props.banners}
      <div className="hw-layout">
        <section className="hw-list-panel" aria-label="맞춤 공지 목록">
          <div className="hw-list-toolbar">
            {ready && view.hasBuckets ? (
              <div className="hw-filters" role="group" aria-label="추천 분류">
                {BUCKET_TABS.map(t => (
                  <button key={t.id} className="hw-filter" aria-pressed={tab === t.id} onClick={() => setTab(t.id)}>
                    {t.label} {view.tabs[t.id].length}
                  </button>
                ))}
              </div>
            ) : <span className="hw-total">게시일 최신순</span>}
            <span className="hw-toolbar-end">
              {ready && view.hasBuckets && (
                <label className="hw-check">
                  <input type="checkbox" checked={includePast} onChange={e => setIncludePast(e.target.checked)} />
                  지난 공지 포함
                </label>
              )}
              {/* 추천 쪽이 전체 개수를 주지 않아, 더 있으면 받은 개수 뒤에 +를 붙인다. */}
              <span className="hw-total">표시 {ready ? shownCount : '—'}건{ready && props.totalCount!==undefined?' / 전체 '+props.totalCount+'건':''}</span>
              {ready && props.refresh && <button className="hw-button" disabled={pending.has('notice-refresh')} onClick={()=>readOnce('notice-refresh',props.refresh!)}>{pending.has('notice-refresh') ? '목록 불러오는 중…' : '목록 새로고침'}</button>}
              {ready && props.requestRefresh && <button className="hw-button" disabled={pending.has('recommendation-refresh') || requestUnavailable} onClick={()=>readOnce('recommendation-refresh',props.requestRefresh!)}>{analysing ? '추천 확인 중…' : '새 추천 요청'}</button>}
            </span>
          </div>
          {ready && <RecommendationProgress progress={progress} error={props.recommendationError} compact={notices.length > 0} />}
          {LoadState(props) ?? (notices.length === 0 ? (progress || props.recommendationError ? null : emptyAll)
            : view.hasBuckets ? bucketList() : <ul className="hw-rows">{plainRows(notices)}</ul>)}
          {ready && hasMore && props.loadMore && <button className="hw-button" disabled={pending.has('notice-more')} onClick={()=>readOnce('notice-more',props.loadMore!)}>더 보기</button>}
        </section>
        <PreferenceSummary navLink={navLink} conditions={props.conditions}
          info="원문을 열면 같은 공지에 대한 알림도 모두 읽음으로 표시돼요." />
      </div>
    </>
  );
}
