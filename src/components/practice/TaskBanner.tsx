import styles from './TaskBanner.module.css'

/** 오늘 할 일. Figma: 오늘 할 일 */
export default function TaskBanner({ task }: { task: string }) {
  return (
    <div className={styles.banner}>
      <span className={styles.name}>할 일</span>
      <p className={styles.task}>{task}</p>
    </div>
  )
}
