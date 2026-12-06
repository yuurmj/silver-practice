import { useState } from 'react'
import { NavLink, Outlet, useNavigate } from 'react-router-dom'
import { instructorApi, instructorErrorMessage, usesInstructorServer } from '../../lib/instructorApi'
import styles from './Instructor.module.css'

export default function InstructorLayout() {
  const navigate = useNavigate()
  const [error, setError] = useState('')
  const [signingOut, setSigningOut] = useState(false)

  async function logout() {
    setSigningOut(true)
    setError('')
    try {
      await instructorApi.logout()
      navigate('/', { replace: true })
    } catch (reason) {
      setError(instructorErrorMessage(reason))
      setSigningOut(false)
    }
  }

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
