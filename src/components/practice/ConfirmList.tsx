import Button from '../ui/Button'
import Spotlight from './Spotlight'
import styles from './ConfirmList.module.css'

export type ConfirmRow = {
  key: string
  /** 항목 이름 (예: 음료) */
  label: string
  /** 고른 값 (예: 카페 라떼) */
  value: string
}

type ConfirmListProps = {
  rows: ConfirmRow[]
  onChange: (key: string) => void
  /** 눌러야 할 "바꾸기" 줄. 있으면 그 버튼만 밝히고 나머지는 막는다 (수정 목표 안내) */
  guideKey?: string
}

/** 마지막 확인 화면의 고른 내용 목록. Figma: 주문 내용 / 예약 내용 */
export default function ConfirmList({ rows, onChange, guideKey }: ConfirmListProps) {
  return (
    <ul className={styles.list}>
      {rows.map((row) => (
        <li key={row.key} className={styles.row}>
          <div className={styles.text}>
            <span className={styles.label}>{row.label}</span>
            <span className={styles.value}>{row.value}</span>
          </div>
          <Spotlight active={row.key === guideKey} locked={guideKey !== undefined && row.key !== guideKey}>
            <Button
              variant="secondary"
              className={row.key === guideKey ? styles.highlight : undefined}
              aria-label={`${row.label} 바꾸기`}
              onClick={() => onChange(row.key)}
            >
              바꾸기
            </Button>
          </Spotlight>
        </li>
      ))}
    </ul>
  )
}
