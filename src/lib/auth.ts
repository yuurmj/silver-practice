import { mockLogin } from '../mocks/authApi'
import { api, ApiError, USE_MOCK } from './api'

/** PIN을 연속으로 틀릴 수 있는 횟수 (FR-ACC-04) */
export const MAX_FAILED_ATTEMPTS = 5
/** 로그인 제한 시간: 5분 (NFR-12) */
export const LOCK_DURATION_MS = 5 * 60 * 1000

/** 로그인 코드: 영문 대문자 2자리 + 숫자 4자리 (FR-ACC-02) */
export const LOGIN_CODE_PATTERN = /^[A-Z]{2}\d{4}$/
export const LOGIN_CODE_LENGTH = 6
export const PIN_LENGTH = 4

export type LoginResult =
  | { ok: true; learnerId: string }
  | { ok: false; reason: 'invalid'; failedCount: number }
  | { ok: false; reason: 'locked'; lockedUntil: number }

export async function login(code: string, pin: string): Promise<LoginResult> {
  if (USE_MOCK) return mockLogin(code, pin)
  try {
    const { learnerId } = await api<{ learnerId: string; name: string }>('/auth/login', {
      method: 'POST',
      body: { code, pin },
    })
    return { ok: true, learnerId }
  } catch (e) {
    // 401: 코드·PIN 틀림, 423: 5번 틀려서 잠김 (docs/API.md 1장)
    if (e instanceof ApiError && e.status === 401) return { ok: false, reason: 'invalid', failedCount: Number(e.body?.failedCount ?? 0) }
    if (e instanceof ApiError && e.status === 423) return { ok: false, reason: 'locked', lockedUntil: Number(e.body?.lockedUntil ?? 0) }
    throw e
  }
}

/** 서버 세션을 끝낸다 (FR-ACC-06). 실패해도 화면에서는 로그아웃한다 */
export async function logout(): Promise<void> {
  if (USE_MOCK) return
  await api('/auth/logout', { method: 'POST' }).catch(() => undefined)
}
