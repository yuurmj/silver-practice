import { mockLogin } from '../mocks/authApi'
import { usesServer } from './server'
import type { Role } from './session'

/** 로그인을 실제 서버(/api/v1/auth)로 할지 (lib/server.ts). 아니면 가짜 계정으로 로그인한다 */
export const usesAuthServer = usesServer

/** PIN을 연속으로 틀릴 수 있는 횟수 (FR-ACC-04) */
export const MAX_FAILED_ATTEMPTS = 5
/** 로그인 제한 시간: 5분 (NFR-12) */
export const LOCK_DURATION_MS = 5 * 60 * 1000

/** 로그인 코드: 영문 대문자 2자리 + 숫자 4자리 (FR-ACC-02) */
export const LOGIN_CODE_PATTERN = /^[A-Z]{2}\d{4}$/
export const LOGIN_CODE_LENGTH = 6
export const PIN_LENGTH = 4

export type LoginResult =
  | { ok: true; userId: string; role: Role }
  | { ok: false; reason: 'invalid'; failedCount: number }
  | { ok: false; reason: 'locked'; lockedUntil: number }

export async function login(code: string, pin: string): Promise<LoginResult> {
  if (!usesAuthServer) return mockLogin(code, pin)

  const res = await fetch('/api/v1/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    credentials: 'same-origin',
    body: JSON.stringify({ code, pin }),
  })
  const data: { id?: string; role?: string; details?: { failedCount?: number; lockedUntil?: number } } | null =
    await res.json().catch(() => null)
  // 200: 사용자 정보 { id, name, role, loginCode }
  if (res.ok && data?.id) return { ok: true, userId: data.id, role: data.role === 'instructor' ? 'instructor' : 'learner' }
  // 429: 5번 틀려서 잠김 (details.lockedUntil = 밀리초)
  if (res.status === 429)
    return { ok: false, reason: 'locked', lockedUntil: data?.details?.lockedUntil ?? Date.now() + LOCK_DURATION_MS }
  // 401: 코드·PIN이 틀림 (details.failedCount)
  if (res.status === 401) return { ok: false, reason: 'invalid', failedCount: data?.details?.failedCount ?? 0 }
  throw new Error(`로그인 요청 실패 (${res.status})`)
}

/** 서버 세션을 끝낸다 (FR-ACC-06). 가짜 계정이면 할 일이 없다 */
export async function logout(): Promise<void> {
  if (!usesAuthServer) return
  await fetch('/api/v1/auth/session', { method: 'DELETE', credentials: 'same-origin' }).catch(() => undefined)
}
