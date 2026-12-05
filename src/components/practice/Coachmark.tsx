import { useEffect, useRef } from 'react'
import Button from '../ui/Button'
import styles from './Coachmark.module.css'

type CoachmarkProps = {
  title: string
  body: string
  /** 눌러야 할 곳의 아래(화살표가 위)인지, 위(화살표가 아래)인지 */
  side: 'below' | 'above'
  /** 눌러야 할 곳의 어느 쪽에 맞출지 */
  align: 'start' | 'center' | 'end'
  /** 없으면 "건너뛰기" 버튼을 숨긴다 (혼자 하기의 힌트) */
  onSkip?: () => void
  onNext: () => void
  nextLabel?: string
  /** 화살표를 말풍선 가장자리(정렬한 쪽)에서 몇 px 안쪽에 둘지. 작은 버튼을 가리킬 때 쓴다. 없으면 가운데 */
  arrowInset?: number
}

/**
 * 눌러야 할 곳을 가리키는 말풍선. Figma: 컴포넌트 > 코치마크
 * 화면 위에 띄우지 않고 눌러야 할 곳 바로 아래(또는 위)에 "줄 맞춰" 넣는다.
 * 그래서 창이 낮아도 화면 높이가 알아서 늘어나 말풍선이 잘리지 않는다.
 */
export default function Coachmark({ title, body, side, align, onSkip, onNext, nextLabel = '다음', arrowInset }: CoachmarkProps) {
  const coachRef = useRef<HTMLDivElement>(null)
  const nextRef = useRef<HTMLButtonElement>(null)

  useEffect(() => {
    // 창 아래로 잘려 보이면 말풍선이 다 보이도록 스크롤한다
    coachRef.current?.scrollIntoView({ block: 'nearest' })
    // 안내가 뜨면 키보드·화면 낭독기 사용자가 바로 이어 갈 수 있게 "다음"에 초점을 둔다
    nextRef.current?.focus({ preventScroll: true })
  }, [])

  return (
    <div
      ref={coachRef}
      role="dialog"
      aria-label={title}
      className={`${styles.coach} ${styles[side]} ${styles[align]}`}
    >
      <p className={styles.title}>{title}</p>
      <p className={styles.body}>{body}</p>
      <div className={styles.buttons}>
        {onSkip && (
          <Button variant="secondary" onClick={onSkip}>
            건너뛰기
          </Button>
        )}
        <Button ref={nextRef} onClick={onNext}>
          {nextLabel}
        </Button>
      </div>
      <span
        className={styles.arrow}
        style={
          arrowInset === undefined || align === 'center'
            ? undefined
            : align === 'start'
              ? { left: arrowInset - 12 }
              : { left: 'auto', right: arrowInset - 12 }
        }
        aria-hidden="true"
      />
    </div>
  )
}
