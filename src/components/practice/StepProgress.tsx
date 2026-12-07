import styles from './StepProgress.module.css'

type StepProgressProps = {
  /** 지금 단계 (0부터) */
  current: number
  total: number
  /** 단계 이름 (예: 음료 고르기) */
  label: string
}

/** 단계 진행 표시. Figma: 컴포넌트 > 단계 진행 표시 */
export default function StepProgress({ current, total, label }: StepProgressProps) {
  return (
    <div className={styles.progress}>
      <div className={styles.bars} aria-hidden="true">
        {Array.from({ length: total }, (_, i) => (
          <span
            key={i}
            className={`${styles.bar} ${i < current ? styles.done : i === current ? styles.current : ''}`}
          />
        ))}
      </div>
      <p className={styles.label}>
        {current + 1} / {total}단계 · {label}
      </p>
    </div>
  )
}
