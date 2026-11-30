import { BrowserRouter, Route, Routes } from 'react-router-dom'
import LoginPage from '../pages/learner/LoginPage'

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<LoginPage />} />
      </Routes>
    </BrowserRouter>
  )
}
