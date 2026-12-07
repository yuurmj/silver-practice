import { stepOrderOf } from './practice'
import { useRuns, type Run } from './practiceRun'
import { ServerError, serverRequest, usesServer } from './server'
import { useSession } from './session'
import { useSettings, type IdleSeconds, type TextSize } from './settings'

/**
 * 학습자 연습을 서버(/api/v1/learner)에 기록한다. 서버 모드에서만 켠다 (main.tsx).
 *
 * 화면은 지금처럼 브라우저 저장소(useRuns)를 보고 바로 반응하고(누를 때마다 서버를 기다리지 않음),
 * 같은 동작을 서버 세션에도 순서대로 보낸다. 서버도 같은 규칙(BR-01~10)으로 판정·기록하므로
 * 강사 화면의 결과·복습 대상이 학습자가 한 연습과 같아진다.
 *
 * | 화면에서 한 일 (useRuns) | 서버에 보내는 것 |
 * | --- | --- |
 * | 새 연습 시작 (start) | POST /learner/sessions (부분 복습이면 POST /learner/sessions/{원래}/reviews) |
 * | 고르기 (setAnswer) | action=select (수정 화면에서 고른 건 보내지 않음) |
 * | 다음·확인 (submit) | action=submit |
 * | 이전 단계 (goTo 뒤로) | action=back |
 * | 수정 화면에서 돌아옴 (goTo, editing 끝) | action=edit (바꾼 값) |
 * | 힌트 / 설명 다시 보기 | action=hint / explain |
 * | 취소하고 처음부터 (restart) | action=restart |
 * | 그만하기 / 이어 하기 | action=abort / resume |
 * | 끝냄 (complete) | (아직 확인 단계면 submit) + PUT /completion |
 *
 * 서버 기록이 기준이다.
 * - 연결이 잠깐 끊기거나 서버 오류(5xx)면 몇 번 다시 보낸다.
 * - 서버가 요청을 거절하면(409·400: 단계가 어긋남 등) 서버 세션을 다시 읽어 화면(브라우저 저장소)을 서버 상태로 맞춘다.
 * - 부분 복습의 단계 목록과 원래 연습은 서버가 알려 준 것(GET /learner/review-plan)을 쓴다.
 */

type RunStatusName = Run['status']
type SessionView = {
  id: string
  status: string
  stepIds: string[]
  currentStepId: string | null
  answers: Record<string, string | number>
  prefilled?: Record<string, string | number> | null
}
type ActionResult = { session: SessionView }

/** 부분 복습 준비 정보 (서버 기록 기준) */
export type ReviewPlan = {
  assignmentId: string | null
  originalSessionId: string | null
  reviewSteps: { stepId: string; label: string; reasons: { kind: 'errors' | 'hints'; count: number }[]; consecutiveCleanCount: number }[]
}

/** 이 시나리오(과제가 있으면 그 과제)의 지금 다시 연습할 단계와, 복습을 시작할 원래 연습 */
export function getReviewPlan(scenarioId: string, assignmentId?: string): Promise<ReviewPlan> {
  const query = new URLSearchParams({ scenarioId, ...(assignmentId ? { assignmentId } : {}) })
  return send(() => serverRequest<ReviewPlan>(`/learner/review-plan?${query}`))
}

const RETRY_DELAYS_MS = [300, 1000, 2000]
const sleep = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms))

/** 연결 실패·서버 오류(5xx)면 잠깐 쉬었다가 다시 보낸다. 서버가 거절한 요청(4xx)은 다시 보내지 않는다 */
async function send<T>(request: () => Promise<T>): Promise<T> {
  for (let attempt = 0; ; attempt++) {
    try {
      return await request()
    } catch (e) {
      const retryable = !(e instanceof ServerError) || e.status >= 500
      if (!retryable || attempt >= RETRY_DELAYS_MS.length) throw e
      await sleep(RETRY_DELAYS_MS[attempt])
    }
  }
}

const isRejected = (e: unknown) => e instanceof ServerError && (e.status === 409 || e.status === 400)

/** 저장 키마다 요청을 순서대로 보낸다 */
const queues = new Map<string, Promise<void>>()
/** 저장 키마다 서버가 마지막으로 알려 준 세션 상태 */
const lastView = new Map<string, SessionView>()

function enqueue(key: string, task: () => Promise<void>) {
  const prev = queues.get(key) ?? Promise.resolve()
  const next = prev.then(task).catch((e) => {
    console.warn('[practiceServer] 서버에 기록하지 못했어요', e instanceof ServerError ? `${e.status} ${e.code}` : e)
  })
  queues.set(key, next)
}

/** 이 저장 키로 보낸 요청이 모두 끝날 때까지 기다린다 (예: 완료를 서버가 반영한 뒤에 복습 목록을 읽기) */
export const whenSaved = (key: string): Promise<void> => queues.get(key) ?? Promise.resolve()

const currentRun = (key: string): Run | undefined => useRuns.getState().runs[key]

/** 이 연습(시작 시각으로 구분)의 서버 id를 브라우저 저장소에 적는다 */
function setServerId(key: string, startedAt: number, serverId: string) {
  useRuns.setState((s) => {
    const run = s.runs[key]
    return run && run.startedAt === startedAt ? { runs: { ...s.runs, [key]: { ...run, serverId } } } : s
  })
}

/** 지금 연습의 서버 id. 시작 요청이 끝나기 전이면 없다(순서대로 보내므로 보통은 있다) */
function serverIdOf(key: string, startedAt: number): string | undefined {
  const run = currentRun(key)
  return run && run.startedAt === startedAt ? run.serverId : undefined
}

const STATUS_NAMES: RunStatusName[] = ['in_progress', 'aborted', 'completed']

/**
 * 서버 세션을 다시 읽어 브라우저 저장소의 연습을 서버 상태로 맞춘다 (서버가 기준).
 * 고른 값·지금 단계·상태를 서버 것으로 바꾼다. 화면은 저장소를 보고 있으므로 서버의 단계로 옮겨 간다.
 */
async function resync(key: string, startedAt: number, id: string) {
  const view = await send(() => serverRequest<SessionView>(`/learner/sessions/${id}`))
  lastView.set(key, view)
  useRuns.setState((s) => {
    const run = s.runs[key]
    if (!run || run.startedAt !== startedAt) return s
    const order = stepOrderOf(run.scenarioId) ?? view.stepIds
    // 모든 단계를 마쳤으면(currentStepId 없음) 마지막 단계에 둔다
    const at = view.currentStepId ?? view.stepIds[view.stepIds.length - 1]
    const index = order.indexOf(at)
    const status = STATUS_NAMES.includes(view.status as RunStatusName) ? (view.status as RunStatusName) : run.status
    const now = Date.now()
    return {
      runs: {
        ...s.runs,
        [key]: {
          ...run,
          answers: { ...(view.prefilled ?? {}), ...view.answers },
          ...(index >= 0 ? { index } : {}),
          status,
          editing: false,
          stepEnteredAt: now,
          updatedAt: now,
        },
      },
    }
  })
}

function act(key: string, startedAt: number, action: string, stepId?: string, value?: unknown) {
  enqueue(key, async () => {
    const id = serverIdOf(key, startedAt)
    if (!id) return
    try {
      const res = await send(() =>
        serverRequest<ActionResult>(`/learner/sessions/${id}`, {
          method: 'PATCH',
          body: { action, ...(stepId ? { stepId } : {}), ...(value !== undefined ? { value } : {}) },
        }),
      )
      lastView.set(key, res.session)
    } catch (e) {
      if (!isRejected(e)) throw e
      // 서버와 화면이 어긋났다: 서버 상태로 화면을 맞춘다
      console.warn('[practiceServer] 서버와 연습 상태가 달라 서버 기준으로 맞춰요', e instanceof ServerError ? e.code : e)
      await resync(key, startedAt, id)
    }
  })
}

/** 부분 복습의 원래 연습: 서버가 알려 준, 같은 과제(과제가 없으면 자율 연습)의 가장 최근 완료 연습 */
async function originalServerId(reviewStoreKey: string, scenarioId: string): Promise<string | undefined> {
  const fullKey = reviewStoreKey.replace(/:review$/, '')
  const assignmentId = useRuns.getState().runs[fullKey]?.assignmentId
  const plan = await getReviewPlan(scenarioId, assignmentId)
  return plan.originalSessionId ?? undefined
}

export function installPracticeServer() {
  if (!usesServer) return
  const base = useRuns.getState()

  useRuns.setState({
    start: (key, scenarioId, mode, review, editGoal, assignmentId) => {
      base.start(key, scenarioId, mode, review, editGoal, assignmentId)
      const run = currentRun(key)
      if (!run) return
      enqueue(key, async () => {
        let view: SessionView
        if (review) {
          const original = await originalServerId(key, scenarioId)
          if (!original) throw new Error('부분 복습의 원래 연습이 서버에 없어요')
          view = await send(() =>
            serverRequest<SessionView>(`/learner/sessions/${original}/reviews`, {
              method: 'POST',
              body: { stepIds: review.reviewStepIds },
            }),
          )
        } else {
          view = await send(() =>
            serverRequest<SessionView>('/learner/sessions', {
              method: 'POST',
              body: assignmentId ? { mode, assignmentId } : { mode, scenarioId },
            }),
          )
        }
        lastView.set(key, view)
        setServerId(key, run.startedAt, view.id)
      })
    },

    setAnswer: (key, stepId, value) => {
      const before = currentRun(key)
      base.setAnswer(key, stepId, value)
      // 수정 화면에서 고르는 건 돌아올 때 edit으로 한 번에 보낸다 (서버는 확인 단계에 머물러 있다)
      if (before && !before.editing) act(key, before.startedAt, 'select', stepId, value)
    },

    submit: (key, stepId, value, correct) => {
      const before = currentRun(key)
      base.submit(key, stepId, value, correct)
      // 확인 단계의 값은 서버가 쓰지 않는다 (지금까지 고른 값 전체로 판정)
      if (before) act(key, before.startedAt, 'submit', stepId, value)
    },

    goTo: (key, index, stepId, editing) => {
      const before = currentRun(key)
      base.goTo(key, index, stepId, editing)
      if (!before) return
      if (before.editing && !editing) {
        // 수정 화면 → 확인 화면: 그 단계 값을 바꾼다 (BR-02: 오류 아님)
        act(key, before.startedAt, 'edit', stepId, currentRun(key)?.answers[stepId])
      } else if (!before.editing && index < before.index) {
        act(key, before.startedAt, 'back')
      }
      // 앞으로 가는 건 서버가 맞게 제출했을 때 스스로 넘어가므로 보내지 않는다
    },

    addHint: (key, stepId) => {
      const before = currentRun(key)
      base.addHint(key, stepId)
      if (before) act(key, before.startedAt, 'hint', stepId)
    },

    replay: (key, stepId) => {
      const before = currentRun(key)
      base.replay(key, stepId)
      if (before) act(key, before.startedAt, 'explain', stepId)
    },

    restart: (key, stepId) => {
      const before = currentRun(key)
      base.restart(key, stepId)
      if (before) act(key, before.startedAt, 'restart')
    },

    abort: (key, stepId) => {
      const before = currentRun(key)
      base.abort(key, stepId)
      if (before) act(key, before.startedAt, 'abort')
    },

    resume: (key) => {
      const before = currentRun(key)
      base.resume(key)
      if (before) act(key, before.startedAt, 'resume')
    },

    complete: (key, stepId) => {
      const before = currentRun(key)
      base.complete(key, stepId)
      if (!before) return
      const startedAt = before.startedAt
      enqueue(key, async () => {
        const id = serverIdOf(key, startedAt)
        if (!id) return
        // 확인 단계에서 바로 끝낸 경우: 서버에는 아직 확인 제출이 없으니 먼저 보낸다
        // 새로고침 뒤라 마지막 상태를 모르면 서버에서 다시 읽는다
        try {
          const view = lastView.get(key) ?? (await send(() => serverRequest<SessionView>(`/learner/sessions/${id}`)))
          if (view.currentStepId) {
            const res = await send(() =>
              serverRequest<ActionResult>(`/learner/sessions/${id}`, {
                method: 'PATCH',
                body: { action: 'submit', stepId: view.currentStepId },
              }),
            )
            lastView.set(key, res.session)
          }
          // 같은 완료 요청을 다시 보내도 서버는 한 번만 반영한다 (NFR-14)
          const done = await send(() => serverRequest<SessionView>(`/learner/sessions/${id}/completion`, { method: 'PUT' }))
          lastView.set(key, done)
        } catch (e) {
          if (!isRejected(e)) throw e
          // 서버 기준으로는 아직 끝나지 않았다(남은 단계·확인 불일치): 서버 상태로 되돌려 이어 하게 한다
          console.warn('[practiceServer] 서버 기준으로 아직 끝나지 않은 연습이에요', e instanceof ServerError ? e.code : e)
          await resync(key, startedAt, id)
        }
      })
    },
  })

  installSettingsSync()
}

/** 설정(글자 크기·도움말 시간)을 계정에 저장하고, 로그인하면 불러온다 (FR-SET-04) */
function installSettingsSync() {
  let applying = false
  let loadedFor: string | null = null

  const load = async (learnerId: string | null) => {
    if (!learnerId || learnerId === loadedFor) {
      if (!learnerId) loadedFor = null
      return
    }
    loadedFor = learnerId
    try {
      const s = await serverRequest<{ textSize: TextSize; idleSeconds: IdleSeconds }>('/learner/settings')
      applying = true
      useSettings.setState({ textSize: s.textSize, idleSeconds: s.idleSeconds })
    } catch (e) {
      console.warn('[practiceServer] 설정을 불러오지 못했어요', e)
    } finally {
      applying = false
    }
  }
  void load(useSession.getState().learnerId)
  useSession.subscribe((s) => void load(s.learnerId))

  useSettings.subscribe((state, prev) => {
    if (applying || !useSession.getState().learnerId) return
    if (state.textSize === prev.textSize && state.idleSeconds === prev.idleSeconds) return
    serverRequest('/learner/settings', {
      method: 'PUT',
      body: { textSize: state.textSize, idleSeconds: state.idleSeconds },
    }).catch((e) => console.warn('[practiceServer] 설정을 저장하지 못했어요', e))
  })
}
