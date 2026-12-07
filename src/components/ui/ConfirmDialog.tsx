import { useEffect, useRef, type ReactNode } from 'react'
import Button from './Button'
import styles from './ConfirmDialog.module.css'

type Action = { label: string; onClick: () => void }

type ConfirmDialogProps = {
  title: string
  children: ReactNode
  /** 안전한 쪽(계속하기 등). Esc를 눌러도 이쪽으로 닫힌다. */
  primary: Action
  /** 되돌리기 어려운 쪽(그만하기 등) */
  secondary: Action
}

/** 되돌리기 어려운 동작 앞에서 한 번 더 묻는 창. 브라우저 기본 dialog라 뒤 화면은 자동으로 막힌다. */
export default function ConfirmDialog({ title, children, primary, secondary }: ConfirmDialogProps) {
  const ref = useRef<HTMLDialogElement>(null)

  useEffect(() => {
    const dialog = ref.current
    if (dialog && !dialog.open) dialog.showModal()
  }, [])

  return (
    <dialog
      ref={ref}
      className={styles.dialog}
      aria-labelledby="confirm-title"
      onCancel={(event) => {
        event.preventDefault()
        primary.onClick()
      }}
    >
      <h2 id="confirm-title" className={styles.title}>
        {title}
      </h2>
      <div className={styles.body}>{children}</div>
      <div className={styles.actions}>
        <Button fullWidth onClick={primary.onClick}>
          {primary.label}
        </Button>
        <Button fullWidth variant="secondary" onClick={secondary.onClick}>
          {secondary.label}
        </Button>
      </div>
    </dialog>
  )
}
