import { BrowserRouter, Route, Routes } from 'react-router-dom'
import HomePage from '../pages/learner/HomePage'
import LoginPage from '../pages/learner/LoginPage'

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<LoginPage />} />
        <Route path="/home" element={<HomePage />} />
      </Routes>
    </BrowserRouter>
  )
}
