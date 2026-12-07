import { create } from 'zustand'
import { createJSONStorage, persist } from 'zustand/middleware'

export type PreviewSize = 'phone' | 'tablet'

type PreviewState = {
  size: PreviewSize
  setSize: (size: PreviewSize) => void
}

/**
 * PC에서 볼 때 화면 틀 크기(개발·시연용). 기본은 폰.
 * 모든 화면이 같은 틀을 써서, 화면을 옮겨 다녀도 크기가 바뀌지 않는다.
 * 실제 폰·태블릿에서는 쓰지 않는다(틀 없이 기기 화면을 채운다).
 */
export const usePreview = create<PreviewState>()(
  persist(
    (set) => ({
      size: 'phone',
      setSize: (size) => set({ size }),
    }),
    { name: 'silver-practice-preview', storage: createJSONStorage(() => localStorage) },
  ),
)
