// SC-02 학습자 홈. Figma: 02 학습자 화면 > SC-02 학습자 홈
import { useEffect, useState } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import Button from '../../components/ui/Button'
import { getLearnerHome, type LearnerHome } from '../../lib/learner'
import { useSession } from '../../lib/session'
import styles from './HomePage.module.css'

export default function HomePage() {
  const navigate = useNavigate()
  const learnerId = useSession((s) => s.learnerId)
  const [home, setHome] = useState<LearnerHome | null>(null)

  useEffect(() => {
    if (!learnerId) return
    let cancelled = false
    getLearnerHome(learnerId).then((data) => {
      if (!cancelled) setHome(data)
    })
    return () => {
      cancelled = true
    }
  }, [learnerId])

  if (!learnerId) return <Navigate to="/" replace />
  if (!home) return null

  const { name, assignment, review, otherScenarios } = home

  return (
    <div className={styles.page}>
      <header className={styles.header}>
        <Button variant="text" onClick={() => navigate('/settings')}>
          글자 설정
        </Button>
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
              onClick={() => navigate(`/practice/${assignment.scenarioId}`)}
            >
              시작하기 <span aria-hidden="true">→</span>
            </Button>
          </section>
        )}

        {review && (
          <section className={styles.section} aria-labelledby="review-title">
            <h2 className={styles.sectionTitle} id="review-title">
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
        )}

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
                  onClick={() => navigate(`/practice/${scenario.id}`)}
                >
                  <span className={styles.rowName}>{scenario.title}</span>
                  <span className={styles.rowSub}>{scenario.subtitle}</span>
                </button>
              </li>
            ))}
          </ul>
        </section>
      </main>
    </div>
  )
}
