import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  // 개발 중 /api 요청은 Spring 서버(8080)로 넘긴다. 같은 주소로 보이므로 CORS·쿠키 설정이 필요 없다 (docs/API.md 0장)
  server: { proxy: { '/api': 'http://localhost:8080' } },
})
