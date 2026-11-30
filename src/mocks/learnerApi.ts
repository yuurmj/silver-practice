import type { LearnerHome } from '../lib/learner'
import { SCENARIOS } from './scenarios'

// 개발용 가짜 데이터. 백엔드가 붙으면 이 파일은 지운다.
export async function mockGetLearnerHome(learnerId: string): Promise<LearnerHome> {
  if (learnerId !== 'learner-1') throw new Error('알 수 없는 학습자')
  return {
    name: '김순자',
    assignment: {
      scenarioId: 'cafe',
      title: '카페 주문 연습',
      summaryLines: ['따뜻한 라떼 · 큰 크기', '매장에서 마시기'],
    },
    review: { scenarioId: 'cafe', scenarioTitle: '카페 주문', stepNames: ['온도 고르기', '주문 확인'] },
    otherScenarios: SCENARIOS,
  }
}
