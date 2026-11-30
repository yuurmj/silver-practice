import { mockGetPracticeScenario } from '../mocks/practiceApi'

/** 선택지 한 칸 */
export type Option = {
  id: string
  title: string
  /** 칸 안의 작은 설명 */
  sub: string
  /** 마지막 확인 화면에 보일 말. 없으면 title을 쓴다. */
  summary?: string
}

/** 코치마크(눌러야 할 곳을 알려 주는 말풍선) 내용 */
export type Coach = { title: string; body: string }

type StepBase = {
  id: string
  /** 진행 표시 옆에 보이는 단계 이름 (예: 음료 고르기) */
  label: string
  question: string
  coach: Coach
}

/** 여러 칸 중 하나를 고르는 단계. layout: 한 줄 2칸 / 한 줄 3칸 / 2×2 격자 */
export type ChoiceStep = StepBase & {
  kind: 'choice'
  layout: 'row2' | 'row3' | 'grid2'
  options: Option[]
  correctId: string
  /** 아래 줄 안내 (예: 카페 라떼를 누르면 아래 다음 버튼이 켜져요) */
  hint: string
  /** 확인 화면 행 이름 (예: 음료) */
  summaryLabel: string
}

/** + / − 버튼으로 숫자를 맞추는 단계 (예: 인원) */
export type CountStep = StepBase & {
  kind: 'count'
  unit: string
  min: number
  max: number
  start: number
  target: number
  hint: string
  summaryLabel: string
}

/** 마지막 확인 단계 */
export type ConfirmStep = StepBase & {
  kind: 'confirm'
  confirmLabel: string
  cancelLabel: string
}

export type PracticeStep = ChoiceStep | CountStep | ConfirmStep

export type PracticeScenario = {
  id: string
  /** 상단 바 제목에 쓰는 이름 (예: 카페 주문 → "카페 주문 · 따라 하기") */
  name: string
  /** 오늘 할 일 */
  task: string
  steps: PracticeStep[]
}

export type Answer = string | number

/** 확인 화면에 보일 한 줄 값 */
export function answerSummary(step: ChoiceStep | CountStep, answer: Answer | undefined): string {
  if (answer === undefined) return ''
  if (step.kind === 'count') return `${answer}${step.unit}`
  const option = step.options.find((o) => o.id === answer)
  return option ? (option.summary ?? option.title) : ''
}

/** 이 단계의 값이 과제 목표와 같은지. 확인 단계는 따로 모아서 본다. */
export function isAnswerCorrect(step: PracticeStep, answer: Answer | undefined): boolean {
  if (step.kind === 'choice') return answer === step.correctId
  if (step.kind === 'count') return answer === step.target
  return false
}

export async function getPracticeScenario(scenarioId: string): Promise<PracticeScenario | null> {
  return mockGetPracticeScenario(scenarioId)
}
