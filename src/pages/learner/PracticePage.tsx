// SC-03 연습(따라 하기·혼자 하기)과 SC-04 수정 화면. Figma: 02 학습자 화면 > SC-03 연습 1-5 ~ 5-5, 예약 따라 하기 1-4 ~ 4-4, SC-04 수정 화면
import { useEffect, useRef, useState, type ReactNode } from 'react'
import { Navigate, useLocation, useNavigate, useParams } from 'react-router-dom'
import TopBar from '../../components/layout/TopBar'
import ChoiceTile from '../../components/practice/ChoiceTile'
import ConfirmList from '../../components/practice/ConfirmList'
import Coachmark from '../../components/practice/Coachmark'
import Spotlight from '../../components/practice/Spotlight'
import StepProgress from '../../components/practice/StepProgress'
import Stepper from '../../components/practice/Stepper'
import TaskBanner from '../../components/practice/TaskBanner'
import Button from '../../components/ui/Button'
import ConfirmDialog from '../../components/ui/ConfirmDialog'
import Notice from '../../components/ui/Notice'
import { getLearnerHome } from '../../lib/learner'
import {
  answerSummary,
  getPracticeScenario,
  isAnswerCorrect,
  targetAnswer,
  type EditGoal,
  type PracticeScenario,
  type PracticeStep,
} from '../../lib/practice'
import { prefillSentence } from '../../lib/practiceResult'
import { reviewKey, runKey, useRuns, type RunMode } from '../../lib/practiceRun'
import { useSession } from '../../lib/session'
import { useSettings } from '../../lib/settings'
import { useIdle } from '../../lib/useIdle'
import styles from './PracticePage.module.css'

/** 코치마크를 눌러야 할 칸의 어느 쪽에 맞출지: 왼쪽 칸은 왼쪽, 오른쪽 칸은 오른쪽, 가운데 칸은 가운데 */
function coachAlign(index: number, columns: number): 'start' | 'center' | 'end' {
  const column = index % columns
  if (column === 0) return 'start'
  return column === columns - 1 ? 'end' : 'center'
}

export default function PracticePage({ mode = 'follow' }: { mode?: RunMode }) {
  const { scenarioId = '' } = useParams()
  const learnerId = useSession((s) => s.learnerId)
  /** 선생님이 내 준 과제로 들어왔으면 과제의 수정 목표를 쓴다 (FR-EDT-07) */
  const assigned = Boolean((useLocation().state as { assigned?: boolean } | null)?.assigned)

  // undefined: 불러오는 중, null: 없는 시나리오
  const [loaded, setLoaded] = useState<
    { scenario: PracticeScenario | null; editGoal?: EditGoal; assignmentId?: string } | undefined
  >(undefined)

  useEffect(() => {
    let cancelled = false
    // 과제로 들어왔으면 과제를 먼저 찾고, 그 과제의 목표값으로 채운 시나리오를 불러온다 (DR-01)
    const homeLoad = assigned && learnerId ? getLearnerHome(learnerId) : Promise.resolve(null)
    homeLoad.then(async (home) => {
      const assignment = home?.assignment?.scenarioId === scenarioId ? home.assignment : undefined
      const scenario = await getPracticeScenario(scenarioId, assignment?.assignmentId)
      if (cancelled) return
      setLoaded({ scenario, editGoal: assignment?.editGoal, assignmentId: assignment?.assignmentId })
    })
    return () => {
      cancelled = true
    }
  }, [scenarioId, assigned, learnerId])

  if (!learnerId) return <Navigate to="/" replace />
  if (loaded?.scenario === null) return <Navigate to="/home" replace />
  if (!loaded?.scenario) return null
  const { scenario, editGoal, assignmentId } = loaded
  return (
    <PracticeRun
      key={`${scenario.id}-${mode}`}
      scenario={scenario}
      learnerId={learnerId}
      mode={mode}
      editGoal={editGoal}
      assignmentId={assignmentId}
    />
  )
}

/** 수정 화면 질문: "온도를 골라 주세요" → "온도를 다시 골라 주세요" (Figma SC-04) */
function editQuestion(question: string): string {
  return question.replace(/(골라|정해) 주세요$/, '다시 $1 주세요')
}

/** 확인 단계의 최종 판정 기준: 수정 목표가 있는 단계는 바뀐 값, 나머지는 과제 목표값 */
function expectedAnswer(step: PracticeStep, goal: EditGoal | undefined) {
  return goal?.stepId === step.id ? goal.value : targetAnswer(step)
}

/** 새로 나타난 안내가 창 밖에 있으면 보이게 스크롤한다 */
function Reveal({ children }: { children: ReactNode }) {
  const ref = useRef<HTMLDivElement>(null)
  useEffect(() => {
    ref.current?.scrollIntoView({ block: 'nearest' })
  }, [])
  return <div ref={ref}>{children}</div>
}

type Ask = 'resume' | 'quit' | 'cancel' | null

type PracticeRunProps = {
  scenario: PracticeScenario
  learnerId: string
  mode: RunMode
  /** 부분 복습(SC-06). 복습 기록은 원래 연습과 따로 저장한다 */
  review?: boolean
  /** 과제의 수정 목표. 새 연습을 시작할 때만 쓴다 (이어 하는 연습은 저장된 값을 쓴다) */
  editGoal?: EditGoal
  /** 과제로 시작했으면 과제 id (서버 세션을 이 과제로 만든다) */
  assignmentId?: string
}

export function PracticeRun({ scenario, learnerId, mode, review = false, editGoal, assignmentId }: PracticeRunProps) {
  const navigate = useNavigate()
  const key = review ? reviewKey(learnerId, scenario.id) : runKey(learnerId, scenario.id)
  const saved = useRuns((s) => s.runs[key])
  const store = useRuns.getState
  const idleSeconds = useSettings((s) => s.idleSeconds)

  /** 중단했던 연습이 있으면 처음에 이어 할지 묻는다 (FR-PRC-07). 새로고침은 묻지 않고 그대로 복원한다 (NFR-13). */
  const [ask, setAsk] = useState<Ask>(() => {
    const saved = useRuns.getState().runs[key]
    return saved?.status === 'aborted' && saved.mode === mode ? 'resume' : null
  })
  /** 틀리게 제출한 단계 (안내 문구를 보여 준다) */
  const [wrongStep, setWrongStep] = useState<string | null>(null)
  /** "설명 다시 보기"를 누른 단계. 따라 하기는 안내를 다시 띄우고, 혼자 하기는 설명 문구만 보여 준다 */
  const [replayId, setReplayId] = useState<string | null>(null)
  /** 혼자 하기에서 "힌트 보기"를 누른 단계: 눌러야 할 곳을 알려 준다 */
  const [hintId, setHintId] = useState<string | null>(null)
  const solo = mode === 'solo'

  useEffect(() => {
    const state = useRuns.getState()
    const existing = state.runs[key]
    // 부분 복습은 고르기 화면(ReviewPage)에서 먼저 만든다. 여기서는 새로고침 복원만 한다
    if (review) {
      if (existing?.status === 'in_progress') state.touch(key)
      return
    }
    // 끝낸 연습이 있거나, 다른 방식(따라 하기 ↔ 혼자 하기)으로 하던 연습이 있으면 새로 시작한다. 이전 연습은 보관된다.
    if (!existing || existing.status === 'completed' || existing.mode !== mode)
      state.start(key, scenario.id, mode, undefined, editGoal, assignmentId)
    else if (existing.status === 'in_progress') state.touch(key)
  }, [key, scenario.id, mode, review, editGoal, assignmentId])

  const { steps } = scenario
  // 다른 방식으로 하던 연습이 아직 남아 있으면(새로 시작하기 직전) 그리지 않는다
  const current = saved?.mode === mode ? saved : undefined
  const step = current ? steps[current.index] : undefined
  const goal = current?.editGoal
  /** 수정 화면(SC-04)인지: 확인 화면에서 "바꾸기"로 들어온 상태 */
  const editMode = Boolean(current?.editing) && step?.kind !== 'confirm'
  /** 확인 단계인데 수정 목표를 아직 안 따랐는지 */
  const goalPending = step?.kind === 'confirm' && goal !== undefined && current?.answers[goal.stepId] !== goal.value
  /** 수정 화면에서 짚어 줄 칸: 수정 목표 단계의 목표값 (선택 단계만) */
  const editTargetId =
    editMode && goal?.stepId === step?.id && step?.kind === 'choice' && current?.answers[step.id] !== goal?.value
      ? String(goal?.value)
      : null
  /** 안내를 닫았는지 기억할 이름: 단계마다, 수정 화면과 수정 목표 안내는 따로 */
  const guideId = !step ? '' : editMode ? `edit-${step.id}` : goalPending ? `goal-${step.id}` : step.id
  /** 수정 화면은 짚어 줄 칸이 있을 때만 안내한다 */
  const guideAvailable = !editMode || editTargetId !== null
  /** 눌러야 할 곳 안내(어둡게 + 말풍선): 따라 하기는 단계마다 먼저, 혼자 하기는 힌트를 요청했을 때만 */
  const guide = Boolean(
    current &&
      step &&
      (solo
        ? hintId === step.id
        : (guideAvailable && !current.guideOff && !current.guideClosed.includes(guideId)) || replayId === step.id),
  )
  const explaining = solo && step !== undefined && replayId === step.id
  const idle = useIdle(
    idleSeconds,
    Boolean(current) && current?.status === 'in_progress' && !guide && !explaining && ask === null,
    step?.id ?? '',
  )

  if (!current || !step) return null
  const run = current

  // 진행 순서: 전체 연습은 모든 단계, 부분 복습은 고른 단계만 시나리오 순서대로 (FR-REV-03)
  const isReview = Boolean(run.reviewStepIds)
  const order = run.reviewStepIds
    ? steps.flatMap((st, i) => (run.reviewStepIds?.includes(st.id) ? [i] : []))
    : steps.map((_, i) => i)
  const pos = order.indexOf(run.index)
  const nextIndex = pos >= 0 ? order[pos + 1] : undefined
  const prevIndex = pos > 0 ? order[pos - 1] : undefined
  const resultPath = isReview ? `/review/${scenario.id}/result` : `/practice/${scenario.id}/result`

  const confirmIndex = steps.length - 1
  const answer = run.answers[step.id]
  const isCorrect = isAnswerCorrect(step, answer)
  /** 입력 없음 안내는 아직 고르지 않았을 때만 보인다. 고르고 나면 필요 없으므로 사라진다. */
  const showIdle = idle && answer === undefined
  /** 틀리게 제출한 뒤에는 고른 것을 바꾸기 전까지 다음(확인)을 막는다. 같은 답을 또 내서 오류가 쌓이지 않게. */
  const wrong = wrongStep === step.id

  const go = (index: number, editing = false) => {
    setWrongStep(null)
    setReplayId(null)
    setHintId(null)
    store().goTo(key, index, step.id, editing)
  }
  const setAnswer = (value: string | number) => {
    setWrongStep(null)
    store().setAnswer(key, step.id, value)
  }
  const closeGuide = () => {
    setReplayId(null)
    setHintId(null)
    store().closeGuide(key, guideId)
  }
  /** 확인 목록의 줄 이름 (예: 온도) */
  const rowLabel = (stepId: string) => {
    const target = steps.find((st) => st.id === stepId)
    return target && target.kind !== 'confirm' ? target.summaryLabel : ''
  }
  /** 확인 화면 "바꾸기" → 수정 화면 */
  const startEdit = (index: number) => {
    if (guide) closeGuide()
    setWrongStep(null)
    setReplayId(null)
    setHintId(null)
    store().startEdit(key, index, step.id, steps[index].id)
  }
  /** 그대로 두기 / 돌아가기: 원래 값으로 되돌리고 확인 화면으로 */
  const keepOriginal = () => {
    if (run.editFrom !== undefined) store().setAnswer(key, step.id, run.editFrom)
    go(confirmIndex)
  }
  const skipGuide = () => {
    setReplayId(null)
    store().turnGuideOff(key)
  }
  const replay = () => {
    store().replay(key, step.id)
    setReplayId(step.id)
  }
  /** 말풍선 버튼: 따라 하기는 건너뛰기/다음, 혼자 하기의 힌트는 닫기만 */
  const coachActions = solo ? { onNext: closeGuide, nextLabel: '알겠어요' } : { onSkip: skipGuide, onNext: closeGuide }
  const showHint = () => {
    store().addHint(key, step.id)
    setReplayId(null)
    setHintId(step.id)
  }

  /** 다음: 제출해서 과제 목표와 비교한다 (BR-01). 확인 화면에서 바꾸러 온 경우는 제출로 보지 않는다 (BR-02). */
  const onNext = () => {
    if (answer === undefined || wrong) return
    if (run.editing) {
      go(confirmIndex)
      return
    }
    store().submit(key, step.id, answer, isCorrect)
    if (!isCorrect) {
      setWrongStep(step.id)
      return
    }
    if (nextIndex === undefined) {
      // 부분 복습이 확인 단계 없이 끝나는 경우
      finish()
      return
    }
    go(nextIndex)
  }

  const finish = () => {
    store().complete(key, step.id)
    navigate(resultPath)
  }

  /** 확인: 바꾼 내용까지 포함해 최종 내용을 과제 목표와 비교한다 (UC-08 ⑥) */
  const onConfirm = () => {
    if (wrong) return
    const earlier = steps.slice(0, confirmIndex)
    // 수정 목표가 있으면 바뀐 값으로 판정한다 (FR-EDT-07)
    const matches = earlier.every((s) => s.kind === 'confirm' || run.answers[s.id] === expectedAnswer(s, goal))
    if (!matches) {
      const summary = earlier.flatMap((s) =>
        s.kind === 'confirm' ? [] : [answerSummary(s, run.answers[s.id])],
      )
      store().submit(key, step.id, summary.join(' · '), false)
      setWrongStep(step.id)
      return
    }
    finish()
  }

  const quit = () => {
    store().abort(key, step.id)
    navigate('/home')
  }

  return (
    <div className={styles.page}>
      <div inert={guide}>
        {editMode ? (
          // Figma SC-04: 돌아가기 · 카페 주문(내용 바꾸기) · 그만하기
          <TopBar
            title={scenario.name}
            subtitle="내용 바꾸기"
            backLabel="돌아가기"
            onBack={keepOriginal}
            onQuit={() => setAsk('quit')}
          />
        ) : (
          <TopBar
            title={scenario.name}
            subtitle={isReview ? '다시 연습' : solo ? '혼자 하기' : '따라 하기'}
            onBack={prevIndex !== undefined ? () => go(prevIndex) : undefined}
            onQuit={() => setAsk('quit')}
          />
        )}
      </div>

      <main className={`${styles.content} ${editMode ? styles.editContent : ''}`}>
        {editMode ? (
          <>
            {/* Figma SC-04: 지금 고른 것 */}
            <div className={styles.currentBox}>
              <span className={styles.currentLabel}>지금 고른 것</span>
              <span className={styles.currentValue}>
                {/* editMode 안에서는 확인 단계가 아니다 */}
                {`${step.summaryLabel} · ${answerSummary(step, run.editFrom)}`}
              </span>
            </div>
            {goal?.stepId === step.id && <TaskBanner task={goal.instruction} />}
          </>
        ) : isReview ? (
          <>
            {/* Figma: SC-06 부분 복습 — 진행 줄과 복습 안내 */}
            <p className={styles.reviewProgress}>
              {pos >= 0 ? `다시 연습 ${pos + 1} / ${order.length} · ${step.label}` : `다시 연습 · ${step.label}`}
            </p>
            {pos >= 0 && (
              <div className={styles.reviewBox}>
                <p className={styles.reviewTitle}>{step.label}만 다시 연습해요</p>
                <p className={styles.reviewText}>
                  {[prefillSentence(scenario, run, run.index), '2번 연속 잘하면 다시 연습할 단계에서 빠져요.']
                    .filter(Boolean)
                    .join(' ')}
                </p>
              </div>
            )}
          </>
        ) : (
          <StepProgress current={run.index} total={steps.length} label={step.label} />
        )}
        {!editMode && <TaskBanner task={scenario.task} />}
        <h2 className={styles.question}>{editMode ? editQuestion(step.question) : step.question}</h2>

        {step.kind === 'choice' && (
          <>
            <div className={`${styles.choices} ${styles[step.layout]}`}>
              {step.options.map((option) => {
                const isTarget = option.id === (editTargetId ?? step.correctId)
                return (
                  <Spotlight key={option.id} active={guide && isTarget} locked={guide && !isTarget}>
                    <ChoiceTile
                      title={option.title}
                      sub={option.sub}
                      compact={step.layout === 'grid2'}
                      selected={answer === option.id}
                      highlighted={guide && isTarget}
                      onClick={() => {
                        setAnswer(option.id)
                        closeGuide()
                      }}
                    />
                  </Spotlight>
                )
              })}
            </div>
            {guide && (
              <Coachmark
                title={editTargetId ? '할 일대로 바꾸기' : step.coach.title}
                body={editTargetId && goal ? `${goal.instruction} 밝게 보이는 칸을 눌러 주세요.` : step.coach.body}
                side="below"
                align={coachAlign(
                  step.options.findIndex((o) => o.id === (editTargetId ?? step.correctId)),
                  step.layout === 'row3' ? 3 : 2,
                )}
                {...coachActions}
              />
            )}
          </>
        )}

        {step.kind === 'count' && (
          <>
            <Stepper
              value={typeof answer === 'number' ? answer : step.start}
              unit={step.unit}
              min={step.min}
              max={step.max}
              guide={guide}
              onChange={(value) => {
                setAnswer(value)
                closeGuide()
              }}
            />
            {guide && (
              <Coachmark
                title={step.coach.title}
                body={step.coach.body}
                side="below"
                align="end"
                arrowInset={60}
                {...coachActions}
              />
            )}
          </>
        )}

        {step.kind === 'confirm' && goal && (
          // 과제의 수정 목표 (FR-EDT-07)
          <div className={styles.reviewBox}>
            <p className={styles.reviewTitle}>할 일이 하나 더 있어요</p>
            <p className={styles.reviewText}>
              {goalPending
                ? `${goal.instruction} 그 줄의 ‘바꾸기’를 눌러 바꿔 주세요.`
                : `✓ 바꿨어요. 이제 ‘${step.confirmLabel}’를 눌러 주세요.`}
            </p>
          </div>
        )}

        {step.kind === 'confirm' && (
          <div inert={guide && !goalPending}>
            <ConfirmList
              rows={steps.slice(0, confirmIndex).flatMap((s, i) =>
                s.kind === 'confirm'
                  ? []
                  : [{ key: String(i), label: s.summaryLabel, value: answerSummary(s, run.answers[s.id]) }],
              )}
              guideKey={guide && goalPending && goal ? String(steps.findIndex((s) => s.id === goal.stepId)) : undefined}
              onChange={(rowKey) => startEdit(Number(rowKey))}
            />
          </div>
        )}
        {step.kind === 'confirm' && guide && goalPending && goal && (
          <Coachmark
            title="할 일 바꾸기"
            body={`${goal.instruction} ‘${rowLabel(goal.stepId)}’ 줄의 ‘바꾸기’를 눌러 주세요.`}
            side="below"
            align="end"
            // "바꾸기" 버튼 가운데: 줄 오른쪽 여백 16 + 버튼 폭 120의 절반
            arrowInset={76}
            {...coachActions}
          />
        )}

        {editMode && (
          <p className={styles.reviewText}>
            여기서 바꾸는 것은 틀린 것으로 세지 않아요. {steps[confirmIndex].label} 화면에서 &ldquo;
            {steps[confirmIndex].kind === 'confirm' ? steps[confirmIndex].confirmLabel : ''}&rdquo;를 누를 때 맞는지 봐요.
          </p>
        )}

        {/* 틀렸을 때: 탓하지 않고 다음에 할 일을 알려 준다 (FR-GUD-06). Figma: 혼자 하기 3-5 다시 고르기 */}
        {wrong && (
          <Reveal>
            <div className={styles.wrongBox} role="alert">
              <p className={styles.wrongText}>
                {step.kind === 'confirm'
                  ? '할 일과 다른 줄이 있어요. 그 줄의 ‘바꾸기’를 눌러 고친 뒤 다시 확인해 주세요.'
                  : '할 일과 달라요. 위의 할 일을 확인하고 다시 골라 보세요.'}
              </p>
              {solo && (
                <Button variant="inverse" onClick={showHint}>
                  힌트 보기
                </Button>
              )}
            </div>
          </Reveal>
        )}

        {/* 혼자 하기의 설명 다시 보기: 무엇을 하는 단계인지만 알려 준다. 눌러야 할 곳은 힌트로만 알려 준다 */}
        {explaining && (
          <Reveal>
            <Notice role="status" title="이 단계 설명">
              {step.explain}
            </Notice>
          </Reveal>
        )}

        {/* 한동안 입력이 없을 때: 오답으로 세지 않고 설명 다시 보기만 제안한다 (BR-07) */}
        {showIdle && (
          <Notice role="status" title="천천히 하셔도 괜찮아요">
            <p>어떤 걸 눌러야 할지 모르겠다면 설명을 다시 볼 수 있어요.</p>
            <div className={styles.idleAction}>
              <Button fullWidth onClick={replay}>
                설명 다시 보기
              </Button>
            </div>
          </Notice>
        )}
      </main>

      {editMode ? (
        // Figma SC-04 아래 줄: 그대로 두기 | 수정 완료. 여기서 바꾸는 것은 제출이 아니다 (BR-02)
        <footer className={styles.footer} inert={guide}>
          <div className={styles.footerRow}>
            <Button variant="secondary" onClick={keepOriginal}>
              그대로 두기
            </Button>
            <Button onClick={() => go(confirmIndex)}>수정 완료</Button>
          </div>
        </footer>
      ) : step.kind === 'confirm' ? (
        <footer className={`${styles.footer} ${styles.footerCenter}`} inert={guide && goalPending}>
          {guide && !goalPending && (
            <Coachmark
              title={step.coach.title}
              body={step.coach.body}
              side="above"
              align="center"
              {...coachActions}
            />
          )}
          <Spotlight active={guide && !goalPending} locked={false} className={styles.fullRow}>
            <Button
              fullWidth
              disabled={wrong}
              className={guide && !goalPending ? styles.highlight : undefined}
              onClick={onConfirm}
            >
              {step.confirmLabel}
            </Button>
          </Spotlight>
          <div inert={guide} className={styles.footerActions}>
            {solo && !wrong && (
              <Button fullWidth variant="secondary" onClick={showHint}>
                힌트 보기
              </Button>
            )}
            {!showIdle && (
              <Button fullWidth variant="secondary" onClick={replay}>
                설명 다시 보기
              </Button>
            )}
            <Button fullWidth variant="text" onClick={() => setAsk('cancel')}>
              {step.cancelLabel}
            </Button>
          </div>
        </footer>
      ) : (
        <footer className={styles.footer}>
          <div inert={guide} className={styles.footerInner}>
            {/* 아래 안내 문구는 정답을 알려 주므로 따라 하기에서만 보인다 */}
            {!solo && <p className={styles.hint}>{step.hint}</p>}
            {solo ? (
              <div className={styles.footerRow}>
                {/* 틀렸을 때는 안내 상자 안에 같은 버튼이 있으므로 숨긴다 */}
                {!wrong && (
                  <Button variant="secondary" onClick={showHint}>
                    힌트 보기
                  </Button>
                )}
                <Button disabled={answer === undefined || wrong} onClick={onNext}>
                  다음
                </Button>
              </div>
            ) : (
              <Button fullWidth disabled={answer === undefined || wrong} onClick={onNext}>
                다음
              </Button>
            )}
            {/* 입력 없음 안내가 떠 있으면 같은 버튼이 안내 상자에 있으므로 숨긴다 */}
            {!showIdle && (
              <Button fullWidth variant="secondary" onClick={replay}>
                설명 다시 보기
              </Button>
            )}
          </div>
        </footer>
      )}

      {/* 눌러야 할 곳만 남기고 화면을 어둡게 한다 */}
      {guide && <div className={styles.dim} aria-hidden="true" />}

      {ask === 'resume' && (
        <ConfirmDialog
          title="하던 연습이 있어요"
          primary={{
            label: '이어서 하기',
            onClick: () => {
              store().resume(key)
              setAsk(null)
            },
          }}
          secondary={{
            label: '처음부터 하기',
            onClick: () => {
              // 부분 복습이면 같은 단계로 처음부터
              store().start(
                key,
                scenario.id,
                mode,
                run.reviewStepIds
                  ? { reviewStepIds: run.reviewStepIds, prefill: run.prefill ?? {}, startIndex: run.startIndex ?? 0 }
                  : undefined,
                // 과제로 하던 연습이면 처음부터 할 때도 같은 과제(수정 목표)로
                run.editGoal,
                run.assignmentId,
              )
              setAsk(null)
            },
          }}
        >
          <p>
            {isReview ? '' : `${run.index + 1}단계 `}&lsquo;{step.label}&rsquo;부터 이어서 할 수 있어요.
          </p>
        </ConfirmDialog>
      )}
      {ask === 'quit' && (
        <ConfirmDialog
          title="연습을 그만할까요?"
          primary={{ label: '계속하기', onClick: () => setAsk(null) }}
          secondary={{ label: '그만하기', onClick: quit }}
        >
          <p>지금까지 한 내용은 저장돼요. 나중에 이어서 할 수 있어요.</p>
        </ConfirmDialog>
      )}
      {ask === 'cancel' && (
        <ConfirmDialog
          title="처음부터 다시 할까요?"
          primary={{ label: '계속하기', onClick: () => setAsk(null) }}
          secondary={{
            label: '처음부터 다시',
            onClick: () => {
              setAsk(null)
              setWrongStep(null)
              setReplayId(null)
              store().restart(key, step.id)
            },
          }}
        >
          <p>지금까지 고른 내용이 지워지고 첫 단계로 돌아가요.</p>
        </ConfirmDialog>
      )}
    </div>
  )
}
