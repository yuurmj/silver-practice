import { BrowserRouter, Route, Routes } from 'react-router-dom'
import InstructorAssignmentPage from '../pages/instructor/InstructorAssignmentPage'
import InstructorHomePage from '../pages/instructor/InstructorHomePage'
import InstructorLayout from '../pages/instructor/InstructorLayout'
import InstructorResultsPage from '../pages/instructor/InstructorResultsPage'
import LoginPage from '../pages/learner/LoginPage'

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<LoginPage />} />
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
