// SC-03 연습(따라 하기). Figma: 02 학습자 화면 > SC-03 연습(따라 하기) 1-5 ~ 5-5, 예약 따라 하기 1-4 ~ 4-4
import { useEffect, useState } from 'react'
import { Navigate, useNavigate, useParams } from 'react-router-dom'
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
import { answerSummary, getPracticeScenario, isAnswerCorrect, type PracticeScenario } from '../../lib/practice'
import { runKey, useRuns } from '../../lib/practiceRun'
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

export default function PracticePage() {
  const { scenarioId = '' } = useParams()
  const learnerId = useSession((s) => s.learnerId)

  // undefined: 불러오는 중, null: 없는 시나리오
  const [scenario, setScenario] = useState<PracticeScenario | null | undefined>(undefined)

  useEffect(() => {
    let cancelled = false
    getPracticeScenario(scenarioId).then((data) => {
      if (!cancelled) setScenario(data)
    })
    return () => {
      cancelled = true
    }
  }, [scenarioId])

  if (!learnerId) return <Navigate to="/" replace />
  if (scenario === null) return <Navigate to="/home" replace />
  if (!scenario) return null
  return <PracticeRun key={scenario.id} scenario={scenario} learnerId={learnerId} />
}

type Ask = 'resume' | 'quit' | 'cancel' | null

function PracticeRun({ scenario, learnerId }: { scenario: PracticeScenario; learnerId: string }) {
  const navigate = useNavigate()
  const key = runKey(learnerId, scenario.id)
  const run = useRuns((s) => s.runs[key])
  const store = useRuns.getState
  const idleSeconds = useSettings((s) => s.idleSeconds)

  /** 중단했던 연습이 있으면 처음에 이어 할지 묻는다 (FR-PRC-07). 새로고침은 묻지 않고 그대로 복원한다 (NFR-13). */
  const [ask, setAsk] = useState<Ask>(() => (useRuns.getState().runs[key]?.status === 'aborted' ? 'resume' : null))
  /** 틀리게 제출한 단계 (안내 문구를 보여 준다) */
  const [wrongStep, setWrongStep] = useState<string | null>(null)
  /** "설명 다시 보기"로 안내를 다시 띄운 단계 */
  const [replayId, setReplayId] = useState<string | null>(null)

  useEffect(() => {
    const state = useRuns.getState()
    const existing = state.runs[key]
    if (!existing || existing.status === 'completed') state.start(key, scenario.id)
    else if (existing.status === 'in_progress') state.touch(key)
  }, [key, scenario.id])

  const { steps } = scenario
  const step = run ? steps[run.index] : undefined
  const guide = Boolean(
    run && step && ((!run.guideOff && !run.guideClosed.includes(step.id)) || replayId === step.id),
  )
  const idle = useIdle(idleSeconds, Boolean(run) && run?.status === 'in_progress' && !guide && ask === null, step?.id ?? '')

  if (!run || !step) return null

  const confirmIndex = steps.length - 1
  const answer = run.answers[step.id]
  const isCorrect = isAnswerCorrect(step, answer)
  /** 입력 없음 안내는 아직 고르지 않았을 때만 보인다. 고르고 나면 필요 없으므로 사라진다. */
  const showIdle = idle && answer === undefined

  const go = (index: number, editing = false) => {
    setWrongStep(null)
    setReplayId(null)
    store().goTo(key, index, step.id, editing)
  }
  const setAnswer = (value: string | number) => {
    setWrongStep(null)
    store().setAnswer(key, step.id, value)
  }
  const closeGuide = () => {
    setReplayId(null)
    store().closeGuide(key, step.id)
  }
  const skipGuide = () => {
    setReplayId(null)
    store().turnGuideOff(key)
  }
  const replay = () => {
    store().replay(key, step.id)
    setReplayId(step.id)
  }

  /** 다음: 제출해서 과제 목표와 비교한다 (BR-01). 확인 화면에서 바꾸러 온 경우는 제출로 보지 않는다 (BR-02). */
  const onNext = () => {
    if (answer === undefined) return
    if (run.editing) {
      go(confirmIndex)
      return
    }
    store().submit(key, step.id, answer, isCorrect)
    if (!isCorrect) {
      setWrongStep(step.id)
      return
    }
    go(run.index + 1)
  }

  /** 확인: 바꾼 내용까지 포함해 최종 내용을 과제 목표와 비교한다 (UC-08 ⑥) */
  const onConfirm = () => {
    const earlier = steps.slice(0, confirmIndex)
    const matches = earlier.every((s) => isAnswerCorrect(s, run.answers[s.id]))
    if (!matches) {
      const summary = earlier.flatMap((s) =>
        s.kind === 'confirm' ? [] : [answerSummary(s, run.answers[s.id])],
      )
      store().submit(key, step.id, summary.join(' · '), false)
      setWrongStep(step.id)
      return
    }
    store().complete(key, step.id)
    navigate(`/practice/${scenario.id}/result`)
  }

  const quit = () => {
    store().abort(key, step.id)
    navigate('/home')
  }

  return (
    <div className={styles.page}>
      <div inert={guide}>
        <TopBar
          title={`${scenario.name} · 따라 하기`}
          onBack={run.index > 0 ? () => go(run.index - 1) : undefined}
          onQuit={() => setAsk('quit')}
        />
      </div>

      <main className={styles.content}>
        <StepProgress current={run.index} total={steps.length} label={step.label} />
        <TaskBanner task={scenario.task} />
        <h2 className={styles.question}>{step.question}</h2>

        {step.kind === 'choice' && (
          <>
            <div className={`${styles.choices} ${styles[step.layout]}`}>
              {step.options.map((option) => {
                const isTarget = option.id === step.correctId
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
                title={step.coach.title}
                body={step.coach.body}
                side="below"
                align={coachAlign(
                  step.options.findIndex((o) => o.id === step.correctId),
                  step.layout === 'row3' ? 3 : 2,
                )}
                onSkip={skipGuide}
                onNext={closeGuide}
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
                onSkip={skipGuide}
                onNext={closeGuide}
              />
            )}
          </>
        )}

        {step.kind === 'confirm' && (
          <div inert={guide}>
            <ConfirmList
              rows={steps.slice(0, confirmIndex).flatMap((s, i) =>
                s.kind === 'confirm'
                  ? []
                  : [{ key: String(i), label: s.summaryLabel, value: answerSummary(s, run.answers[s.id]) }],
              )}
              onChange={(rowKey) => go(Number(rowKey), true)}
            />
          </div>
        )}

        {/* 틀렸을 때: 탓하지 않고 다음에 할 일을 알려 준다 (FR-GUD-06) */}
        {wrongStep === step.id && step.kind !== 'confirm' && (
          <Notice title="한 번 더 확인해 볼까요?">위의 할 일을 다시 읽고, 맞는 것을 골라 주세요.</Notice>
        )}
        {wrongStep === step.id && step.kind === 'confirm' && (
          <Notice title="고른 내용을 확인해 주세요">
            위의 할 일과 다른 항목이 있어요. 그 줄의 &lsquo;바꾸기&rsquo;를 눌러 고친 뒤 다시 확인해 주세요.
          </Notice>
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

      {step.kind === 'confirm' ? (
        <footer className={`${styles.footer} ${styles.footerCenter}`}>
          {guide && (
            <Coachmark
              title={step.coach.title}
              body={step.coach.body}
              side="above"
              align="center"
              onSkip={skipGuide}
              onNext={closeGuide}
            />
          )}
          <Spotlight active={guide} locked={false} className={styles.fullRow}>
            <Button fullWidth className={guide ? styles.highlight : undefined} onClick={onConfirm}>
              {step.confirmLabel}
            </Button>
          </Spotlight>
          <div inert={guide} className={styles.footerActions}>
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
            <p className={styles.hint}>{step.hint}</p>
            <Button fullWidth disabled={answer === undefined} onClick={onNext}>
              다음
            </Button>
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
              store().start(key, scenario.id)
              setAsk(null)
            },
          }}
        >
          <p>
            {run.index + 1}단계 &lsquo;{step.label}&rsquo;부터 이어서 할 수 있어요.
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
