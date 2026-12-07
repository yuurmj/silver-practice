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
 * 서버 요청이 실패해도 연습은 계속된다(개발자 도구에 남긴다).
 */

type SessionView = { id: string; currentStepId: string | null; status: string }
type ActionResult = { session: SessionView }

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

function act(key: string, startedAt: number, action: string, stepId?: string, value?: unknown) {
  enqueue(key, async () => {
    const id = serverIdOf(key, startedAt)
    if (!id) return
    const res = await serverRequest<ActionResult>(`/learner/sessions/${id}`, {
      method: 'PATCH',
      body: { action, ...(stepId ? { stepId } : {}), ...(value !== undefined ? { value } : {}) },
    })
    lastView.set(key, res.session)
  })
}

/** 부분 복습의 원래 연습: 같은 시나리오의 전체 연습 중 가장 최근에 끝낸 것 */
function originalServerId(reviewStoreKey: string): string | undefined {
  const fullKey = reviewStoreKey.replace(/:review$/, '')
  const { runs, history } = useRuns.getState()
  const all = [runs[fullKey], ...(history[fullKey] ?? [])].filter((r): r is Run => Boolean(r))
  return all
    .filter((r) => r.status === 'completed' && r.serverId)
    .sort((a, b) => b.startedAt - a.startedAt)[0]?.serverId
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
          const original = originalServerId(key)
          if (!original) throw new Error('부분 복습의 원래 연습이 서버에 없어요')
          view = await serverRequest<SessionView>(`/learner/sessions/${original}/reviews`, {
            method: 'POST',
            body: { stepIds: review.reviewStepIds },
          })
        } else {
          view = await serverRequest<SessionView>('/learner/sessions', {
            method: 'POST',
            body: assignmentId ? { mode, assignmentId } : { mode, scenarioId },
          })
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
        const view = lastView.get(key) ?? (await serverRequest<SessionView>(`/learner/sessions/${id}`))
        if (view.currentStepId) {
          const res = await serverRequest<ActionResult>(`/learner/sessions/${id}`, {
            method: 'PATCH',
            body: { action: 'submit', stepId: view.currentStepId },
          })
          lastView.set(key, res.session)
        }
        const done = await serverRequest<SessionView>(`/learner/sessions/${id}/completion`, { method: 'PUT' })
        lastView.set(key, done)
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
