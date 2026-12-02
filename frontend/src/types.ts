export interface Notice {
  id: string; title: string; category: string; department: string; publishedAt: string;
  sourceUrl: string; reason?: string | null; tags: string[];
  /** 추천 분류(제안, B 미합의). recommend·review·ineligible·past. 없으면 분류 없이 표시 */
  bucket?: string | null;
  /** 확인할 내용 또는 충족하지 못한 조건(사람이 읽는 문장) */
  checkItems?: string[] | null;
  /** 마감일 YYYY-MM-DD */
  deadline?: string | null;
  /** past일 때 마감 전 분류(제안, 필드 이름 B 미합의) */
  originalBucket?: string | null;
  /** 공지 버전(A content_hash) */
  noticeVersion?: string | null;
  /** 내 피드백. 없으면 null */
  myFeedback?: NoticeFeedback | null;
}
/** 맞춤 공지 피드백 값: 도움돼요 / 관련 없어요 */
export type NoticeFeedback = 'helpful' | 'not_relevant';
export interface Notification {
  id: string; noticeId: string; noticeVersion?: string; createdAt: string; readAt: string | null;
  notice?: Notice | null; reason?: string | null;
}
/** 맞춤 공지 한 페이지. 추천 쪽이 전체 개수를 주지 않아 더 있는지만 안다. */
export interface NoticePage { items: Notice[]; hasMore: boolean; nextCursor?:string|null;totalCount?:number }
export interface ReadResult { id?: string; readAt?: string; updatedCount?: number; persisted: boolean }
export interface NoticeService {
  getNotices(): Promise<Notice[]>; getNotifications(): Promise<Notification[]>;
  markRead(id: string): Promise<ReadResult>; markReadByNotice(id: string): Promise<ReadResult>;
  /** 첫 페이지와 더 있는지 여부. 없으면 getNotices를 쓰고 더 없음으로 본다. */
  getNoticePage?(cursor?:string): Promise<NoticePage>;
  /** 추천 다시 계산 요청(서비스 진입 시). 202는 등록이며 완료가 아니다. */
  requestRecommendationRefresh?(): Promise<void>;
  getRecommendationProgress?(signal?: AbortSignal): Promise<import('./recommendationProgress').RecommendationProgress>;
  /** 피드백 저장(값) 또는 취소(null). 서버가 확정한 값을 돌려준다. */
  setNoticeFeedback?(noticeId: string, feedback: NoticeFeedback | null): Promise<NoticeFeedback | null>;
}
export type RequestApi = (url: string, options?: RequestInit) => Promise<Response>;
export interface ResponseAdapter {
  unwrap(body: unknown): unknown;
  error(body: unknown, fallback: string): Error;
}
export type TokenProvider = (options: { forceRefresh: boolean }) => Promise<string>;
export interface HostIntegration {
  tokenProvider: TokenProvider;
  responseAdapter: ResponseAdapter;
  subscribeAuthChange(listener: () => void): () => void;
}
declare global { interface Window { haksapickHost?: HostIntegration } }
