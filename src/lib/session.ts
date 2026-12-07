import { create } from 'zustand'
import { createJSONStorage, persist } from 'zustand/middleware'

type SessionState = {
  learnerId: string | null
  setLearnerId: (learnerId: string | null) => void
}

/** 로그인한 학습자. 탭을 닫으면 사라지도록 sessionStorage에 저장한다. */
export const useSession = create<SessionState>()(
  persist(
    (set) => ({
      learnerId: null,
      setLearnerId: (learnerId) => set({ learnerId }),
    }),
    { name: 'silver-practice-session', storage: createJSONStorage(() => sessionStorage) },
  ),
)
