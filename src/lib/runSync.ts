import { api, USE_MOCK } from './api'
import { reviewKey, runKey, useRuns, type Run } from './practiceRun'
import { useSession } from './session'

/**
 * 연습 기록을 서버와 맞춘다 (docs/API.md 4장). 가짜 데이터 모드에서는 아무것도 하지 않는다.
 *
 * - 화면은 지금처럼 브라우저 저장소(useRuns)만 보고 움직인다. 서버는 그 내용을 따라 저장한다.
 * - 새 연습이 생기면 POST /runs로 서버 id(runId)를 받고, 그 뒤로 바뀔 때마다 PUT /runs/{runId}로 통째로 보낸다.
 * - 로그인하면 GET /runs로 서버 기록을 가져와 브라우저 저장소를 채운다 (다른 기기에서 한 연습도 보인다).
 * - 서버 저장이 실패해도 연습은 계속된다. 브라우저에 남아 있으니 다음 변경 때 다시 보낸다.
 */

/** 단계를 빠르게 넘길 때 요청이 몰리지 않게 잠깐 모아서 보낸다 */
const SAVE_DELAY_MS = 400

/** 서버에 처음 만드는 중인 연습 (같은 연습을 두 번 만들지 않게). 키: 저장 키 + 시작 시각 */
const creating = new Set<string>()
const timers = new Map<string, ReturnType<typeof setTimeout>>()
/** 서버에서 가져온 내용을 넣는 중이면 다시 서버로 보내지 않는다 */
let applying = false

const isMine = (key: string, learnerId: string) => key.startsWith(`${learnerId}:`)

/** 브라우저 저장소에서 이 연습의 runId를 채운다. 그사이 새 연습으로 바뀌었으면 건드리지 않는다 */
function setRunId(key: string, startedAt: number, runId: string) {
  useRuns.setState((s) => {
    const run = s.runs[key]
    return run && run.startedAt === startedAt ? { runs: { ...s.runs, [key]: { ...run, runId } } } : s
  })
}

async function create(key: string, run: Run) {
  const id = `${key}@${run.startedAt}`
  if (creating.has(id)) return
  creating.add(id)
  try {
    const review = run.reviewStepIds
      ? { reviewStepIds: run.reviewStepIds, prefill: run.prefill ?? {}, startIndex: run.startIndex ?? 0 }
      : null
    const created = await api<Run>('/runs', {
      method: 'POST',
      body: { scenarioId: run.scenarioId, mode: run.mode, assignmentId: run.assignmentId ?? null, review },
    })
    if (!created?.runId) return
    setRunId(key, run.startedAt, created.runId)
    // 만드는 동안 쌓인 내용(첫 단계 선택 등)을 바로 저장한다
    const latest = useRuns.getState().runs[key]
    if (latest?.runId === created.runId) await save(latest)
  } catch (e) {
    console.warn('[runSync] 연습을 서버에 만들지 못했어요', e)
  } finally {
    creating.delete(id)
  }
}

async function save(run: Run) {
  if (!run.runId) return
  try {
    await api(`/runs/${encodeURIComponent(run.runId)}`, { method: 'PUT', body: run })
  } catch (e) {
    console.warn('[runSync] 연습 기록을 저장하지 못했어요', e)
  }
}

function scheduleSave(key: string) {
  clearTimeout(timers.get(key))
  timers.set(
    key,
    setTimeout(() => {
      timers.delete(key)
      const run = useRuns.getState().runs[key]
      if (run) void save(run)
    }, SAVE_DELAY_MS),
  )
}

/** 서버 기록으로 브라우저 저장소를 채운다. 시작 시각이 가장 늦은 것이 현재 연습, 나머지는 지난 연습 */
export async function loadRunsFromServer(learnerId: string) {
  if (USE_MOCK) return
  let list: Run[]
  try {
    list = (await api<Run[]>('/runs')) ?? []
  } catch (e) {
    console.warn('[runSync] 연습 기록을 불러오지 못했어요', e)
    return
  }
  const grouped = new Map<string, Run[]>()
  for (const run of list) {
    const key = run.reviewStepIds ? reviewKey(learnerId, run.scenarioId) : runKey(learnerId, run.scenarioId)
    grouped.set(key, [...(grouped.get(key) ?? []), run])
  }

  applying = true
  try {
    useRuns.setState((s) => {
      const runs = { ...s.runs }
      const history = { ...s.history }
      for (const [key, items] of grouped) {
        const sorted = [...items].sort((a, b) => a.startedAt - b.startedAt)
        const last = sorted[sorted.length - 1]
        const local = runs[key]
        // 이 기기에서 방금 하던(서버보다 새로운) 연습은 그대로 둔다
        const keepLocal = local && local.startedAt >= last.startedAt && local.updatedAt >= last.updatedAt
        runs[key] = keepLocal ? local : last
        history[key] = keepLocal ? sorted.filter((r) => r.startedAt !== local.startedAt) : sorted.slice(0, -1)
      }
      return { runs, history }
    })
  } finally {
    applying = false
  }
}

/** 앱을 켤 때 한 번 부른다. 끄는 함수를 돌려준다 */
export function startRunSync(): () => void {
  if (USE_MOCK) return () => {}

  const stopRuns = useRuns.subscribe((state, prev) => {
    if (applying) return
    const learnerId = useSession.getState().learnerId
    if (!learnerId) return
    for (const [key, run] of Object.entries(state.runs)) {
      if (run === prev.runs[key] || !isMine(key, learnerId)) continue
      if (!run.runId) void create(key, run)
      else scheduleSave(key)
    }
  })

  // 로그인하면(또는 로그인한 채로 앱을 다시 열면) 서버 기록을 가져온다
  let loadedFor: string | null = null
  const load = (learnerId: string | null) => {
    if (learnerId && learnerId !== loadedFor) {
      loadedFor = learnerId
      void loadRunsFromServer(learnerId)
    }
    if (!learnerId) loadedFor = null
  }
  load(useSession.getState().learnerId)
  const stopSession = useSession.subscribe((s) => load(s.learnerId))

  return () => {
    stopRuns()
    stopSession()
  }
}
