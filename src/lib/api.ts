import { useSession } from './session'

/**
 * 가짜 데이터(src/mocks)를 쓸지, 실제 서버(/api)에 요청할지.
 * 기본은 가짜 데이터. 서버와 붙여 볼 때만 `VITE_USE_MOCK=false npm run dev`로 띄운다.
 * API 모양: docs/API.md
 */
export const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false'

/** 서버 오류 응답 모양 (docs/API.md 0장). 로그인처럼 필드가 더 붙기도 한다 */
export type ApiErrorBody = { error: string; message?: string } & Record<string, unknown>

export class ApiError extends Error {
  readonly status: number
  readonly body: ApiErrorBody | null

  constructor(status: number, body: ApiErrorBody | null) {
    super(body?.message ?? `요청이 실패했어요 (${status})`)
    this.status = status
    this.body = body
  }
}

type Method = 'GET' | 'POST' | 'PUT'

/**
 * 서버에 JSON 요청을 보낸다. 로그인은 세션 쿠키로 유지된다 (같은 주소라 따로 설정할 것 없음).
 * 로그인이 풀려 401이 오면 로그인 화면으로 돌아가게 세션을 지운다. 204는 undefined.
 */
export async function api<T>(path: string, options: { method?: Method; body?: unknown } = {}): Promise<T> {
  const { method = 'GET', body } = options
  const res = await fetch(`/api${path}`, {
    method,
    headers: body === undefined ? undefined : { 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
    credentials: 'same-origin',
  })
  if (res.status === 204) return undefined as T

  const data: unknown = await res.json().catch(() => null)
  if (!res.ok) {
    // 로그인 화면의 "코드·PIN 틀림"은 로그인이 풀린 게 아니므로 제외한다
    if (res.status === 401 && path !== '/auth/login') useSession.getState().setLearnerId(null)
    throw new ApiError(res.status, data as ApiErrorBody | null)
  }
  return data as T
}

/**
 * 화면에서 데이터를 불러오다 실패했을 때. 로그인이 풀린 경우(401)는 이미 로그인 화면으로 보내므로 조용히 넘어간다.
 * 그 밖의 오류(서버 꺼짐 등)는 개발자 도구에 남긴다.
 */
export function reportLoadError(e: unknown) {
  if (e instanceof ApiError && e.status === 401) return
  console.error('[api] 불러오기 실패', e)
}
