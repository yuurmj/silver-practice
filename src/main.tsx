import '@fontsource-variable/noto-sans-kr'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
// 저장된 글자 크기를 첫 화면부터 적용한다 (SC-07)
import './lib/settings'
import App from './app/App.tsx'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
