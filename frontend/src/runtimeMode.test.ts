import { test } from 'node:test';
import assert from 'node:assert/strict';
import { permitsLocalIntegration } from './runtimeMode';

test('normal production build requires host integration even on localhost', () => {
  assert.equal(permitsLocalIntegration(false, 'production', 'localhost'), false);
});
test('explicit built integration allows loopback only', () => {
  for (const host of ['localhost', '127.0.0.1', '[::1]'])
    assert.equal(permitsLocalIntegration(false, 'local-integration', host), true);
  for (const host of ['192.168.1.10', 'example.com', 'localhost.example.com'])
    assert.equal(permitsLocalIntegration(false, 'local-integration', host), false);
});
