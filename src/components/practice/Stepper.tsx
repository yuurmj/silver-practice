import Spotlight from './Spotlight'
import styles from './Stepper.module.css'

type StepperProps = {
  value: number
  unit: string
  min: number
  max: number
  /** 안내(코치마크)가 켜져 있으면 + 버튼을 눌러야 할 곳으로 올려 보여 준다 */
  guide?: boolean
  onChange: (value: number) => void
}

/** 인원처럼 숫자를 맞추는 − / + 버튼. Figma: 예약 따라 하기 3-4 인원 */
export default function Stepper({ value, unit, min, max, guide, onChange }: StepperProps) {
  const plus = (
    <button
      type="button"
      className={`${styles.button} ${styles.plus} ${guide ? styles.highlight : ''}`}
      aria-label={`${unit} 늘리기`}
      disabled={value >= max}
      onClick={() => onChange(value + 1)}
    >
      +
    </button>
  )

  return (
    <div className={styles.wrap}>
      <div className={styles.row}>
        <button
          type="button"
          className={`${styles.button} ${styles.minus}`}
          aria-label={`${unit} 줄이기`}
          disabled={value <= min}
          inert={guide}
          onClick={() => onChange(value - 1)}
        >
          -
        </button>
        <p className={styles.value} aria-live="polite">
          {value}
          {unit}
        </p>
        <Spotlight active={Boolean(guide)} locked={false}>
          {plus}
        </Spotlight>
      </div>
    </div>
  )
}
