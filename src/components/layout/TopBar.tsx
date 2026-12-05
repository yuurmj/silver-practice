import Button from '../ui/Button'
import styles from './TopBar.module.css'

type TopBarProps = {
  title: string
  /** 제목 아래 작은 글자 (연습 방식 등). 제목과 함께 한 제목으로 읽힌다 */
  subtitle?: string
  /** 있으면 왼쪽에 "‹ 이전 단계" 버튼이 보인다 */
  onBack?: () => void
  /** 왼쪽 버튼 글자. 기본은 "이전 단계" */
  backLabel?: string
  /** 있으면 오른쪽에 나가는 버튼이 보인다 (연습: 그만하기, 결과: 닫기) */
  onQuit?: () => void
  /** 오른쪽 버튼 글자. 기본은 "그만하기" */
  quitLabel?: string
}

/**
 * 화면 위쪽 바. 모든 화면이 같은 모양을 쓴다. Figma: 컴포넌트 > 상단 바
 * 왼쪽은 되돌아가기, 가운데는 화면 제목(짧게), 오른쪽은 나가기. 아래 선으로 내용과 나뉜다.
 * 제목이 길어 버튼이 밀리지 않도록, 연습 방식 같은 부가 정보는 subtitle로 제목 아래 작게 둔다.
 */
export default function TopBar({ title, subtitle, onBack, backLabel = '이전 단계', onQuit, quitLabel = '그만하기' }: TopBarProps) {
  const back = onBack ? (
    <Button variant="text" className={styles.action} onClick={onBack}>
      <span aria-hidden="true">‹</span>
      {backLabel}
    </Button>
  ) : null
  const quit = onQuit ? (
    <Button variant="text" className={styles.action} onClick={onQuit}>
      {quitLabel}
    </Button>
  ) : null

  return (
    <div className={styles.wrap}>
      <header className={styles.bar}>
        {/* 양쪽 칸 폭을 같게 해서 제목이 늘 가운데에 오도록, 반대쪽 버튼 자리를 보이지 않게 잡아 둔다 */}
        <div className={styles.start}>
          {back}
          {quit && (
            <div className={styles.ghost} aria-hidden="true" inert>
              {quit}
            </div>
          )}
        </div>
        <h1 className={styles.title}>
          {title}
          {subtitle && <span className={styles.subtitle}>{subtitle}</span>}
        </h1>
        <div className={styles.end}>
          {quit}
          {back && (
            <div className={styles.ghost} aria-hidden="true" inert>
              {back}
            </div>
          )}
        </div>
      </header>
    </div>
  )
}
