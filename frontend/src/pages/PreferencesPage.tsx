import { useEffect } from 'react';
import { ChatPanel } from '../features/chat/ChatPanel.tsx';
import type { ChatGateway, ConfirmedSnapshot } from '../features/chat/chatApi.ts';
import { LoadState, type PageProps } from '../components/common.tsx';

export function PreferencesPage({headingRef,status,load,ready,gateway,onSnapshot}:PageProps & {
  gateway:ChatGateway;onSnapshot:(value:ConfirmedSnapshot)=>void;
}) {
  useEffect(()=>{headingRef.current?.focus();},[headingRef]);
  if(!ready)return <LoadState status={status} load={load}/>;
  return <ChatPanel gateway={gateway} headingRef={headingRef} onSnapshot={onSnapshot}/>;
}
