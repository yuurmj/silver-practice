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
  /** 다시 연습할 단계(복습 대상). 없으면 null (BR-03, BR-10: 최대 3단계) */
  review: {
    scenarioId: string
    scenarioTitle: string
    stepNames: string[]
  } | null
  otherScenarios: ScenarioSummary[]
}

export function getLearnerHome(learnerId: string): Promise<LearnerHome> {
  return mockGetLearnerHome(learnerId)
}
