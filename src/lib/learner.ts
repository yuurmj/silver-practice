import { mockGetLearnerHome } from '../mocks/learnerApi'
import { serverRequest, usesServer } from './server'
import type { ScenarioSummary } from '../mocks/scenarios'
import type { EditGoal } from './practice'

export type LearnerHome = {
  name: string
  /** 선생님이 내 주신 연습. 없으면 null */
  assignment: {
    /** 과제 id (서버). 시나리오를 과제 목표로 불러오고, 연습을 이 과제로 시작한다 */
    assignmentId?: string
    scenarioId: string
    title: string
    /** 목표 요약 (한 줄씩) */
    summaryLines: string[]
    /** 수정 목표. 있으면 확인 단계에서 바꾸라고 지시한다 (FR-EDT-07, 선생님이 과제를 낼 때 정함) */
    editGoal?: EditGoal
  } | null
  otherScenarios: ScenarioSummary[]
}

/** 서버 응답 GET /learner/home (필요한 필드만) */
type ServerHome = {
  name: string
  assignments: { assignmentId: string; scenarioId: string; title: string; summaryLines: string[] }[]
  otherScenarios: ScenarioSummary[]
}

export async function getLearnerHome(learnerId: string): Promise<LearnerHome> {
  if (!usesServer) return mockGetLearnerHome(learnerId)
  const home = await serverRequest<ServerHome>('/learner/home')
  // 배정된 과제가 여러 개면 가장 최근 것 하나를 보여 준다 (서버가 최신순으로 준다)
  const first = home.assignments[0]
  return {
    name: home.name,
    assignment: first
      ? { assignmentId: first.assignmentId, scenarioId: first.scenarioId, title: first.title, summaryLines: first.summaryLines }
      : null,
    otherScenarios: home.otherScenarios.map(({ id, title, subtitle }) => ({ id, title, subtitle })),
  }
}
