import { BrowserRouter, Route, Routes } from 'react-router-dom'
import AppFrame from '../components/layout/AppFrame'
import InstructorAssignmentPage from '../pages/instructor/InstructorAssignmentPage'
import InstructorHomePage from '../pages/instructor/InstructorHomePage'
import InstructorLayout from '../pages/instructor/InstructorLayout'
import InstructorResultsPage from '../pages/instructor/InstructorResultsPage'
import HomePage from '../pages/learner/HomePage'
import LoginPage from '../pages/learner/LoginPage'
import PracticePage from '../pages/learner/PracticePage'
import RecordsPage from '../pages/learner/RecordsPage'
import ResultPage from '../pages/learner/ResultPage'
import ReviewPage from '../pages/learner/ReviewPage'
import SettingsPage from '../pages/learner/SettingsPage'
import StartPage from '../pages/learner/StartPage'

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        {/* 학습자 화면: 모든 화면이 같은 틀. PC에서는 틀 밖 버튼으로 폰/태블릿 크기를 바꿔 볼 수 있다 */}
        <Route element={<AppFrame />}>
          <Route path="/" element={<LoginPage />} />
          <Route path="/home" element={<HomePage />} />
          <Route path="/settings" element={<SettingsPage />} />
          <Route path="/records" element={<RecordsPage />} />
          <Route path="/start/:scenarioId" element={<StartPage />} />
          <Route path="/practice/:scenarioId" element={<PracticePage />} />
          <Route path="/practice/:scenarioId/solo" element={<PracticePage mode="solo" />} />
          <Route path="/practice/:scenarioId/result" element={<ResultPage />} />
          <Route path="/review/:scenarioId" element={<ReviewPage />} />
          <Route path="/review/:scenarioId/result" element={<ResultPage review />} />
        </Route>

        {/* 강사 화면: PC용이라 학습자 틀 밖에 따로 둔다 */}
        <Route path="/instructor" element={<InstructorLayout />}>
          <Route index element={<InstructorHomePage />} />
          <Route path="assignments/new" element={<InstructorAssignmentPage />} />
          <Route path="results" element={<InstructorResultsPage />} />
          <Route path="results/:learnerId" element={<InstructorResultsPage />} />
        </Route>
      </Routes>
    </BrowserRouter>
  )
}