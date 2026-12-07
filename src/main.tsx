import '@fontsource-variable/noto-sans-kr'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
// 저장된 글자 크기를 첫 화면부터 적용한다 (SC-07)
import './lib/settings'
import App from './app/App.tsx'
import { installPracticeServer } from './lib/practiceServer'

// 서버 모드면 학습자 연습·설정을 서버에도 기록한다 (가짜 데이터 모드에서는 아무것도 안 함)
installPracticeServer()

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
