import { mockGetLearnerHome } from '../mocks/learnerApi'
import type { ScenarioSummary } from '../mocks/scenarios'

export type LearnerHome = {
  name: string
  /** 선생님이 내 주신 연습. 없으면 null */
  assignment: {
    scenarioId: string
    title: string
    /** 목표 요약 (한 줄씩) */
    summaryLines: string[]
  } | null
  otherScenarios: ScenarioSummary[]
}

export function getLearnerHome(learnerId: string): Promise<LearnerHome> {
  return mockGetLearnerHome(learnerId)
}
