import { Outlet } from 'react-router-dom'
import { usePreview, type PreviewSize } from '../../lib/preview'
import styles from './AppFrame.module.css'

const SIZES: { value: PreviewSize; label: string }[] = [
  { value: 'phone', label: '폰' },
  { value: 'tablet', label: '태블릿' },
]

/**
 * 화면을 감싸는 틀. PC 브라우저에서는 유리 베젤이 둘린 기기 화면처럼 보이고,
 * 실제 폰·태블릿에서는 틀 없이 화면을 꽉 채운다.
 * PC에서는 틀 밖 오른쪽 위의 버튼으로 폰/태블릿 크기를 바꿔 볼 수 있다(모든 화면 공통).
 */
export default function AppFrame() {
  const size = usePreview((s) => s.size)
  const setSize = usePreview((s) => s.setSize)

  return (
    <div className={styles.stage}>
      <div className={styles.previewSwitch} role="group" aria-label="미리보기 화면 크기">
        {SIZES.map((option) => (
          <button
            key={option.value}
            type="button"
            className={styles.previewButton}
            aria-pressed={size === option.value}
            onClick={() => setSize(option.value)}
          >
            {option.label}
          </button>
        ))}
      </div>
      <div className={`${styles.frame} ${styles[size]}`}>
        <div className={styles.screen}>
          <Outlet />
        </div>
      </div>
    </div>
  )
}
