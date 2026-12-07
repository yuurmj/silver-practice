// SC-05 연습 결과 (부분 복습 결과도 같은 화면). Figma: 02 학습자 화면 > SC-05 연습 결과
import { useEffect, useState } from 'react'
import { Navigate, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import TopBar from '../../components/layout/TopBar'
import Button from '../../components/ui/Button'
import { reportLoadError } from '../../lib/api'
import { getPracticeScenario, type PracticeScenario } from '../../lib/practice'
import { collectReviewTargets, pickResultRun, summarizeRun, topicParticle } from '../../lib/practiceResult'
import { reviewKey, runKey, useRuns, type Run } from '../../lib/practiceRun'
import { useSession } from '../../lib/session'
import styles from './ResultPage.module.css'

export default function ResultPage({ review = false }: { review?: boolean }) {
  const { scenarioId = '' } = useParams()
  /** 연습 기록 목록에서 연 지난 결과: 시작 시각으로 찾는다 */
  const at = Number(useSearchParams()[0].get('at')) || null
  const navigate = useNavigate()
  const learnerId = useSession((s) => s.learnerId)
  const mainKey = runKey(learnerId ?? '', scenarioId)
  const rKey = reviewKey(learnerId ?? '', scenarioId)
  const key = review ? rKey : mainKey
  const runs = useRuns((s) => s.runs)
  const historyMap = useRuns((s) => s.history)
  const current = runs[key]
  const history = historyMap[key]

  // undefined: 불러오는 중, null: 없는 시나리오
  const [scenario, setScenario] = useState<PracticeScenario | null | undefined>(undefined)

  useEffect(() => {
    let cancelled = false
    getPracticeScenario(scenarioId).then((data) => {
      if (!cancelled) setScenario(data)
    }).catch(reportLoadError)
    return () => {
      cancelled = true
    }
  }, [scenarioId])

  if (!learnerId) return <Navigate to="/" replace />
  if (scenario === null) return <Navigate to="/home" replace />
  if (!scenario) return null

  const run = at
    ? [current, ...(history ?? [])].find((r) => r?.startedAt === at && r.status === 'completed')
    : pickResultRun(current, history)
  // 끝낸 연습이 없으면 보여 줄 결과가 없다
  if (!run) return <Navigate to="/home" replace />

  const results = summarizeRun(scenario, run)
  const reviewSteps = results.filter((r) => r.reviewTarget)
  const isSolo = run.mode === 'solo'
  const practiceSolo = !review && isSolo
  const practiceFollow = !review && !isSolo
  // 처음부터 다시 하기는 방금 한 방식 그대로
  const restart = () => navigate(isSolo ? `/practice/${scenario.id}/solo` : `/practice/${scenario.id}`)

  // 부분 복습 결과: 다시 연습한 단계가 복습 대상에서 빠졌는지 (BR-05, BR-09)
  const allRuns = [runs[mainKey], ...(historyMap[mainKey] ?? []), runs[rKey], ...(historyMap[rKey] ?? [])].filter(
    (r): r is Run => Boolean(r),
  )
  const remaining = review ? collectReviewTargets(scenario, allRuns) : []
  const reviewNote = (stepId: string, label: string) => {
    const target = remaining.find((t) => t.stepId === stepId)
    const name = `‘${label}’${topicParticle(label)}`
    if (!target) return `${name} 다시 연습할 단계에서 빠졌어요.`
    if (target.streak > 0) return `${name} 한 번 더 잘하면 다시 연습할 단계에서 빠져요.`
    return `${name} 다음에 한 번 더 연습해 봐요.`
  }

  return (
    <div className={styles.page}>
      {/* 나가는 버튼은 연습 화면의 "그만하기"처럼 오른쪽에 둔다 */}
      <TopBar title="연습 결과" onQuit={() => navigate('/home')} quitLabel="닫기" />

      <main className={styles.content}>
        <h2 className={styles.greeting}>끝까지 해내셨어요</h2>
        <p className={styles.subtitle}>
          {scenario.name} · {review ? '다시 연습' : isSolo ? '혼자 하기' : '따라 하기'}
        </p>

        <ul className={styles.list}>
          {results.map((r) => (
            <li key={r.stepId} className={styles.row}>
              <span className={styles.rowLabel}>{r.rowLabel}</span>
              {r.success ? (
                // 잘한 단계는 초록 글자 + 체크로 보여 준다 (색만으로 구분하지 않게 체크와 글자를 함께)
                <span className={styles.success}>
                  <span aria-hidden="true">✓ </span>
                  성공
                </span>
              ) : (
                <span className={r.reviewTarget ? styles.badge : styles.result}>{r.parts.join(' · ')}</span>
              )}
            </li>
          ))}
        </ul>

        {review &&
          results.map((r) => (
            <p key={r.stepId} className={styles.note}>
              {reviewNote(r.stepId, r.stepLabel)}
            </p>
          ))}
        {practiceSolo && reviewSteps.length > 0 && (
          <p className={styles.note}>다시 연습할 단계: {reviewSteps.map((r) => r.stepLabel).join(' · ')}</p>
        )}
        {practiceSolo && reviewSteps.length === 0 && (
          <p className={styles.note}>다시 연습할 단계가 없어요. 잘 하셨어요.</p>
        )}
        {practiceFollow && (
          <p className={styles.note}>
            따라 하기에서는 다시 연습할 단계를 정하지 않아요. 이제 안내 없이 혼자 해 볼까요?
          </p>
        )}
      </main>

      <footer className={styles.footer}>
        {review && remaining.length > 0 && (
          <>
            <Button fullWidth onClick={() => navigate(`/review/${scenario.id}`)}>
              남은 단계 다시 연습하기
            </Button>
            <Button fullWidth variant="secondary" onClick={() => navigate('/home')}>
              홈으로
            </Button>
          </>
        )}
        {review && remaining.length === 0 && (
          <Button fullWidth onClick={() => navigate('/home')}>
            홈으로
          </Button>
        )}
        {practiceSolo && reviewSteps.length > 0 && (
          <>
            <Button fullWidth onClick={() => navigate(`/review/${scenario.id}`)}>
              다시 연습할 단계만 하기
            </Button>
            <Button fullWidth variant="secondary" onClick={restart}>
              처음부터 다시 하기
            </Button>
          </>
        )}
        {practiceSolo && reviewSteps.length === 0 && (
          <Button fullWidth onClick={restart}>
            처음부터 다시 하기
          </Button>
        )}
        {practiceFollow && (
          <>
            <Button fullWidth onClick={() => navigate(`/practice/${scenario.id}/solo`)}>
              혼자 해 보기
            </Button>
            <Button fullWidth variant="secondary" onClick={restart}>
              처음부터 다시 하기
            </Button>
          </>
        )}
      </footer>
    </div>
  )
}
