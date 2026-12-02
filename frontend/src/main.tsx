import { localIntegration } from './runtimeMode';
import React from 'react';
import { createRoot } from 'react-dom/client';
import App from './App.tsx';
import './styles.css';
import './components/recommendationProgress.css';
import './features/chat/chat.css';

createRoot(document.getElementById('root')!).render(
  !localIntegration && (!window.haksapickHost?.tokenProvider || !window.haksapickHost?.responseAdapter || !window.haksapickHost?.subscribeAuthChange)
    ? <main><p role="alert">서비스 연결이 아직 준비되지 않았어요. 잠시 후 다시 접속해 주세요.</p></main>
    : <React.StrictMode><App /></React.StrictMode>,
);
