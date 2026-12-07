import { create } from 'zustand'
import { createJSONStorage, persist } from 'zustand/middleware'
import type { Answer, EditGoal } from './practice'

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

/** 따라 하기(안내를 먼저 보여 줌) / 혼자 하기(요청할 때만 힌트) */
export type RunMode = 'follow' | 'solo'

/** 연습 한 번(세션). 새로고침과 이어 하기를 위해 브라우저에 저장한다 (NFR-13, FR-PRC-07). */
export type Run = {
  /** 서버 연습 세션 id. 서버 모드에서 연습을 시작하면 채워진다 (lib/practiceServer.ts) */
  serverId?: string
  /** 선생님이 내 준 과제로 시작했으면 그 과제 id (서버) */
  assignmentId?: string
  scenarioId: string
  /** 따라 하기 결과는 복습 대상 판정에 쓰지 않는다 (BR-06) */
  mode: RunMode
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
  /** 부분 복습이면 다시 연습할 단계 id들(시나리오 순서). 없으면 전체 연습 (FR-REV-03, FR-REV-05) */
  reviewStepIds?: string[]
  /** 부분 복습에서 미리 채운 값(과제 목표값). 처음부터 다시 할 때도 이 값으로 되돌린다 */
  prefill?: Record<string, Answer>
  /** 부분 복습의 첫 단계 위치 */
  startIndex?: number
  /** 수정 화면(SC-04)에 들어오기 전 값. "그대로 두기"를 누르면 이 값으로 되돌린다 */
  editFrom?: Answer
  /** 과제의 수정 목표. 선생님이 내 준 과제로 시작했을 때만 있다 (FR-EDT-07) */
  editGoal?: EditGoal
}

/** 부분 복습 설정: 고른 단계, 미리 채울 값, 첫 단계 위치 */
export type ReviewSetup = { reviewStepIds: string[]; prefill: Record<string, Answer>; startIndex: number }

const blankAttempt = (): StepAttempt => ({ submissions: [], errors: 0, hints: 0, replays: 0, elapsedMs: 0 })

export function blankRun(
  scenarioId: string,
  mode: RunMode,
  review?: ReviewSetup,
  editGoal?: EditGoal,
  assignmentId?: string,
  now = Date.now(),
): Run {
  return {
    scenarioId,
    mode,
    status: 'in_progress',
    index: review?.startIndex ?? 0,
    answers: { ...review?.prefill },
    ...review,
    ...(editGoal ? { editGoal } : {}),
    ...(assignmentId ? { assignmentId } : {}),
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
  /** 지금 하고 있거나 마지막으로 한 연습 */
  runs: Record<string, Run>
  /** 지난 연습들. 처음부터 새로 시작하면 이전 연습이 여기로 옮겨진다 (NFR-16, FR-RES-02) */
  history: Record<string, Run[]>
  /** 새 연습을 시작한다. 이전 연습은 지우지 않고 보관한다: 완료한 연습은 그대로, 끝내지 못한 연습은 중단 상태로 */
  start: (key: string, scenarioId: string, mode: RunMode, review?: ReviewSetup, editGoal?: EditGoal, assignmentId?: string) => void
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
  /** 확인 화면에서 "바꾸기": 그 단계의 수정 화면으로. 원래 값을 기억해 둔다 (SC-04) */
  startEdit: (key: string, index: number, fromStepId: string, targetStepId: string) => void
  turnGuideOff: (key: string) => void
  /** 설명 다시 보기 (BR-04: 힌트와 따로 센다) */
  replay: (key: string, stepId: string) => void
  /** 힌트 보기. 혼자 하기에서 학습자가 요청할 때만 (FR-GUD-03) */
  addHint: (key: string, stepId: string) => void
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
        history: {},
        start: (key, scenarioId, mode, review, editGoal, assignmentId) =>
          set((s) => {
            const prev = s.runs[key]
            const kept = prev ? [...(s.history[key] ?? []), prev.status === 'completed' ? prev : { ...prev, status: 'aborted' as const }] : (s.history[key] ?? [])
            return { runs: { ...s.runs, [key]: blankRun(scenarioId, mode, review, editGoal, assignmentId) }, history: { ...s.history, [key]: kept } }
          }),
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
        startEdit: (key, index, fromStepId, targetStepId) =>
          patch(key, (run, now) => ({
            ...settle(run, fromStepId, now),
            index,
            editing: true,
            editFrom: run.answers[targetStepId],
          })),
        closeGuide: (key, stepId) =>
          patch(key, (run) =>
            run.guideClosed.includes(stepId) ? run : { ...run, guideClosed: [...run.guideClosed, stepId] },
          ),
        turnGuideOff: (key) => patch(key, (run) => ({ ...run, guideOff: true })),
        replay: (key, stepId) =>
          patch(key, (run, now) =>
            withAttempt(run, stepId, (a) => ({ ...a, replays: a.replays + 1 }), now),
          ),
        addHint: (key, stepId) =>
          patch(key, (run, now) => withAttempt(run, stepId, (a) => ({ ...a, hints: a.hints + 1 }), now)),
        restart: (key, stepId) =>
          patch(key, (run, now) => ({
            ...settle(run, stepId, now),
            index: run.startIndex ?? 0,
            answers: { ...run.prefill },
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

/** 부분 복습은 원래 연습과 따로 저장한다 (FR-REV-05) */
export const reviewKey = (learnerId: string, scenarioId: string) => `${learnerId}:${scenarioId}:review`
