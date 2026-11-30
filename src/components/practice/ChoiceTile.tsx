import styles from './ChoiceTile.module.css'

type ChoiceTileProps = {
  title: string
  sub: string
  selected?: boolean
  /** 눌러야 할 곳(코치마크가 가리키는 칸) */
  highlighted?: boolean
  /** 격자 안의 낮은 칸 */
  compact?: boolean
  onClick: () => void
}

/** 선택지 한 칸. Figma: 컴포넌트 > 선택지 */
export default function ChoiceTile({
  title,
  sub,
  selected = false,
  highlighted = false,
  compact = false,
  onClick,
}: ChoiceTileProps) {
  const classes = [
    styles.tile,
    compact ? styles.compact : '',
    selected ? styles.selected : '',
    highlighted ? styles.highlight : '',
  ]
    .filter(Boolean)
    .join(' ')
  return (
    <button type="button" className={classes} aria-pressed={selected} onClick={onClick}>
      <span className={styles.title}>{title}</span>
      <span className={styles.sub}>{sub}</span>
    </button>
  )
}
