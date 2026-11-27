import test from 'node:test';
import assert from 'node:assert/strict';
import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { ChatPanel } from './ChatPanel.tsx';
import { AcademicProfileForm } from './AcademicProfileForm.tsx';
import type { ChatGateway } from './chatApi.ts';

test('production chat renders explicit approval and no standalone header',()=>{
  const gateway:ChatGateway={
    getPreferences:async()=>({preference_version:0,conditions:[]}),
    send:async()=>({decision:'no_change',assistant_message:'안내',clarification:null,proposed_changes:[]}),
    approve:async()=>{},cancel:async()=>{},
  };
  const html=renderToStaticMarkup(createElement(ChatPanel,{gateway}));
  assert.match(html,/채팅/);
  assert.match(html,/명시적으로 승인한 조건만 적용/);
  assert.doesNotMatch(html,/시연 모드|개발용 Mock/);
});
test('profile is optional and can be edited',()=>{
  const html=renderToStaticMarkup(createElement(AcademicProfileForm,{profile:null,disabled:false,save:async()=>{},onDismiss:()=>{}}));
  assert.match(html,/나중에 입력/);
  assert.match(html,/학적 상태/);
});

