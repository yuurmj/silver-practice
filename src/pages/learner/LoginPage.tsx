// SC-01 로그인 (로그인 코드 + PIN 4자리). Figma: 02 학습자 화면 > SC-01 (3가지 상태)
import { useEffect, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import Button from '../../components/ui/Button'
import Notice from '../../components/ui/Notice'
import {
  LOGIN_CODE_LENGTH,
  LOGIN_CODE_PATTERN,
  MAX_FAILED_ATTEMPTS,
  PIN_LENGTH,
  login,
} from '../../lib/auth'
import { useSession } from '../../lib/session'
import PinInput from './PinInput'
import styles from './LoginPage.module.css'

export default function LoginPage() {
  const navigate = useNavigate()
  const signIn = useSession((s) => s.signIn)
  const [code, setCode] = useState('')
  const [pin, setPin] = useState('')
  const [failedCount, setFailedCount] = useState(0)
  const [lockedUntil, setLockedUntil] = useState(0)
  const [submitting, setSubmitting] = useState(false)

  const isLocked = lockedUntil > 0

  // 제한 시간이 끝나면 다시 로그인할 수 있게 푼다
  useEffect(() => {
    if (!isLocked) return
    const timer = setTimeout(() => {
      setLockedUntil(0)
      setFailedCount(0)
    }, Math.max(lockedUntil - Date.now(), 0))
    return () => clearTimeout(timer)
  }, [isLocked, lockedUntil])

  const canSubmit =
    LOGIN_CODE_PATTERN.test(code) && pin.length === PIN_LENGTH && !isLocked && !submitting

  const handleCodeChange = (value: string) => {
    // 영문은 자동으로 대문자가 된다 (FR-ACC-03)
    setCode(value.toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, LOGIN_CODE_LENGTH))
  }

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (!canSubmit) return
    setSubmitting(true)
    try {
      const result = await login(code, pin)
      if (result.ok) {
        signIn(result.userId, result.role)
        // 역할에 맞는 첫 화면 (FR-ACC-05)
        navigate(result.role === 'instructor' ? '/instructor' : '/home')
      } else if (result.reason === 'locked') {
        setFailedCount(MAX_FAILED_ATTEMPTS)
        setLockedUntil(result.lockedUntil)
      } else {
        setFailedCount(result.failedCount)
      }
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <form className={styles.page} onSubmit={handleSubmit} noValidate>
      <main className={styles.content}>
        <header className={styles.header}>
          <h1 className={styles.title}>로그인</h1>
          <p className={styles.lead}>
            선생님이 알려 준 로그인 코드와
            <br />
            PIN을 넣어 주세요.
          </p>
        </header>

        <div className={styles.field}>
          <label className={styles.label} htmlFor="login-code">
            로그인 코드
          </label>
          <input
            id="login-code"
            className={styles.input}
            type="text"
            value={code}
            placeholder="예: KA2817"
            autoComplete="off"
            autoCapitalize="characters"
            spellCheck={false}
            disabled={isLocked}
            aria-describedby="login-code-help"
            onChange={(e) => handleCodeChange(e.target.value)}
          />
          <p className={styles.help} id="login-code-help">
            영문은 자동으로 대문자가 돼요.
          </p>
        </div>

        <div className={styles.field}>
          <p className={styles.label} id="login-pin-label">
            PIN (숫자 4자리)
          </p>
          <PinInput value={pin} onChange={setPin} disabled={isLocked} labelledBy="login-pin-label" />
        </div>

        {isLocked ? (
          <Notice title="5분 동안 로그인할 수 없어요">
            <p>5번 틀렸어요. 5분 뒤에 다시 해 보거나 선생님께 도움을 받으세요.</p>
          </Notice>
        ) : (
          failedCount > 0 && (
            <Notice title="로그인 코드나 PIN이 맞지 않아요">
              <p>다시 확인하고 한 번 더 넣어 주세요.</p>
              <p>
                지금 {failedCount}번 틀렸어요. {MAX_FAILED_ATTEMPTS}번 틀리면 5분 동안 로그인할 수
                없어요.
              </p>
            </Notice>
          )
        )}
      </main>

      <footer className={styles.footer}>
        <Button type="submit" fullWidth disabled={!canSubmit}>
          로그인
        </Button>
        <p className={styles.footnote}>
          {isLocked ? '선생님께 말씀하면 도와 드려요.' : '처음이라 어려우면 선생님께 말씀해 주세요.'}
        </p>
      </footer>
    </form>
  )
}
