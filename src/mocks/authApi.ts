import { LOCK_DURATION_MS, MAX_FAILED_ATTEMPTS, type LoginResult } from '../lib/auth'

// 개발용 가짜 계정. 백엔드가 붙으면 이 파일은 지운다.
const ACCOUNTS = [
  { id: 'learner-1', code: 'KA2817', pin: '1234', role: 'learner' as const },
  // 백엔드 개발용 강사 계정과 같게 (backend application.properties)
  { id: 'instructor-1', code: 'TC0001', pin: '0000', role: 'instructor' as const },
]

const failures = new Map<string, { count: number; lockedUntil: number }>()

export async function mockLogin(code: string, pin: string): Promise<LoginResult> {
  const record = failures.get(code) ?? { count: 0, lockedUntil: 0 }

  if (record.lockedUntil > Date.now()) {
    return { ok: false, reason: 'locked', lockedUntil: record.lockedUntil }
  }
  // 제한 시간이 지나면 횟수를 처음부터 센다
  if (record.lockedUntil !== 0) {
    record.count = 0
    record.lockedUntil = 0
  }

  const account = ACCOUNTS.find((a) => a.code === code && a.pin === pin)
  if (account) {
    failures.delete(code)
    return { ok: true, userId: account.id, role: account.role }
  }

  record.count += 1
  if (record.count >= MAX_FAILED_ATTEMPTS) {
    record.lockedUntil = Date.now() + LOCK_DURATION_MS
    failures.set(code, record)
    return { ok: false, reason: 'locked', lockedUntil: record.lockedUntil }
  }
  failures.set(code, record)
  return { ok: false, reason: 'invalid', failedCount: record.count }
}
