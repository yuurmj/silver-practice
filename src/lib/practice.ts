import { mockGetPracticeScenario } from '../mocks/practiceApi'
import { ServerError, serverRequest, usesServer } from './server'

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
  /** 연습 결과 화면에서 한 줄 이름으로 쓰는 말 (예: 음료, 포장, 주문 확인) */
  resultLabel: string
  /** 혼자 하기의 "설명 다시 보기" 문구. 무엇을 하는 단계인지만 알려 주고 정답 위치는 알려 주지 않는다 (힌트와 구분, BR-04) */
  explain: string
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

/** 과제의 수정 목표: 확인 단계에서 이 단계 값을 바꾸라고 지시하고, 바뀐 값으로 판정한다 (FR-EDT-07) */
export type EditGoal = {
  stepId: string
  value: Answer
  /** 확인 화면에 보이는 변경 지시 (예: 온도를 차가운 것(ICE)으로 바꿔 주세요) */
  instruction: string
}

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

/** 과제 목표값. 부분 복습에서 앞 단계 값을 미리 채울 때 쓴다 (FR-REV-04) */
export function targetAnswer(step: PracticeStep): Answer | undefined {
  if (step.kind === 'choice') return step.correctId
  if (step.kind === 'count') return step.target
  return undefined
}

/**
 * 시나리오. 서버에서는 과제 id를 주면 그 과제의 목표값으로(정답·할 일 문구·안내), 없으면 시나리오 기본 목표로 채워 준다 (DR-01, FR-SCN-04).
 */
/** 서버에서 받은 시나리오의 단계 순서. 서버 상태로 화면을 다시 맞출 때 단계 위치(index)를 찾는 데 쓴다 (lib/practiceServer.ts) */
const stepOrders = new Map<string, string[]>()

export const stepOrderOf = (scenarioId: string): string[] | undefined => stepOrders.get(scenarioId)

export async function getPracticeScenario(scenarioId: string, assignmentId?: string): Promise<PracticeScenario | null> {
  if (!usesServer) return mockGetPracticeScenario(scenarioId)
  const query = assignmentId ? `?assignmentId=${encodeURIComponent(assignmentId)}` : ''
  try {
    const data = await serverRequest<PracticeScenario>(`/learner/scenarios/${encodeURIComponent(scenarioId)}${query}`)
    stepOrders.set(data.id, data.steps.map((st) => st.id))
    return { id: data.id, name: data.name, task: data.task, steps: data.steps }
  } catch (e) {
    if (e instanceof ServerError && e.status === 404) return null
    throw e
  }
}
