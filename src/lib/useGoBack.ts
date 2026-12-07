import { useNavigate } from 'react-router-dom'

/** "이전" 버튼: 앱 안에서 들어왔으면 이전 화면으로, 주소로 바로 들어왔으면 대신 갈 곳(기본 홈)으로 */
export function useGoBack(fallback = '/home') {
  const navigate = useNavigate()
  return () => {
    const idx = (window.history.state as { idx?: number } | null)?.idx ?? 0
    if (idx > 0) navigate(-1)
    else navigate(fallback)
  }
}
