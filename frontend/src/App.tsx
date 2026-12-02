import { localIntegration } from './runtimeMode';
import React, { useEffect, useRef, useState } from 'react';
import { createNoticeService } from './noticeService.ts';
import { createNoticeActions } from './noticeActions.ts';
import { startNotificationEvents } from './notificationEvents.ts';
import { resolveResponseAdapter } from './responseAdapter';
import type { Notice, Notification } from './types';
import { createGuestSession } from './guestSession.ts';
import { badgeText, parseRoute, routeHash, type Page, type Route } from './display.ts';
import { PageLink, type PageProps } from './components/common.tsx';
import { NotificationsPage } from './pages/NotificationsPage.tsx';
import { NoticesPage } from './pages/NoticesPage.tsx';
import { PreferencesPage } from './pages/PreferencesPage.tsx';
import { LoadState } from './components/common.tsx';
import { clearChatSession } from './features/chat/chatSession.ts';
import { createHttpChatGateway, type ConfirmedSnapshot } from './features/chat/chatApi.ts';
import { ProfileOnboarding, ProfileDrawer } from './features/chat/ProfileOnboarding.tsx';
import { hasAcademicProfile, newerSnapshot, readProfileDismissal, rememberProfileDismissal } from './features/chat/profileOnboardingState.ts';
import { watchRecommendationProgress, type RecommendationProgress } from './recommendationProgress';

/** 상단 메뉴. 새 화면은 여기와 아래 render의 분기에 추가한다. */
const PAGES: { page: Page; label: string }[] = [
  { page: 'notifications', label: '알림' },
  { page: 'notices', label: '맞춤 공지' },
  { page: 'preferences', label: '채팅' },
];

/**
 * 앱 셸: 인증 세션·데이터 조회·SSE·라우팅을 소유하고 각 페이지에 props로 내려준다.
 * 사용자 전환 시 이전 사용자 데이터를 즉시 지우는 처리(clearUserState)를 유지해야 한다.
 */
export default function App() {
  const [guestUserId, setGuestUserId] = useState<string | null>(null);
  const identityRef = useRef<string | null>();
  const actionsRef = useRef<ReturnType<typeof createNoticeActions>>();
  const pendingRef = useRef(new Set<string>());
  const [pending, setPending] = useState<ReadonlySet<string>>(new Set());
  const [session] = useState(() => createGuestSession({
    development: localIntegration,
    tokenProvider: window.haksapickHost?.tokenProvider,
    responseAdapter: window.haksapickHost?.responseAdapter,
    onIdentityChange(id) {
      const changed = identityRef.current !== undefined && identityRef.current !== id;
      if(changed && identityRef.current)clearChatSession(identityRef.current);
      identityRef.current = id;
      setGuestUserId(id);
      if (changed) {
        actionsRef.current?.cancel();
        clearUserState();
        setStatus(id ? 'loading' : 'error');
        if (id) queueMicrotask(() => { void actionsRef.current?.load(); });
      }
    },
  }));
  const [profileState,setProfileState]=useState<{owner:string;snapshot:ConfirmedSnapshot}|null>(null);
  const [profileError,setProfileError]=useState(false);
  const [profileRetry,setProfileRetry]=useState(0);
  const profileSaveAbort=useRef<AbortController|null>(null);
  const [profileOpen,setProfileOpen]=useState(false);
  const [dismissedOwner,setDismissedOwner]=useState<string|null>(null);
  const [chatBusy,setChatBusy]=useState(false);
  const [progressEpoch,setProgressEpoch]=useState(0);
  const [progressState,setProgressState]=useState<{owner:string;value:RecommendationProgress|null;error:string|null}|null>(null);
  const [gateway]=useState(()=>createHttpChatGateway({
    requestApi:session.request,
    unwrap:body=>resolveResponseAdapter(localIntegration,window.haksapickHost?.responseAdapter).unwrap(body),
  }));
  const profile=profileState?.owner===guestUserId?profileState?.snapshot:null;
  const [service] = useState(() => createNoticeService({
    requestApi: session.request,
    responseAdapter: resolveResponseAdapter(localIntegration, window.haksapickHost?.responseAdapter),
    scenario: import.meta.env.DEV ? new URLSearchParams(location.search).get('scenario') ?? 'normal' : 'normal',
  }));
  const [route, setRoute] = useState<Route>(() => parseRoute(location.hash));
  const [notices, setNotices] = useState<Notice[]>([]);
  const [noticesHasMore, setNoticesHasMore] = useState(false);
  const [noticesTotal,setNoticesTotal]=useState<number|undefined>();
  const [alerts, setAlerts] = useState<Notification[]>([]);
  const [status, setStatus] = useState('loading');
  const [message, setMessage] = useState('');
  const [syncError, setSyncError] = useState('');
  const [connectionState, setConnectionState] = useState('connecting');
  const [actions] = useState(() => createNoticeActions(service, {
    setNotices, setAlerts, setStatus, setMessage, setSyncError, setNoticesHasMore, setNoticesTotal,
  }));
  const recommendationRequestedFor = useRef<string | null>(null);
  actionsRef.current = actions;
  const headingRef = useRef<HTMLHeadingElement>(null);
  const focusOnPageChange = useRef(false);

  function clearUserState() {
    setNotices([]); setNoticesHasMore(false); setNoticesTotal(undefined); setAlerts([]); setMessage(''); setSyncError('');
    profileSaveAbort.current?.abort();setProfileState(null);setProfileError(false);recommendationRequestedFor.current=null;
    setProfileOpen(false);setDismissedOwner(null);setChatBusy(false);setProgressState(null);
    pendingRef.current = new Set();
    setPending(new Set());
  }

  useEffect(() => {
    actions.load();
    return actions.cancel;
  }, []);
  useEffect(() => window.haksapickHost?.subscribeAuthChange(() => {
    if(identityRef.current)clearChatSession(identityRef.current);
    session.invalidate();
    actions.cancel();
    clearUserState();
    setStatus('loading');
    queueMicrotask(() => { void actions.load(); });
  }), [session, actions]);
  useEffect(() => {
    if (status === 'ready' && guestUserId) {
      return startNotificationEvents(actions.refresh, setConnectionState, { request: session.request });
    }
  }, [actions, status, guestUserId, session]);
  useEffect(()=>{
    if(!guestUserId)return;
    const owner=guestUserId;
    const controller=new AbortController();
    setProfileError(false);
    setDismissedOwner(readProfileDismissal(owner) ? owner : null);
    gateway.getPreferences(controller.signal).then(snapshot=>{
      if(!controller.signal.aborted && identityRef.current===owner)setProfileState(prev=>({owner,snapshot:newerSnapshot(prev?.owner===owner?prev.snapshot:null,snapshot)}));
    }).catch(()=>{if(!controller.signal.aborted && identityRef.current===owner)setProfileError(true);});
    return ()=>{controller.abort();profileSaveAbort.current?.abort();};
  },[guestUserId,gateway,profileRetry]);
  useEffect(() => {
    // 학적 정보는 선택 사항. 기존 관심 조건 또는 학적 정보가 있으면 진입 시 한 번 계산 요청.
    // 신규 빈 상태에서는 요청하지 않는다. 이후 승인/학적 저장 시 Backend가 직접 enqueue한다.
    if (status === 'ready' && guestUserId && profile && recommendationRequestedFor.current !== guestUserId) {
      recommendationRequestedFor.current = guestUserId;
      if (profile.conditions.length || hasAcademicProfile(profile.academic_profile)) {
        const owner=guestUserId;
        void actions.requestRecommendations().then(()=>{if(identityRef.current===owner)setProgressEpoch(v=>v+1);});
      }
    }
  }, [actions, status, guestUserId,profile]);
  const profileVersion=profile?.preference_version;
  useEffect(()=>{
    if(status!=='ready' || route.page!=='notices' || !guestUserId || profileVersion===undefined || !service.getRecommendationProgress)return;
    const owner=guestUserId;
    setProgressState({owner,value:null,error:null});
    return watchRecommendationProgress({
      read:signal=>service.getRecommendationProgress!(signal),
      onUpdate:value=>{if(identityRef.current===owner)setProgressState({owner,value,error:null});},
      onResults:async()=>{if(identityRef.current===owner)await actions.refresh();},
      onError:error=>{if(identityRef.current===owner)setProgressState({owner,value:null,error});},
    });
  },[status,route.page,guestUserId,profileVersion,progressEpoch,service,actions]);
  function dismissProfileIntro() {
    if (!guestUserId) return;
    rememberProfileDismissal(guestUserId);
    setDismissedOwner(guestUserId);
  }
  useEffect(() => {
    // 맞춤 공지 화면을 열 때마다 목록을 다시 읽는다(실시간 신호가 오지 않는 변경 대비).
    if (route.page === 'notices' && status === 'ready') void actions.refreshNotices();
    // status는 일부러 의존 목록에서 뺐다: 상태가 바뀔 때가 아니라 화면을 옮길 때만 다시 읽는다.
  }, [actions, route.page]);
  useEffect(() => {
    const sync = () => setRoute(parseRoute(location.hash));
    window.addEventListener('hashchange', sync);
    return () => window.removeEventListener('hashchange', sync);
  }, []);
  useEffect(() => {
    // 메뉴 이동 시 새 페이지 제목으로 초점을 옮긴다. 첫 진입에는 옮기지 않는다.
    if (focusOnPageChange.current) headingRef.current?.focus();
    focusOnPageChange.current = false;
  }, [route.page]);

  function go(next: Route) {
    if (next.page !== route.page) focusOnPageChange.current = true;
    setMessage('');
    const hash = routeHash(next);
    if (location.hash !== hash) location.hash = hash; else setRoute(next);
  }
  const navLink = (page: Page) => (event: React.MouseEvent) => {
    event.preventDefault();
    go({ page, filter: 'all' });
  };
  async function readOnce(key: string, run: () => Promise<unknown>) {
    if (pendingRef.current.has(key)) return;
    pendingRef.current.add(key);
    setPending(new Set(pendingRef.current));
    try {
      await run();
    } finally {
      pendingRef.current.delete(key);
      setPending(new Set(pendingRef.current));
    }
  }

  const ready = status === 'ready';
  const unread = alerts.filter(a => !a.readAt).length;
  const banners = (
    <>
      {syncError && (
        <div className="hw-banner hw-banner-error" role="alert">
          <p><strong>{syncError}</strong></p>
          <button className="hw-button" onClick={() => actions.refresh()}>다시 불러오기</button>
        </div>
      )}
      {ready && connectionState === 'reconnecting' && (
        <div className="hw-banner" role="status">
          <p>알림 연결을 다시 시도하고 있어요.</p>
          <button className="hw-button" onClick={() => actions.refresh()}>새로고침</button>
        </div>
      )}
      <p className="hw-message" role="status" aria-live="polite">{message}</p>
    </>
  );
  const pageProps: PageProps = {
    route, status, ready, headingRef, go, navLink, readOnce, pending, load: actions.load, banners, conditions:profile?.conditions,
  };
  const badge = ready ? badgeText(unread) : '';

  return (
    <div className="hw-product">
      <header className="hw-header">
        <PageLink className="hw-brand" page="notifications" navLink={navLink}>
          <span className="hw-mark" aria-hidden="true">H</span>
          <span>HaksaPick<small>나에게 맞는 학교 소식</small></span>
        </PageLink>
        <nav className="hw-nav" aria-label="주 메뉴">
          {PAGES.map(({ page, label }) => (
            <a key={page} href={routeHash({ page, filter: 'all' })} onClick={navLink(page)}
              aria-current={route.page === page ? 'page' : undefined}>
              {label}
              {page === 'notifications' && badge && (
                <span className="hw-nav-count" aria-label={`미확인 ${unread}건`}>{badge}</span>
              )}
            </a>
          ))}
          {ready && guestUserId && <button className="hw-profile-trigger" type="button" onClick={()=>setProfileOpen(true)}
            disabled={chatBusy} aria-haspopup="dialog" aria-expanded={profileOpen}>
            <svg aria-hidden="true" width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round"><circle cx="12" cy="8" r="3.5"/><path d="M4.5 20v-1.5a7.5 7.5 0 0 1 15 0V20"/></svg>
            <span>내 정보</span>
          </button>}
        </nav>
      </header>
      <main id="hw-main">
        {ready && guestUserId && profile && !hasAcademicProfile(profile.academic_profile) && dismissedOwner!==guestUserId && route.page!=='preferences' &&
          <ProfileOnboarding onOpen={()=>setProfileOpen(true)} onDismiss={dismissProfileIntro}/>}
        {route.page === 'notifications' ? (
          <NotificationsPage {...pageProps} alerts={alerts} read={id => actions.read(id)} />
        ) : route.page === 'notices' ? (
          <NoticesPage {...pageProps} notices={notices} hasMore={noticesHasMore} totalCount={noticesTotal}
            recommendationProgress={progressState?.owner===guestUserId?progressState.value:null}
            recommendationError={progressState?.owner===guestUserId?progressState.error:null}
            loadMore={()=>actions.loadMore()} refresh={async()=>{await actions.refreshNotices();setProgressEpoch(v=>v+1);}} requestRefresh={async()=>{const owner=guestUserId;const ok=await actions.requestRecommendations();if(identityRef.current===owner){setMessage(ok?'추천 요청을 접수했어요.':'추천을 요청하지 못했어요. 다시 시도해 주세요.');setProgressEpoch(v=>v+1);}}}
            setFeedback={(id, value) => actions.setFeedback(id, value)}
            readByNotice={id => actions.read(id, service.markReadByNotice)} />
        ) : null}
        {route.page==='preferences' && !ready && <LoadState status={status} load={actions.load}/>}
        {ready && guestUserId && <div hidden={route.page!=='preferences'}><PreferencesPage {...pageProps} key={guestUserId} owner={guestUserId} visible={route.page==='preferences'} gateway={gateway} externalSnapshot={profile??null} onEditProfile={()=>setProfileOpen(true)}
            onActivityChange={setChatBusy} profileOpen={profileOpen}
            onSnapshot={snapshot=>{
              if(guestUserId && identityRef.current===guestUserId){
                setProfileError(false);
                setProfileState(prev=>({owner:guestUserId,snapshot:newerSnapshot(prev?.owner===guestUserId?prev.snapshot:null,snapshot)}));
              }
            }}/></div>}
        {profileOpen && ready && guestUserId && <ProfileDrawer key={guestUserId}
          snapshot={profile??null} error={profileError} onRetry={()=>setProfileRetry(v=>v+1)}
          onDismiss={()=>setProfileOpen(false)} onSkip={dismissProfileIntro}
          save={async value=>{
            if(!profile || chatBusy) throw Error('정보를 다시 불러와 주세요.');
            const owner=guestUserId;
            const controller=new AbortController();
            profileSaveAbort.current=controller;
            try {
              const snapshot=await gateway.saveProfile!(profile.preference_version,value,controller.signal);
              if(!controller.signal.aborted && identityRef.current===owner){
                setProfileState(prev=>({owner,snapshot:newerSnapshot(prev?.owner===owner?prev.snapshot:null,snapshot)}));
                dismissProfileIntro();
                setProfileOpen(false);
              }
            } finally {if(profileSaveAbort.current===controller)profileSaveAbort.current=null;}
          }}/>}

      </main>
      <footer className="hw-footer">
        <p>관심 있는 학교 소식을 한곳에서 만나보세요.</p>
        {import.meta.env.DEV && (
          <p>개발 환경이에요. 연결된 데이터 소스에 따라 공지 목록이 달라질 수 있어요.</p>
        )}
      </footer>
    </div>
  );
}
