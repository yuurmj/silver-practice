import { useEffect, useState } from 'react'

const ACTIVITY_EVENTS = ['pointerdown', 'keydown', 'wheel', 'touchstart'] as const

/**
 * 설정한 시간 동안 아무 입력이 없으면 true. resetKey(예: 단계 id)가 바뀌면 다시 센다.
 * 입력이 없다는 이유로 오답 처리하거나 연습을 끝내지 않고, 안내를 제안하는 데만 쓴다 (BR-07, NFR-08).
 */
export function useIdle(seconds: number, enabled: boolean, resetKey: string): boolean {
  // 어느 단계에서 대기 시간이 지났는지만 기억한다
  const [idleFor, setIdleFor] = useState<string | null>(null)

  useEffect(() => {
    if (!enabled || seconds <= 0) return
    let timer = window.setTimeout(() => setIdleFor(resetKey), seconds * 1000)
    // 이미 뜬 안내는 입력이 있어도 그대로 둔다. 안내를 누르려는 순간 사라지면 눌러 볼 수가 없다.
    const onActivity = () => {
      window.clearTimeout(timer)
      timer = window.setTimeout(() => setIdleFor(resetKey), seconds * 1000)
    }
    ACTIVITY_EVENTS.forEach((name) => document.addEventListener(name, onActivity, true))
    return () => {
      setIdleFor(null)
      window.clearTimeout(timer)
      ACTIVITY_EVENTS.forEach((name) => document.removeEventListener(name, onActivity, true))
    }
  }, [seconds, enabled, resetKey])

  return enabled && idleFor === resetKey
}
