import { create } from 'zustand'
import { createJSONStorage, persist } from 'zustand/middleware'

/** 로그인한 사람의 역할. 역할에 맞는 첫 화면으로 보낸다 (FR-ACC-05) */
export type Role = 'learner' | 'instructor'

type SessionState = {
  /** 로그인한 학습자 id. 강사로 로그인했거나 로그인하지 않았으면 null */
  learnerId: string | null
  role: Role | null
  /** 로그인 성공 */
  signIn: (userId: string, role: Role) => void
  /** null을 넣으면 로그아웃 (역할도 지운다) */
  setLearnerId: (learnerId: string | null) => void
}

/** 로그인한 사용자. 탭을 닫으면 사라지도록 sessionStorage에 저장한다. */
export const useSession = create<SessionState>()(
  persist(
    (set) => ({
      learnerId: null,
      role: null,
      signIn: (userId, role) => set({ role, learnerId: role === 'learner' ? userId : null }),
      setLearnerId: (learnerId) => set(learnerId ? { learnerId, role: 'learner' } : { learnerId: null, role: null }),
    }),
    { name: 'silver-practice-session', storage: createJSONStorage(() => sessionStorage) },
  ),
)
