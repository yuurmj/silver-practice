import { useState } from 'react'
import { Navigate, NavLink, Outlet, useNavigate } from 'react-router-dom'
import { instructorApi, instructorErrorMessage, usesInstructorServer } from '../../lib/instructorApi'
import { useSession } from '../../lib/session'
import styles from './Instructor.module.css'

export default function InstructorLayout() {
  const navigate = useNavigate()
  const [error, setError] = useState('')
  const [signingOut, setSigningOut] = useState(false)
  const role = useSession((s) => s.role)
  const clearSession = useSession((s) => s.setLearnerId)

  async function logout() {
    setSigningOut(true)
    setError('')
    try {
      await instructorApi.logout()
      clearSession(null)
      navigate('/', { replace: true })
    } catch (reason) {
      setError(instructorErrorMessage(reason))
      setSigningOut(false)
    }
  }

  // 강사로 로그인한 사람만 (학습자는 학습자 홈으로, 로그인 안 했으면 로그인 화면으로)
  if (role !== 'instructor') return <Navigate to={role === 'learner' ? '/home' : '/'} replace />

  return (
    <div className={styles.shell}>
      <aside className={styles.sidebar}>
        <p className={styles.brand}>강사 화면</p>
        <nav aria-label="강사 메뉴" className={styles.navigation}>
          <NavLink end to="/instructor">홈</NavLink>
          <NavLink to="/instructor/assignments/new">과제 배정</NavLink>
          <NavLink to="/instructor/results">학습자 결과</NavLink>
        </nav>
        <div className={styles.sidebarFooter}>
          {!usesInstructorServer && <p>모의 데이터</p>}
          {error && <p role="alert">{error}</p>}
          <button className={styles.secondary} onClick={logout} disabled={signingOut}>로그아웃</button>
        </div>
      </aside>
      <main className={styles.main}>
        <Outlet />
      </main>
    </div>
  )
}
