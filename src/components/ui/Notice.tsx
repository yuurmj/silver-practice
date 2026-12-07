import type { ReactNode } from 'react'
import styles from './Notice.module.css'

type NoticeProps = {
  title: string
  children: ReactNode
  /** 바로 알려야 하면 alert, 조용히 알리면 status */
  role?: 'alert' | 'status'
}

/** 안내 상자. 틀렸을 때도 빨간색 대신 갈색 테두리를 쓴다. */
export default function Notice({ title, children, role = 'alert' }: NoticeProps) {
  return (
    <div className={styles.notice} role={role}>
      <p className={styles.title}>{title}</p>
      <div className={styles.body}>{children}</div>
    </div>
  )
}
