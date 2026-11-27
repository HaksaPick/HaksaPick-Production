import { useEffect } from 'react';
import { ChatPanel, type ChatPanelProps } from '../features/chat/ChatPanel.tsx';
import type { ChatGateway, ConfirmedSnapshot } from '../features/chat/chatApi.ts';
import { LoadState, type PageProps } from '../components/common.tsx';

export function PreferencesPage({headingRef,status,load,ready,gateway,onSnapshot,...profileProps}:PageProps & {
  gateway:ChatGateway;onSnapshot:(value:ConfirmedSnapshot)=>void;
} & Pick<ChatPanelProps,'externalSnapshot'|'onEditProfile'|'onActivityChange'|'profileOpen'|'owner'|'visible'>) {
  useEffect(()=>{if(profileProps.visible!==false)headingRef.current?.focus();},[headingRef,profileProps.visible]);
  if(!ready)return <LoadState status={status} load={load}/>;
  return <ChatPanel gateway={gateway} headingRef={profileProps.visible===false?undefined:headingRef} onSnapshot={onSnapshot} {...profileProps}/>;
}
