import test from 'node:test';
import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { once } from 'node:events';
import { createNoticeService } from './noticeService.ts';

async function startApi(t, status, body) {
  let requests = 0;
  const server = createServer((request, response) => {
    requests += 1;
    response.writeHead(status, { 'Content-Type': 'application/json' });
    response.end(JSON.stringify({ data: body }));
  });
  server.listen(0, '127.0.0.1');
  await once(server, 'listening');
  t.after(() => new Promise(resolve => server.close(resolve)));
  return {
    url: `http://127.0.0.1:${server.address().port}/notices`,
    requestCount: () => requests,
  };
}

test('공지 API에서 받은 목록을 사용한다', async t => {
  const notice = {
    id: 'server-notice', title: '서버에서 받은 공지', category: '학사',
    department: '학사지원과', publishedAt: '2026-11-16T09:00:00+09:00',
    sourceUrl: 'https://example.com/notice', reason: 'API 연결 예시', tags: ['예시'],
  };
  const api = await startApi(t, 200, { items: [notice], totalCount: 1, nextCursor: null });
  const service = createNoticeService({ noticeApiUrl: api.url });
  assert.deepEqual(await service.getNotices(), [notice]);
  assert.equal(api.requestCount(), 1);
});

test('공지 API의 빈 목록을 그대로 반환한다', async t => {
  const api = await startApi(t, 200, { items: [], totalCount: 0, nextCursor: null });
  assert.deepEqual(await createNoticeService({ noticeApiUrl: api.url }).getNotices(), []);
});

test('공지 API의 실패 응답은 조회 오류로 전달한다', async t => {
  const api = await startApi(t, 500, { error: 'example failure' });
  await assert.rejects(
    createNoticeService({ noticeApiUrl: api.url }).getNotices(), /공지 조회/,
  );
});

test('공지 API의 목록 형식이 다르면 오류로 전달한다', async t => {
  const api = await startApi(t, 200, { items: null });
  await assert.rejects(
    createNoticeService({ noticeApiUrl: api.url }).getNotices(), /응답 형식/,
  );
});

test('nextCursor가 있으면 더 있음으로 본다', async t => {
  const api = await startApi(t, 200, { items: [], totalCount: 0, nextCursor: '1' });
  assert.deepEqual(await createNoticeService({ noticeApiUrl: api.url }).getNoticePage(), { items: [], hasMore: true,nextCursor:'1',totalCount:0 });
  const last = await startApi(t, 200, { items: [], totalCount: 0, nextCursor: null });
  assert.deepEqual(await createNoticeService({ noticeApiUrl: last.url }).getNoticePage(), { items: [], hasMore: false,nextCursor:null,totalCount:0 });
});

test('추천 계산 요청은 공지 주소 아래 refresh로 POST한다', async t => {
  const calls = [];
  const server = createServer((request, response) => {
    calls.push(`${request.method} ${request.url}`);
    response.writeHead(202, { 'Content-Type': 'application/json' });
    response.end(JSON.stringify({ data: { queued: true } }));
  });
  server.listen(0, '127.0.0.1');
  await once(server, 'listening');
  t.after(() => new Promise(resolve => server.close(resolve)));
  const url = `http://127.0.0.1:${server.address().port}/notices`;
  await createNoticeService({ noticeApiUrl: url }).requestRecommendationRefresh();
  await createNoticeService({ noticeApiUrl: url, scenario: 'buckets' }).requestRecommendationRefresh();
  assert.deepEqual(calls, ['POST /notices/refresh']);
});

test('피드백은 PUT으로 저장하고 DELETE로 취소한다', async t => {
  const calls = [];
  const server = createServer((request, response) => {
    let body = '';
    request.on('data', chunk => { body += chunk; });
    request.on('end', () => {
      calls.push(`${request.method} ${request.url} ${body}`);
      const feedback = request.method === 'PUT' ? JSON.parse(body).feedback : null;
      response.writeHead(200, { 'Content-Type': 'application/json' });
      response.end(JSON.stringify({ data: { noticeId: 'n 1', feedback } }));
    });
  });
  server.listen(0, '127.0.0.1');
  await once(server, 'listening');
  t.after(() => new Promise(resolve => server.close(resolve)));
  const service = createNoticeService({ noticeApiUrl: `http://127.0.0.1:${server.address().port}/notices` });
  assert.equal(await service.setNoticeFeedback('n 1', 'helpful'), 'helpful');
  assert.equal(await service.setNoticeFeedback('n 1', null), null);
  assert.deepEqual(calls, ['PUT /notices/n%201/feedback {"feedback":"helpful"}', 'DELETE /notices/n%201/feedback ']);
});
