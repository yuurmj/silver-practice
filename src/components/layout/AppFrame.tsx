import { Outlet } from 'react-router-dom'
import styles from './AppFrame.module.css'

type AppFrameProps = {
  /** phone: 로그인·홈·결과·설정 (390 기준), tablet: 연습 화면 (768 기준) */
  size?: 'phone' | 'tablet'
}

/**
 * 화면을 감싸는 틀. PC 브라우저에서는 유리 베젤이 둘린 키오스크 화면처럼 보이고,
 * 실제 폰·태블릿에서는 틀 없이 화면을 꽉 채운다.
 */
export default function AppFrame({ size = 'phone' }: AppFrameProps) {
  return (
    <div className={styles.stage}>
      <div className={`${styles.frame} ${styles[size]}`}>
        <div className={styles.screen}>
          <Outlet />
        </div>
      </div>
    </div>
  )
}
