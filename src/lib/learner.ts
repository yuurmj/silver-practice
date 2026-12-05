import { mockGetLearnerHome } from '../mocks/learnerApi'
import type { ScenarioSummary } from '../mocks/scenarios'
import type { EditGoal } from './practice'

export type LearnerHome = {
  name: string
  /** 선생님이 내 주신 연습. 없으면 null */
  assignment: {
    scenarioId: string
    title: string
    /** 목표 요약 (한 줄씩) */
    summaryLines: string[]
    /** 수정 목표. 있으면 확인 단계에서 바꾸라고 지시한다 (FR-EDT-07, 선생님이 과제를 낼 때 정함) */
    editGoal?: EditGoal
  } | null
  otherScenarios: ScenarioSummary[]
}

export function getLearnerHome(learnerId: string): Promise<LearnerHome> {
  return mockGetLearnerHome(learnerId)
}
