import test from 'node:test';
import assert from 'node:assert/strict';
import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { ChatPanel, ChangeCard } from './ChatPanel.tsx';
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
  assert.match(html,/승인한 조건만 저장/);
  assert.doesNotMatch(html,/시연 모드|개발용 Mock/);
});
test('profile is optional and can be edited',()=>{
  const html=renderToStaticMarkup(createElement(AcademicProfileForm,{profile:null,disabled:false,save:async()=>{},onDismiss:()=>{}}));
  assert.match(html,/나중에 입력/);
  assert.match(html,/학적 상태/);
});


test('approved deletion renders stored label, never internal UUID or scope',()=>{
  const id='hidden-condition-id';
  const html=renderToStaticMarkup(createElement(ChangeCard,{
    answer:{decision:'propose',assistant_message:'검토',clarification:null,proposal_id:'p',
      base_preference_version:1,proposed_changes:[{operation:'remove',target_condition_id:id}]},
    status:'approved',busy:false,snapshot:{preference_version:2,conditions:[]},targetLabels:{[id]:'성적 우수 장학금 신청 공지'},
    onApprove:()=>{},onCancel:()=>{},onEdit:()=>{},
  }));
  assert.match(html,/성적 우수 장학금 신청 공지/);
  assert.doesNotMatch(html,/hidden-condition-id|notices/);
});
