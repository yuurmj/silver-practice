import { useSession } from './session'

/**
 * 실제 서버(Spring, /api/v1)를 쓸지. 강사 화면과 같은 환경 변수 하나로 학습자·강사 모두 바뀐다.
 * `VITE_INSTRUCTOR_API=server npm run dev` (백엔드를 먼저 띄운다). 없으면 가짜 데이터(src/mocks)로 돌아간다.
 */
export const usesServer = import.meta.env.VITE_INSTRUCTOR_API === 'server'

/** 서버 오류 응답 { code, message, details? } */
export class ServerError extends Error {
  readonly status: number
  readonly code: string
  readonly details: Record<string, unknown>

  constructor(status: number, body: { code?: string; message?: string; details?: Record<string, unknown> } | null) {
    super(body?.message ?? `요청이 실패했어요 (${status})`)
    this.status = status
    this.code = body?.code ?? 'UNKNOWN'
    this.details = body?.details ?? {}
  }
}

/**
 * /api/v1 요청. 로그인은 세션 쿠키로 유지된다 (개발 중에는 vite가 /api를 8080으로 넘겨서 같은 주소로 보인다).
 * 로그인이 풀려 401이 오면 세션을 지워 로그인 화면으로 돌아가게 한다. 응답 본문이 없으면(204) undefined.
 */
export async function serverRequest<T>(path: string, options: { method?: string; body?: unknown } = {}): Promise<T> {
  const { method = 'GET', body } = options
  const res = await fetch(`/api/v1${path}`, {
    method,
    credentials: 'same-origin',
    headers: body === undefined ? undefined : { 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  if (res.status === 204) return undefined as T
  const data: unknown = await res.json().catch(() => null)
  if (!res.ok) {
    if (res.status === 401 && path !== '/auth/login') useSession.getState().setLearnerId(null)
    throw new ServerError(res.status, data as ConstructorParameters<typeof ServerError>[1])
  }
  return data as T
}
