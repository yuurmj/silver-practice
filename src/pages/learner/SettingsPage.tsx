// SC-07 설정 (SRS 이름). 글자 크기·도움말 시간·로그아웃. Figma: 02 학습자 화면 > SC-07 글자 설정
import { useState } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import TopBar from '../../components/layout/TopBar'
import Button from '../../components/ui/Button'
import ConfirmDialog from '../../components/ui/ConfirmDialog'
import { logout } from '../../lib/auth'
import { useSession } from '../../lib/session'
import { useSettings, type IdleSeconds, type TextSize } from '../../lib/settings'
import { useGoBack } from '../../lib/useGoBack'
import styles from './SettingsPage.module.css'

const TEXT_SIZES: { value: TextSize; label: string }[] = [
  { value: 'normal', label: '보통' },
  { value: 'large', label: '크게' },
  { value: 'xlarge', label: '아주 크게' },
]

const IDLE_OPTIONS: { value: IdleSeconds; label: string }[] = [
  { value: 30, label: '30초' },
  { value: 60, label: '60초' },
  { value: 90, label: '90초' },
  { value: 0, label: '안 함' },
]

export default function SettingsPage() {
  const goBack = useGoBack()
  const navigate = useNavigate()
  const setLearnerId = useSession((s) => s.setLearnerId)
  const [askLogout, setAskLogout] = useState(false)
  const learnerId = useSession((s) => s.learnerId)
  const textSize = useSettings((s) => s.textSize)
  const idleSeconds = useSettings((s) => s.idleSeconds)
  const setTextSize = useSettings((s) => s.setTextSize)
  const setIdleSeconds = useSettings((s) => s.setIdleSeconds)

  if (!learnerId) return <Navigate to="/" replace />

  const textLabel = TEXT_SIZES.find((o) => o.value === textSize)?.label
  const idleLabel = IDLE_OPTIONS.find((o) => o.value === idleSeconds)?.label

  return (
    <div className={styles.page}>
      <TopBar title="설정" onBack={goBack} backLabel="이전" />

      <main className={styles.content}>
        <section className={styles.section} aria-labelledby="text-size-title">
          <h2 className={styles.title} id="text-size-title">
            글자 크기
          </h2>
          <p className={styles.desc}>고르면 모든 화면에 바로 적용돼요.</p>
          <div className={`${styles.options} ${styles.three}`} role="group" aria-labelledby="text-size-title">
            {TEXT_SIZES.map((o) => (
              <Button
                key={o.value}
                variant={textSize === o.value ? 'primary' : 'secondary'}
                aria-pressed={textSize === o.value}
                onClick={() => setTextSize(o.value)}
              >
                {o.label}
              </Button>
            ))}
          </div>
          <p className={styles.current} aria-live="polite">
            지금 고른 것: {textLabel}
          </p>
        </section>

        <section className={styles.section} aria-labelledby="idle-title">
          <h2 className={styles.title} id="idle-title">
            도움말 보여 주는 시간
          </h2>
          <p className={styles.desc}>아무것도 누르지 않을 때 도움말을 보여 줘요. 보여 주기만 하고 연습은 끝나지 않아요.</p>
          <div className={`${styles.options} ${styles.two}`} role="group" aria-labelledby="idle-title">
            {IDLE_OPTIONS.map((o) => (
              <Button
                key={o.value}
                variant={idleSeconds === o.value ? 'primary' : 'secondary'}
                aria-pressed={idleSeconds === o.value}
                onClick={() => setIdleSeconds(o.value)}
              >
                {o.label}
              </Button>
            ))}
          </div>
          <p className={styles.current} aria-live="polite">
            지금 고른 것: {idleLabel}
          </p>
        </section>

        {/* 로그아웃 (FR-ACC-06). 홈에서 실수로 누르지 않도록 설정 화면 맨 아래에 두고 한 번 더 묻는다 */}
        <section className={styles.logout}>
          <Button variant="secondary" fullWidth onClick={() => setAskLogout(true)}>
            로그아웃
          </Button>
        </section>
      </main>

      {askLogout && (
        <ConfirmDialog
          title="로그아웃할까요?"
          primary={{ label: '계속 쓰기', onClick: () => setAskLogout(false) }}
          secondary={{
            label: '로그아웃',
            onClick: () => {
              void logout()
              setLearnerId(null)
              navigate('/', { replace: true })
            },
          }}
        >
          <p>다시 들어올 때는 로그인 코드와 PIN을 넣어야 해요. 연습 기록은 그대로 남아요.</p>
        </ConfirmDialog>
      )}
    </div>
  )
}
