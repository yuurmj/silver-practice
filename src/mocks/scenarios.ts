export type ScenarioSummary = {
  id: string
  title: string
  /** 목록에 보이는 한 줄 설명 */
  subtitle: string
}

export const SCENARIOS: ScenarioSummary[] = [
  { id: 'cafe', title: '카페 주문 연습', subtitle: '5단계' },
  { id: 'reservation', title: '예약 연습', subtitle: '날짜 · 시간 · 인원' },
]
