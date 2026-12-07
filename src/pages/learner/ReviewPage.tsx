// SC-06 부분 복습: 다시 연습할 단계 고르기 → 고른 단계만 연습
// Figma: 02 학습자 화면 > SC-06 부분 복습 (연습 화면). 고르기 화면은 시안이 없어 SRS UC-11 ①②를 따라 만들었다.
import { useEffect, useState } from 'react'
import { Navigate, useNavigate, useParams } from 'react-router-dom'
import TopBar from '../../components/layout/TopBar'
import Button from '../../components/ui/Button'
import Notice from '../../components/ui/Notice'
import { getPracticeScenario, type PracticeScenario } from '../../lib/practice'
import { buildReviewSetup, collectReviewTargets, MAX_REVIEW_STEPS, type ReviewTarget } from '../../lib/practiceResult'
import { reviewKey, runKey, useRuns, type Run } from '../../lib/practiceRun'
import { getReviewPlan, whenSaved, type ReviewPlan } from '../../lib/practiceServer'
import { usesServer } from '../../lib/server'
import { useSession } from '../../lib/session'
import { PracticeRun } from './PracticePage'
import practice from './PracticePage.module.css'
import styles from './ReviewPage.module.css'

/** 서버가 알려 준 뽑힌 이유를 문구로 (예: "오답 2번 · 힌트 1번") */
function serverReasonText(reasons: ReviewPlan['reviewSteps'][number]['reasons']): string {
  return reasons.map((r) => (r.kind === 'errors' ? `오답 ${r.count}번` : `힌트 ${r.count}번`)).join(' · ')
}

export default function ReviewPage() {
  const { scenarioId = '' } = useParams()
  const navigate = useNavigate()
  const learnerId = useSession((s) => s.learnerId)
  const runs = useRuns((s) => s.runs)
  const history = useRuns((s) => s.history)

  // undefined: 불러오는 중, null: 없는 시나리오
  const [scenario, setScenario] = useState<PracticeScenario | null | undefined>(undefined)
  /** null이면 아직 손대지 않은 상태: 앞에서부터 3단계를 골라 둔다 */
  const [selected, setSelected] = useState<string[] | null>(null)
  const [tooMany, setTooMany] = useState(false)
  const assignmentId = learnerId ? runs[runKey(learnerId, scenarioId)]?.assignmentId : undefined
  /** 서버 모드: 서버 기록 기준의 다시 연습할 단계 (undefined: 불러오는 중) */
  const [serverTargets, setServerTargets] = useState<ReviewTarget[] | undefined>(undefined)
  const mainVersion = learnerId ? runs[runKey(learnerId, scenarioId)]?.updatedAt : undefined
  const reviewStatus = learnerId ? runs[reviewKey(learnerId, scenarioId)]?.status : undefined

  useEffect(() => {
    let cancelled = false
    // 원래 연습이 과제였으면 그 과제의 목표값으로 판정·미리 채우기를 한다 (FR-REV-04)
    getPracticeScenario(scenarioId, assignmentId).then((data) => {
      if (!cancelled) setScenario(data)
    })
    return () => {
      cancelled = true
    }
  }, [scenarioId, assignmentId])

  useEffect(() => {
    if (!usesServer || !learnerId || !scenario) return
    let cancelled = false
    // 방금 끝낸 연습을 서버가 반영한 뒤에 읽는다
    Promise.all([whenSaved(runKey(learnerId, scenario.id)), whenSaved(reviewKey(learnerId, scenario.id))])
      .then(() => getReviewPlan(scenario.id, assignmentId))
      .then((plan) => {
        if (cancelled) return
        setServerTargets(
          plan.reviewSteps.map((t) => ({
            stepId: t.stepId,
            label: scenario.steps.find((st) => st.id === t.stepId)?.label ?? t.label,
            reason: serverReasonText(t.reasons),
            streak: t.consecutiveCleanCount,
          })),
        )
      })
      .catch((e) => {
        console.warn('[ReviewPage] 다시 연습할 단계를 서버에서 불러오지 못했어요', e)
        if (!cancelled) setServerTargets([])
      })
    return () => {
      cancelled = true
    }
  }, [learnerId, scenario, assignmentId, mainVersion, reviewStatus])

  if (!learnerId) return <Navigate to="/" replace />
  if (scenario === null) return <Navigate to="/home" replace />
  if (!scenario) return null
  if (usesServer && serverTargets === undefined) return null

  const rKey = reviewKey(learnerId, scenario.id)
  const mKey = runKey(learnerId, scenario.id)
  const reviewRun = runs[rKey]

  // 하던 복습이 있으면 연습 화면으로 (새로고침 복원과 이어 하기 창은 연습 화면이 맡는다)
  if (reviewRun && reviewRun.status !== 'completed') {
    return <PracticeRun key={rKey} scenario={scenario} learnerId={learnerId} mode="solo" review />
  }

  const allRuns = [runs[mKey], ...(history[mKey] ?? []), runs[rKey], ...(history[rKey] ?? [])].filter(
    (r): r is Run => Boolean(r),
  )
  // 서버 모드에서는 서버가 정한 목록을 쓴다(다른 기기에서 한 연습도 반영, 서버가 받아 주는 단계만 고를 수 있음)
  const targets = usesServer && serverTargets ? serverTargets : collectReviewTargets(scenario, allRuns)
  const chosen = selected ?? targets.slice(0, MAX_REVIEW_STEPS).map((t) => t.stepId)

  const toggle = (stepId: string) => {
    if (chosen.includes(stepId)) {
      setTooMany(false)
      setSelected(chosen.filter((id) => id !== stepId))
    } else if (chosen.length >= MAX_REVIEW_STEPS) {
      // 한 번의 복습은 3단계까지 (BR-10)
      setTooMany(true)
    } else {
      setTooMany(false)
      setSelected([...chosen, stepId])
    }
  }

  const start = () => {
    if (chosen.length === 0) return
    useRuns.getState().start(rKey, scenario.id, 'solo', buildReviewSetup(scenario, chosen))
  }

  return (
    <div className={practice.page}>
      <TopBar title={scenario.name} subtitle="다시 연습" onQuit={() => navigate('/home')} />

      <main className={practice.content}>
        {targets.length === 0 ? (
          <>
            {/* 다시 연습할 단계가 없을 때: 그 사실과 전체 연습 다시 하기 (FR-REV-06) */}
            <h2 className={practice.question}>지금은 다시 연습할 단계가 없어요</h2>
            <p className={styles.lead}>처음부터 혼자 해 보면서 다시 확인해 볼 수 있어요.</p>
          </>
        ) : (
          <>
            <h2 className={practice.question}>다시 연습할 단계를 골라 주세요</h2>
            <p className={styles.lead}>
              한 번에 {MAX_REVIEW_STEPS}단계까지 고를 수 있어요. 고른 단계만 순서대로 연습해요.
            </p>
            <ul className={styles.list}>
              {targets.map((t) => {
                const on = chosen.includes(t.stepId)
                return (
                  <li key={t.stepId}>
                    <button
                      type="button"
                      className={`${styles.option} ${on ? styles.selected : ''}`}
                      aria-pressed={on}
                      onClick={() => toggle(t.stepId)}
                    >
                      <span className={styles.optionText}>
                        <span className={styles.optionLabel}>{t.label}</span>
                        {/* 뽑힌 이유 (FR-REV-01) */}
                        <span className={styles.optionReason}>
                          {t.reason}
                          {t.streak > 0 ? ' · 한 번 더 잘하면 빠져요' : ''}
                        </span>
                      </span>
                      <span className={on ? styles.markOn : styles.markOff}>{on ? '✓ 선택됨' : '고르기'}</span>
                    </button>
                  </li>
                )
              })}
            </ul>
            {tooMany && (
              <Notice title={`${MAX_REVIEW_STEPS}단계까지 고를 수 있어요`}>
                고른 단계 하나를 빼고 골라 주세요. 남은 단계는 다음 연습에서 고를 수 있어요.
              </Notice>
            )}
            {chosen.length === 0 && (
              <Notice title="단계를 골라 주세요">다시 연습할 단계를 하나 이상 골라 주세요.</Notice>
            )}
          </>
        )}
      </main>

      <footer className={practice.footer}>
        {targets.length === 0 ? (
          <div className={practice.footerInner}>
            <Button fullWidth onClick={() => navigate(`/practice/${scenario.id}/solo`)}>
              처음부터 혼자 해 보기
            </Button>
            <Button fullWidth variant="secondary" onClick={() => navigate('/home')}>
              홈으로
            </Button>
          </div>
        ) : (
          <Button fullWidth disabled={chosen.length === 0} onClick={start}>
            고른 단계만 다시 연습
          </Button>
        )}
      </footer>
    </div>
  )
}
