import { create } from 'zustand'
import { createJSONStorage, persist } from 'zustand/middleware'

/** 안내 제안 대기 시간(초). 0은 "안 함" (BR-07) */
export type IdleSeconds = 0 | 30 | 60 | 90

type SettingsState = {
  idleSeconds: IdleSeconds
  setIdleSeconds: (seconds: IdleSeconds) => void
}

/**
 * 학습자 설정. 설정 화면(SC-07)에서 바꾸게 된다.
 * 입력이 없는 시간은 "설명 다시 보기"를 제안하는 데만 쓰고, 오답 처리나 종료에는 쓰지 않는다 (BR-07, NFR-08).
 */
export const useSettings = create<SettingsState>()(
  persist(
    (set) => ({
      idleSeconds: 60,
      setIdleSeconds: (idleSeconds) => set({ idleSeconds }),
    }),
    { name: 'silver-practice-settings', storage: createJSONStorage(() => localStorage) },
  ),
)
