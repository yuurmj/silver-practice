import { create } from 'zustand'
import { createJSONStorage, persist } from 'zustand/middleware'

/** 글자 크기 3단계: 18 / 24 / 32px (NFR-04) */
export type TextSize = 'normal' | 'large' | 'xlarge'

/** 안내 제안 대기 시간(초). 0은 "안 함" (BR-07) */
export type IdleSeconds = 0 | 30 | 60 | 90

type SettingsState = {
  textSize: TextSize
  idleSeconds: IdleSeconds
  setTextSize: (size: TextSize) => void
  setIdleSeconds: (seconds: IdleSeconds) => void
}

/**
 * 학습자 설정. 설정 화면(SC-07)에서 바꾼다.
 * 입력이 없는 시간은 "설명 다시 보기"를 제안하는 데만 쓰고, 오답 처리나 종료에는 쓰지 않는다 (BR-07, NFR-08).
 */
export const useSettings = create<SettingsState>()(
  persist(
    (set) => ({
      textSize: 'normal',
      idleSeconds: 60,
      setTextSize: (textSize) => set({ textSize }),
      setIdleSeconds: (idleSeconds) => set({ idleSeconds }),
    }),
    { name: 'silver-practice-settings', storage: createJSONStorage(() => localStorage) },
  ),
)

/** 글자 크기를 <html data-text-size>에 반영한다. tokens.css가 이 값으로 기본 글자 크기를 바꾼다 */
function applyTextSize(size: TextSize) {
  if (typeof document !== 'undefined') document.documentElement.dataset.textSize = size
}

// 저장된 값을 처음에 한 번 반영하고, 바뀔 때마다 다시 반영한다 (모든 화면에 바로 적용)
applyTextSize(useSettings.getState().textSize)
useSettings.subscribe((state) => applyTextSize(state.textSize))
