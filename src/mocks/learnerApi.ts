import type { LearnerHome } from '../lib/learner'
import { SCENARIOS } from './scenarios'

// 개발용 가짜 데이터. 백엔드가 붙으면 이 파일은 지운다.
export async function mockGetLearnerHome(learnerId: string): Promise<LearnerHome> {
  if (learnerId !== 'learner-1') throw new Error('알 수 없는 학습자')
  return {
    name: '김순자',
    assignment: {
      assignmentId: 'asg-1',
      scenarioId: 'cafe',
      title: '카페 주문 연습',
      summaryLines: ['따뜻한 라떼 · 큰 크기', '매장에서 마시기'],
      // 확인 화면에서 온도를 바꾸는 연습 (SRS UC-08 예시)
      editGoal: { stepId: 'temperature', value: 'ice', instruction: '온도를 차가운 것(ICE)으로 바꿔 주세요.' },
    },
    otherScenarios: SCENARIOS,
  }
}
