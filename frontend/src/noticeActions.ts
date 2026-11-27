import type { Notice, NoticeFeedback, NoticePage, Notification, NoticeService, ReadResult } from './types';
export function createNoticeActions(service: NoticeService, {
  setNotices, setAlerts, setStatus, setMessage, setSyncError = () => {}, setNoticesHasMore = () => {}, setNoticesTotal=()=>{},
}: { setNotices: (value: Notice[]) => void; setAlerts: (value: Notification[]) => void; setStatus: (value: string) => void; setMessage: (value: string) => void; setSyncError?: (value: string) => void; setNoticesHasMore?: (value: boolean) => void;setNoticesTotal?:(value:number|undefined)=>void }) {
  let alertsRequest = 0;
  let noticesRequest = 0;
  let readRequest = 0;
  let refreshing = false;
  let refreshPending = false;
  let lifecycle = 0;
  let loading = false;
  let loadRequest = 0;
  let loaded:NoticePage={items:[],hasMore:false};

  async function fetchNotices(): Promise<NoticePage> {
    if (service.getNoticePage) return await service.getNoticePage();
    return { items: await service.getNotices(), hasMore: false };
  }

  function applyNotices(page: NoticePage) {
    loaded=page;setNotices(page.items);
    setNoticesHasMore(page.hasMore);setNoticesTotal(page.totalCount);
  }

  async function load() {
    const load = ++loadRequest;
    loading = true;
    noticesRequest += 1;
    const request = ++alertsRequest;
    setStatus('loading');
    setMessage('');
    setSyncError('');
    try {
      const [notices, alerts] = await Promise.all([fetchNotices(), service.getNotifications()]);
      if (request !== alertsRequest) return;
      applyNotices(notices);
      setAlerts(alerts);
      setStatus('ready');
    } catch {
      if (request === alertsRequest) setStatus('error');
    } finally {
      if (load === loadRequest) {
        loading = false;
        if (refreshPending) refresh();
      }
    }
  }

  async function loadMore() {
    if(loading || !loaded.nextCursor || !service.getNoticePage)return false;
    const request=++noticesRequest,startedIn=lifecycle,previous=loaded;
    try {
      const next=await service.getNoticePage(previous.nextCursor!);
      if(request!==noticesRequest || startedIn!==lifecycle)return false;
      const byId=new Map(previous.items.map(n=>[n.id,n]));
      next.items.forEach(n=>byId.set(n.id,n));
      applyNotices({...next,items:[...byId.values()]});
      return true;
    }catch{
      if(request===noticesRequest&&startedIn===lifecycle)setSyncError('추가 공지를 불러오지 못했어요.');
      return false;
    }
  }

  async function refreshAlerts(background = false) {
    const request = ++alertsRequest;
    try {
      const next = await service.getNotifications();
      if (request !== alertsRequest) return false;
      setAlerts(next);
      setSyncError('');
      if (!background) {
        setStatus('ready');
        setMessage('');
      }
      return true;
    } catch {
      if (request === alertsRequest) {
        if (background) {
          setSyncError('알림 갱신에 실패했어요. 현재 목록은 이전 조회 결과예요. 다시 갱신해 주세요.');
        } else {
          setStatus('error');
          setMessage('최신 알림 상태를 확인하지 못했어요. 다시 불러와 주세요.');
        }
      }
      return false;
    }
  }

  /**
   * 맞춤 공지만 다시 조회한다(추천 계산은 요청하지 않음).
   * 실시간 신호를 받았을 때와 맞춤 공지 화면을 열 때 쓴다. 실패하면 이전 목록을 유지한다.
   */
  async function refreshNotices() {
    if (loading) return false;
    const request = ++noticesRequest;
    const startedIn = lifecycle;
    try {
      const next = await fetchNotices();
      if (request !== noticesRequest || startedIn !== lifecycle) return false;
      applyNotices(next);
      return true;
    } catch {
      if (request === noticesRequest && startedIn === lifecycle) {
        setSyncError('맞춤 공지 갱신에 실패했어요. 현재 목록은 이전 조회 결과예요. 다시 갱신해 주세요.');
      }
      return false;
    }
  }

  async function refresh() {
    refreshPending = true;
    if (refreshing || loading) return false;
    refreshing = true;
    const startedIn = lifecycle;
    try {
      let applied;
      do {
        refreshPending = false;
        applied = await refreshAlerts(true);
        // 알림이 바뀌면 맞춤 공지도 바뀌었을 수 있다. 다시 읽기만 하고 추천 계산은 요청하지 않는다.
        if (startedIn === lifecycle && !loading) await refreshNotices();
      } while (refreshPending && !loading && startedIn === lifecycle);
      return applied;
    } finally {
      refreshing = false;
      if (refreshPending && !loading) refresh();
    }
  }

  async function read(id: string, markRead = service.markRead) {
    const startedIn = lifecycle;
    const request = ++readRequest;
    setMessage('');
    let result: ReadResult | undefined;
    let writeFailed = false;
    try {
      result = await markRead(id);
    } catch {
      writeFailed = true;
    }
    if (startedIn !== lifecycle) return;
    // 응답이 끊겼어도 서버에 저장됐을 수 있으므로 최신 상태를 다시 확인한다.
    const applied = await refreshAlerts();
    if (!applied || request !== readRequest) return;
    if (writeFailed) {
      setMessage('읽음 요청의 성공 여부를 확인하지 못했어요. 갱신된 상태를 확인하고 다시 시도해 주세요.');
    } else if (result && result.updatedCount !== 0) {
      setMessage(result.persisted
        ? '알림을 읽음 처리했어요.'
        : '읽음 처리했지만 브라우저 저장이 차단되어 재접속 시 유지되지 않을 수 있어요.');
    }
  }

  /** 서비스 진입 시 한 번 추천 계산을 요청한다. 결과는 기다리지 않고 실패해도 화면에 알리지 않는다. */
  async function requestRecommendations() {
    try {
      if(!service.requestRecommendationRefresh)return false;
      await service.requestRecommendationRefresh();
      return true;
    } catch {
      return false;
    }
  }

  /** 피드백 저장·취소 후 목록을 다시 읽어 서버 값으로 확정한다. */
  async function setFeedback(noticeId: string, feedback: NoticeFeedback | null) {
    const startedIn = lifecycle;
    setMessage('');
    try {
      await service.setNoticeFeedback?.(noticeId, feedback);
    } catch {
      if (startedIn === lifecycle) setMessage('피드백을 저장하지 못했어요. 다시 시도해 주세요.');
      return false;
    }
    if (startedIn !== lifecycle) return false;
    await refreshNotices();
    return true;
  }

  return {
    load,
    read,
    refresh,
    refreshNotices,
    loadMore,
    setFeedback,
    requestRecommendations,
    cancel() {
      lifecycle += 1;
      alertsRequest += 1;
      noticesRequest += 1;
      readRequest += 1;
      loadRequest += 1;
      loaded={items:[],hasMore:false};
      loading = false;
      refreshPending = false;
    },
  };
}
