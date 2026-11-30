import { create } from 'zustand'
import { createJSONStorage, persist } from 'zustand/middleware'
import type { Answer } from './practice'

/** 한 단계에 대한 수행 기록 한 건 (SRS BR-08). 제출 이력, 오류, 힌트, 설명 다시 보기, 시간을 따로 센다. */
export type StepAttempt = {
  submissions: { value: Answer; correct: boolean }[]
  /** 다음/확인을 눌렀을 때 목표와 달랐던 횟수 (BR-01) */
  errors: number
  /** 힌트 사용 횟수. 힌트는 혼자 하기에만 있다 (FR-GUD-03) */
  hints: number
  /** 설명 다시 보기 횟수. 힌트와 합치지 않는다 (BR-04) */
  replays: number
  /** 이 단계에 머문 시간(ms) */
  elapsedMs: number
}

export type RunStatus = 'in_progress' | 'aborted' | 'completed'

/** 연습 한 번(세션). 새로고침과 이어 하기를 위해 브라우저에 저장한다 (NFR-13, FR-PRC-07). */
export type Run = {
  scenarioId: string
  /** 따라 하기 결과는 복습 대상 판정에 쓰지 않는다 (BR-06) */
  mode: 'follow'
  status: RunStatus
  index: number
  answers: Record<string, Answer>
  /** 확인 화면에서 "바꾸기"로 돌아온 상태 (BR-02) */
  editing: boolean
  guideClosed: string[]
  guideOff: boolean
  attempts: Record<string, StepAttempt>
  stepEnteredAt: number
  startedAt: number
  updatedAt: number
}

const blankAttempt = (): StepAttempt => ({ submissions: [], errors: 0, hints: 0, replays: 0, elapsedMs: 0 })

export function blankRun(scenarioId: string, now = Date.now()): Run {
  return {
    scenarioId,
    mode: 'follow',
    status: 'in_progress',
    index: 0,
    answers: {},
    editing: false,
    guideClosed: [],
    guideOff: false,
    attempts: {},
    stepEnteredAt: now,
    startedAt: now,
    updatedAt: now,
  }
}

type RunsState = {
  runs: Record<string, Run>
  /** 새 연습을 시작한다 */
  start: (key: string, scenarioId: string) => void
  /** 새로고침 뒤 다시 들어왔을 때: 단계에 머문 시간을 지금부터 다시 센다 */
  touch: (key: string) => void
  /** 중단했던 연습을 이어 한다 */
  resume: (key: string) => void
  setAnswer: (key: string, stepId: string, value: Answer) => void
  /** 다음/확인을 눌러 제출한다. 목표와 다르면 오류 1회 (BR-01) */
  submit: (key: string, stepId: string, value: Answer, correct: boolean) => void
  /** 단계 이동. editing은 확인 화면에서 바꾸러 온 경우 */
  goTo: (key: string, index: number, stepId: string, editing: boolean) => void
  closeGuide: (key: string, stepId: string) => void
  turnGuideOff: (key: string) => void
  /** 설명 다시 보기 (BR-04: 힌트와 따로 센다) */
  replay: (key: string, stepId: string) => void
  /** 확인 단계에서 취소하고 첫 단계부터 다시. 이미 쌓인 기록은 같은 세션이라 그대로 둔다 */
  restart: (key: string, stepId: string) => void
  abort: (key: string, stepId: string) => void
  complete: (key: string, stepId: string) => void
}

/** 지금 단계에 머문 시간을 기록에 더한다 */
function settle(run: Run, stepId: string, now: number): Run {
  const attempt = run.attempts[stepId] ?? blankAttempt()
  return {
    ...run,
    attempts: { ...run.attempts, [stepId]: { ...attempt, elapsedMs: attempt.elapsedMs + (now - run.stepEnteredAt) } },
    stepEnteredAt: now,
    updatedAt: now,
  }
}

function withAttempt(run: Run, stepId: string, change: (a: StepAttempt) => StepAttempt, now: number): Run {
  return {
    ...run,
    attempts: { ...run.attempts, [stepId]: change(run.attempts[stepId] ?? blankAttempt()) },
    updatedAt: now,
  }
}

export const useRuns = create<RunsState>()(
  persist(
    (set) => {
      const patch = (key: string, change: (run: Run, now: number) => Run) =>
        set((state) => {
          const run = state.runs[key]
          return run ? { runs: { ...state.runs, [key]: change(run, Date.now()) } } : state
        })

      return {
        runs: {},
        start: (key, scenarioId) => set((s) => ({ runs: { ...s.runs, [key]: blankRun(scenarioId) } })),
        touch: (key) => patch(key, (run, now) => ({ ...run, stepEnteredAt: now })),
        resume: (key) => patch(key, (run, now) => ({ ...run, status: 'in_progress', stepEnteredAt: now, updatedAt: now })),
        setAnswer: (key, stepId, value) =>
          patch(key, (run, now) => ({ ...run, answers: { ...run.answers, [stepId]: value }, updatedAt: now })),
        submit: (key, stepId, value, correct) =>
          patch(key, (run, now) =>
            withAttempt(
              run,
              stepId,
              (a) => ({
                ...a,
                submissions: [...a.submissions, { value, correct }],
                errors: a.errors + (correct ? 0 : 1),
              }),
              now,
            ),
          ),
        goTo: (key, index, stepId, editing) =>
          patch(key, (run, now) => ({ ...settle(run, stepId, now), index, editing })),
        closeGuide: (key, stepId) =>
          patch(key, (run) =>
            run.guideClosed.includes(stepId) ? run : { ...run, guideClosed: [...run.guideClosed, stepId] },
          ),
        turnGuideOff: (key) => patch(key, (run) => ({ ...run, guideOff: true })),
        replay: (key, stepId) =>
          patch(key, (run, now) =>
            withAttempt(run, stepId, (a) => ({ ...a, replays: a.replays + 1 }), now),
          ),
        restart: (key, stepId) =>
          patch(key, (run, now) => ({
            ...settle(run, stepId, now),
            index: 0,
            answers: {},
            editing: false,
            guideClosed: [],
          })),
        abort: (key, stepId) => patch(key, (run, now) => ({ ...settle(run, stepId, now), status: 'aborted' })),
        complete: (key, stepId) => patch(key, (run, now) => ({ ...settle(run, stepId, now), status: 'completed' })),
      }
    },
    { name: 'silver-practice-runs', storage: createJSONStorage(() => localStorage) },
  ),
)

/** 로그인한 학습자와 시나리오로 정하는 저장 키 */
export const runKey = (learnerId: string, scenarioId: string) => `${learnerId}:${scenarioId}`
