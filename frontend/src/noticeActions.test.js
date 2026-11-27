import test from 'node:test';
import assert from 'node:assert/strict';
import { createNoticeActions } from './noticeActions.ts';

function deferred() {
  let resolve;
  const promise = new Promise(done => { resolve = done; });
  return { promise, resolve };
}

function screen() {
  const state = { notices: [], alerts: [], status: 'ready', message: '', syncError: '' };
  return {
    state,
    setters: {
      setNotices: value => { state.notices = value; },
      setAlerts: value => { state.alerts = value; },
      setStatus: value => { state.status = value; },
      setMessage: value => { state.message = value; },
      setSyncError: value => { state.syncError = value; },
    },
  };
}

test('초기 조회로 공지와 알림을 화면 상태에 반영한다', async () => {
  const view = screen();
  const actions = createNoticeActions({
    getNotices: async () => [{ id: 'notice-1' }],
    getNotifications: async () => [{ id: 'alert-1', readAt: null }],
  }, view.setters);
  await actions.load();
  assert.equal(view.state.status, 'ready');
  assert.deepEqual(view.state.notices, [{ id: 'notice-1' }]);
  assert.deepEqual(view.state.alerts, [{ id: 'alert-1', readAt: null }]);
});

test('최신 알림 조회 실패는 먼저 시작한 읽음 요청에서도 화면 오류로 표시한다', async () => {
  const view = screen();
  const firstWrite = deferred();
  const olderGet = deferred();
  const responses = [
    () => olderGet.promise,
    () => Promise.reject(Error('latest GET failed')),
  ];
  const actions = createNoticeActions({
    markRead: id => id === 'first' ? firstWrite.promise : Promise.resolve({ persisted: true }),
    getNotifications: () => responses.shift()(),
  }, view.setters);

  const first = actions.read('first');
  const second = actions.read('second');
  await Promise.resolve();
  firstWrite.resolve({ persisted: true });
  await first;
  olderGet.resolve([{ id: 'stale', readAt: null }]);
  await second;

  assert.equal(view.state.status, 'error');
  assert.match(view.state.message, /최신 알림 상태/);
  assert.deepEqual(view.state.alerts, []);
});

test('재시도 중 이전 읽음 요청이 끝나도 로딩이 종료되고 최신 알림을 유지한다', async () => {
  const view = screen();
  const firstWrite = deferred();
  const retryGet = deferred();
  let queries = 0;
  const actions = createNoticeActions({
    getNotices: async () => [],
    markRead: id => id === 'first' ? firstWrite.promise : Promise.resolve({ persisted: true }),
    getNotifications() {
      queries += 1;
      if (queries === 1) return Promise.reject(Error('GET failed'));
      if (queries === 2) return retryGet.promise;
      return Promise.resolve([{ id: 'fresh', readAt: '2026-11-17T05:00:00Z' }]);
    },
  }, view.setters);

  const first = actions.read('first');
  await actions.read('second');
  assert.equal(view.state.status, 'error');
  const retry = actions.load();
  firstWrite.resolve({ persisted: true });
  await first;
  retryGet.resolve([{ id: 'stale', readAt: null }]);
  await retry;

  assert.equal(view.state.status, 'ready');
  assert.deepEqual(view.state.alerts, [{ id: 'fresh', readAt: '2026-11-17T05:00:00Z' }]);
});

test('읽음 응답 실패 후에도 서버에서 확인한 상태를 표시한다', async () => {
  const view = screen();
  const actions = createNoticeActions({
    markRead: async () => { throw Error('response lost'); },
    getNotifications: async () => [{ id: 'alert-1', readAt: '2026-11-17T05:00:00Z' }],
  }, view.setters);
  await actions.read('alert-1');
  assert.equal(view.state.status, 'ready');
  assert.deepEqual(view.state.alerts, [{ id: 'alert-1', readAt: '2026-11-17T05:00:00Z' }]);
  assert.equal(view.state.message, '읽음으로 표시됐는지 확인하지 못했어요. 목록을 다시 확인해 주세요.');
});

test('알림 갱신으로 새 알림을 가져오고 기존 읽음 안내는 유지한다', async () => {
  const view = screen();
  view.state.message = '알림을 읽음으로 표시했어요.';
  const actions = createNoticeActions({
    getNotifications: async () => [{ id: 'new-alert', readAt: null }],
  }, view.setters);
  assert.equal(await actions.refresh(), true);
  assert.deepEqual(view.state.alerts, [{ id: 'new-alert', readAt: null }]);
  assert.equal(view.state.status, 'ready');
  assert.equal(view.state.message, '알림을 읽음으로 표시했어요.');
});

test('자동 갱신 실패 시 기존 목록을 유지하고 다음 성공 시 경고를 해제한다', async () => {
  const view = screen();
  view.state.alerts = [{ id: 'existing', readAt: null }];
  let failed = true;
  const actions = createNoticeActions({
    getNotices: async () => [],
    getNotifications: async () => {
      if (failed) throw Error('network failure');
      return [{ id: 'new-alert', readAt: null }];
    },
  }, view.setters);
  assert.equal(await actions.refresh(), false);
  assert.equal(view.state.status, 'ready');
  assert.deepEqual(view.state.alerts, [{ id: 'existing', readAt: null }]);
  assert.equal(view.state.syncError, '새 알림을 불러오지 못했어요. 이전 목록을 보여드리고 있어요.');
  failed = false;
  assert.equal(await actions.refresh(), true);
  assert.equal(view.state.syncError, '');
  assert.deepEqual(view.state.alerts, [{ id: 'new-alert', readAt: null }]);
});

test('조회 중 새 이벤트가 오면 현재 조회가 끝난 뒤 한 번 더 갱신한다', async () => {
  const view = screen();
  const response = deferred();
  let queries = 0;
  const actions = createNoticeActions({
    getNotifications: () => {
      queries += 1;
      return queries === 1 ? response.promise : Promise.resolve([{ id: 'new-alert', readAt: null }]);
    },
  }, view.setters);
  const first = actions.refresh();
  assert.equal(await actions.refresh(), false);
  assert.equal(queries, 1);
  response.resolve([{ id: 'alert-1', readAt: null }]);
  assert.equal(await first, true);
  assert.equal(queries, 2);
  assert.deepEqual(view.state.alerts, [{ id: 'new-alert', readAt: null }]);
});

test('늦게 도착한 자동 조회가 완료된 읽음 상태를 되돌리지 않는다', async () => {
  const view = screen();
  const olderGet = deferred();
  const responses = [
    () => olderGet.promise,
    async () => [{ id: 'alert-1', readAt: '2026-11-17T06:00:00Z' }],
  ];
  const actions = createNoticeActions({
    markRead: async () => ({ persisted: true }),
    getNotifications: () => responses.shift()(),
  }, view.setters);
  const background = actions.refresh();
  await actions.read('alert-1');
  olderGet.resolve([{ id: 'alert-1', readAt: null }]);
  assert.equal(await background, false);
  assert.deepEqual(view.state.alerts, [{ id: 'alert-1', readAt: '2026-11-17T06:00:00Z' }]);
});

test('재시도 중 대기하던 SSE 갱신이 실행돼도 전체 조회가 로딩에 멈추지 않는다', async () => {
  const view = screen();
  const backgroundGet = deferred();
  const retryGet = deferred();
  const responses = [
    () => backgroundGet.promise,
    () => Promise.reject(Error('read refresh failed')),
    () => retryGet.promise,
    async () => [{ id: 'fresh', readAt: null }],
  ];
  const actions = createNoticeActions({
    getNotices: async () => [{ id: 'notice-1' }],
    getNotifications: () => responses.shift()(),
    markRead: async () => ({ persisted: true }),
  }, view.setters);
  const background = actions.refresh();
  await actions.refresh();
  await actions.read('alert-1');
  assert.equal(view.state.status, 'error');
  const retry = actions.load();
  backgroundGet.resolve([{ id: 'outdated', readAt: null }]);
  await background;
  retryGet.resolve([{ id: 'loaded', readAt: null }]);
  await retry;
  assert.equal(view.state.status, 'ready');
  assert.deepEqual(view.state.notices, [{ id: 'notice-1' }]);
  assert.deepEqual(view.state.alerts, [{ id: 'fresh', readAt: null }]);
});

test('전체 조회 중 받은 SSE 이벤트는 조회가 끝난 뒤 반영한다', async () => {
  const view = screen();
  const initial = deferred();
  let queries = 0;
  const actions = createNoticeActions({
    getNotices: async () => [],
    getNotifications: () => {
      queries += 1;
      return queries === 1 ? initial.promise : Promise.resolve([{ id: 'new-event', readAt: null }]);
    },
  }, view.setters);
  const load = actions.load();
  await actions.refresh();
  assert.equal(queries, 1);
  initial.resolve([]);
  await load;
  assert.equal(view.state.status, 'ready');
  assert.deepEqual(view.state.alerts, [{ id: 'new-event', readAt: null }]);
});

test('identity cancellation prevents old load and read completion from restoring another user data', async () => {
  const view = screen(); const oldLoad = deferred(); const oldRead = deferred();
  let count = 0;
  const actions = createNoticeActions({
    getNotices: async () => [{ id: count ? 'new-notice' : 'old-notice' }],
    getNotifications: () => ++count === 1 ? oldLoad.promise : Promise.resolve([{ id: 'new-alert' }]),
    markRead: () => oldRead.promise,
  }, view.setters);
  const load = actions.load(); const read = actions.read('old-alert');
  actions.cancel(); view.state.notices = []; view.state.alerts = [];
  await actions.load();
  oldLoad.resolve([{ id: 'old-alert' }]); oldRead.resolve({ persisted: true });
  await Promise.all([load, read]);
  assert.deepEqual(view.state.notices, [{ id: 'new-notice' }]);
  assert.deepEqual(view.state.alerts, [{ id: 'new-alert' }]);
  assert.equal(view.state.message, '');
});

test('실시간 갱신은 맞춤 공지도 다시 읽지만 추천 계산은 요청하지 않는다', async () => {
  const view = screen();
  let refreshRequests = 0;
  const actions = createNoticeActions({
    getNoticePage: async () => ({ items: [{ id: 'fresh-notice' }], hasMore: true }),
    getNotices: async () => { throw Error('getNoticePage가 있으면 쓰지 않음'); },
    getNotifications: async () => [{ id: 'alert-1', readAt: null }],
    requestRecommendationRefresh: async () => { refreshRequests += 1; },
  }, { ...view.setters, setNoticesHasMore: value => { view.state.hasMore = value; } });
  assert.equal(await actions.refresh(), true);
  assert.deepEqual(view.state.notices, [{ id: 'fresh-notice' }]);
  assert.equal(view.state.hasMore, true);
  assert.equal(refreshRequests, 0);
});

test('맞춤 공지 다시 읽기가 실패하면 이전 목록을 유지하고 경고한다', async () => {
  const view = screen();
  view.state.notices = [{ id: 'old-notice' }];
  const actions = createNoticeActions({
    getNotices: async () => { throw Error('network failure'); },
    getNotifications: async () => [],
  }, view.setters);
  assert.equal(await actions.refreshNotices(), false);
  assert.deepEqual(view.state.notices, [{ id: 'old-notice' }]);
  assert.equal(view.state.syncError, '새 공지를 불러오지 못했어요. 이전 목록을 보여드리고 있어요.');
});

test('사용자 전환으로 취소된 맞춤 공지 응답은 반영하지 않는다', async () => {
  const view = screen();
  const old = deferred();
  const actions = createNoticeActions({
    getNotices: () => old.promise,
    getNotifications: async () => [],
  }, view.setters);
  const pending = actions.refreshNotices();
  actions.cancel();
  old.resolve([{ id: 'previous-user-notice' }]);
  assert.equal(await pending, false);
  assert.deepEqual(view.state.notices, []);
});

test('추천 계산 요청 실패는 화면 상태를 바꾸지 않는다', async () => {
  const view = screen();
  const actions = createNoticeActions({
    getNotices: async () => [],
    getNotifications: async () => [],
    requestRecommendationRefresh: async () => { throw Error('404'); },
  }, view.setters);
  assert.equal(await actions.requestRecommendations(), false);
  assert.equal(view.state.status, 'ready');
  assert.equal(view.state.syncError, '');
  assert.equal(view.state.message, '');
});

test('피드백을 보낸 뒤 목록을 다시 읽어 서버 값으로 확정한다', async () => {
  const view = screen();
  let saved = null;
  const actions = createNoticeActions({
    getNotices: async () => [{ id: 'n1', myFeedback: saved }],
    getNotifications: async () => [],
    setNoticeFeedback: async (id, value) => { saved = value; return value; },
  }, view.setters);
  assert.equal(await actions.setFeedback('n1', 'helpful'), true);
  assert.deepEqual(view.state.notices, [{ id: 'n1', myFeedback: 'helpful' }]);
});

test('피드백 저장 실패는 안내하고 목록은 그대로 둔다', async () => {
  const view = screen();
  view.state.notices = [{ id: 'n1', myFeedback: null }];
  const actions = createNoticeActions({
    getNotices: async () => { throw Error('다시 읽지 않아야 함'); },
    getNotifications: async () => [],
    setNoticeFeedback: async () => { throw Error('network'); },
  }, view.setters);
  assert.equal(await actions.setFeedback('n1', 'helpful'), false);
  assert.equal(view.state.message, '의견을 저장하지 못했어요. 다시 시도해 주세요.');
  assert.deepEqual(view.state.notices, [{ id: 'n1', myFeedback: null }]);
});
