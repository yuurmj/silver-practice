import { BrowserRouter, Route, Routes } from 'react-router-dom'
import AppFrame from '../components/layout/AppFrame'
import ComingSoon from '../pages/ComingSoon'
import HomePage from '../pages/learner/HomePage'
import LoginPage from '../pages/learner/LoginPage'
import PracticePage from '../pages/learner/PracticePage'

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        {/* 폰 크기 화면: 로그인, 홈, 설정, 결과 */}
        <Route element={<AppFrame size="phone" />}>
          <Route path="/" element={<LoginPage />} />
          <Route path="/home" element={<HomePage />} />
          <Route path="/settings" element={<ComingSoon name="글자 설정" />} />
          <Route path="/practice/:scenarioId/result" element={<ComingSoon name="연습 결과" />} />
        </Route>
        {/* 태블릿 크기 화면: 연습 */}
        <Route element={<AppFrame size="tablet" />}>
          <Route path="/practice/:scenarioId" element={<PracticePage />} />
          <Route path="/review/:scenarioId" element={<ComingSoon name="부분 복습 화면" />} />
        </Route>
      </Routes>
    </BrowserRouter>
  )
}
