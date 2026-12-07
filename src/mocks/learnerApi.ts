import type { LearnerHome } from '../lib/learner'
import { SCENARIOS } from './scenarios'

// 개발용 가짜 데이터. 백엔드가 붙으면 이 파일은 지운다.
export async function mockGetLearnerHome(learnerId: string): Promise<LearnerHome> {
  void learnerId // 서버로 로그인한 학습자도 같은 연습 데이터를 쓴다 (학습자 연습 API 연결 전까지)
  return {
    name: '김순자',
    assignment: {
      scenarioId: 'cafe',
      title: '카페 주문 연습',
      summaryLines: ['따뜻한 라떼 · 큰 크기', '매장에서 마시기'],
      // 확인 화면에서 온도를 바꾸는 연습 (SRS UC-08 예시)
      editGoal: { stepId: 'temperature', value: 'ice', instruction: '온도를 차가운 것(ICE)으로 바꿔 주세요.' },
    },
    otherScenarios: SCENARIOS,
  }
}
