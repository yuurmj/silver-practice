import type { ReactNode } from 'react'
import styles from './Spotlight.module.css'

type SpotlightProps = {
  /** 안내가 켜져 있고, 이 칸이 눌러야 할 곳일 때: 어둡게 한 화면 위로 올린다 */
  active: boolean
  /** 안내가 켜져 있어서 이 칸을 누를 수 없을 때 (눌러야 할 곳이 아닌 칸) */
  locked: boolean
  className?: string
  children: ReactNode
}

/** 눌러야 할 곳을 어둡게 한 화면 위로 끌어올린다. 말풍선은 Coachmark가 따로 맡는다. */
export default function Spotlight({ active, locked, className, children }: SpotlightProps) {
  return (
    <div className={[styles.spot, active ? styles.active : '', className].filter(Boolean).join(' ')} inert={locked}>
      {children}
    </div>
  )
}
