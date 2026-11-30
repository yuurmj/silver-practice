import { mockLogin } from '../mocks/authApi'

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

export function login(code: string, pin: string): Promise<LoginResult> {
  return mockLogin(code, pin)
}
