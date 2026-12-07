// SC-02 학습자 홈. Figma: 02 학습자 화면 > SC-02 학습자 홈
import { useEffect, useState } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import Button from '../../components/ui/Button'
import { getLearnerHome, type LearnerHome } from '../../lib/learner'
import { getPracticeScenario, type PracticeScenario } from '../../lib/practice'
import { collectReviewTargets } from '../../lib/practiceResult'
import { reviewKey, runKey, useRuns, type Run } from '../../lib/practiceRun'
import { useSession } from '../../lib/session'
import styles from './HomePage.module.css'

/** 예: "12월 5일 토요일" */
function todayLabel(now = new Date()) {
  return now.toLocaleDateString('ko-KR', { month: 'long', day: 'numeric', weekday: 'long' })
}

function GearIcon() {
  return (
    <svg className={styles.gear} viewBox="0 0 24 24" aria-hidden="true" focusable="false">
      <path
        fill="none"
        stroke="currentColor"
        strokeWidth="2"
        strokeLinecap="round"
        strokeLinejoin="round"
        d="M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6Z M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1Z"
      />
    </svg>
  )
}

export default function HomePage() {
  const navigate = useNavigate()
  const learnerId = useSession((s) => s.learnerId)
  const role = useSession((s) => s.role)
  const [home, setHome] = useState<LearnerHome | null>(null)
  /** 다시 연습할 단계를 계산하려고 불러 둔 시나리오들 */
  const [scenarios, setScenarios] = useState<PracticeScenario[]>([])
  const runs = useRuns((s) => s.runs)
  const history = useRuns((s) => s.history)

  useEffect(() => {
    if (!learnerId) return
    let cancelled = false
    getLearnerHome(learnerId).then(async (data) => {
      const ids = [...new Set([...(data.assignment ? [data.assignment.scenarioId] : []), ...data.otherScenarios.map((o) => o.id)])]
      const loaded = await Promise.all(ids.map((id) => getPracticeScenario(id)))
      if (cancelled) return
      setHome(data)
      setScenarios(loaded.filter((sc): sc is PracticeScenario => sc !== null))
    })
    return () => {
      cancelled = true
    }
  }, [learnerId])

  if (role === 'instructor') return <Navigate to="/instructor" replace />
  if (!learnerId) return <Navigate to="/" replace />
  if (!home) return null

  const { name, assignment, otherScenarios } = home

  // 다시 연습할 단계: 연습 기록에서 계산한다 (BR-03, BR-05). 시나리오마다 한 묶음
  const reviews = scenarios.flatMap((sc) => {
    const keys = [runKey(learnerId, sc.id), reviewKey(learnerId, sc.id)]
    const all = keys.flatMap((k) => [runs[k], ...(history[k] ?? [])]).filter((r): r is Run => Boolean(r))
    const targets = collectReviewTargets(sc, all)
    return targets.length > 0 ? [{ scenarioId: sc.id, scenarioTitle: sc.name, stepNames: targets.map((t) => t.label) }] : []
  })

  return (
    <div className={styles.page}>
      <header className={styles.header}>
        {/* 왼쪽: 오늘 날짜. 서비스 이름이 정해지면 이 자리에 함께 둔다 */}
        <p className={styles.today}>{todayLabel()}</p>
        <button type="button" className={styles.settings} onClick={() => navigate('/settings')}>
          <GearIcon />
          설정
        </button>
      </header>

      <main className={styles.content}>
        <h1 className={styles.greeting}>
          {name} 님,
          <br />
          안녕하세요
        </h1>

        {assignment && (
          <section className={styles.assignment} aria-labelledby="assignment-label">
            <p className={styles.assignmentLabel} id="assignment-label">
              선생님이 내 주신 연습
            </p>
            <h2 className={styles.assignmentTitle}>{assignment.title}</h2>
            <div className={styles.assignmentSummary}>
              {assignment.summaryLines.map((line) => (
                <p key={line}>{line}</p>
              ))}
            </div>
            <Button
              className={styles.assignmentButton}
              variant="inverse"
              fullWidth
              onClick={() => navigate(`/start/${assignment.scenarioId}`, { state: { assigned: true } })}
            >
              시작하기 <span aria-hidden="true">→</span>
            </Button>
          </section>
        )}

        {reviews.map((review) => (
          <section key={review.scenarioId} className={styles.section} aria-labelledby={`review-title-${review.scenarioId}`}>
            <h2 className={styles.sectionTitle} id={`review-title-${review.scenarioId}`}>
              다시 연습할 단계
            </h2>
            <p className={styles.sectionText}>
              {review.scenarioTitle} · {review.stepNames.join(', ')}
            </p>
            <Button
              className={styles.sectionButton}
              variant="secondary"
              fullWidth
              onClick={() => navigate(`/review/${review.scenarioId}`)}
            >
              이 단계만 연습하기
            </Button>
          </section>
        ))}

        <section className={styles.section} aria-labelledby="others-title">
          <h2 className={styles.sectionTitle} id="others-title">
            다른 연습
          </h2>
          <ul className={styles.list}>
            {otherScenarios.map((scenario) => (
              <li key={scenario.id}>
                <button
                  type="button"
                  className={styles.row}
                  onClick={() => navigate(`/start/${scenario.id}`)}
                >
                  <span className={styles.rowName}>{scenario.title}</span>
                  <span className={styles.rowSub}>{scenario.subtitle}</span>
                </button>
              </li>
            ))}
          </ul>
        </section>

        {/* 지난 연습 기록 (FR-RES-02) */}
        <Button variant="secondary" fullWidth onClick={() => navigate('/records')}>
          지난 연습 기록 보기
        </Button>
      </main>
    </div>
  )
}
