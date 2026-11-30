import Button from '../ui/Button'
import styles from './TopBar.module.css'

type TopBarProps = {
  title: string
  /** 있으면 왼쪽에 "이전 단계" 버튼이 보인다 */
  onBack?: () => void
  onQuit: () => void
}

/** 연습 화면 상단 바. Figma: 컴포넌트 > 상단 바 */
export default function TopBar({ title, onBack, onQuit }: TopBarProps) {
  return (
    <header className={styles.bar}>
      {onBack && (
        <Button variant="text" className={styles.action} onClick={onBack}>
          이전 단계
        </Button>
      )}
      <h1 className={styles.title}>{title}</h1>
      <Button variant="text" className={`${styles.action} ${styles.quit}`} onClick={onQuit}>
        그만하기
      </Button>
    </header>
  )
}
