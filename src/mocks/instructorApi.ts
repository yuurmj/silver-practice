import { InstructorApiError } from '../lib/instructorApi'
import type {
  ActiveAssignmentStatus, CreatedAssignment, LearnerAssignmentResult, LearnerSummary,
  NewAssignment, NewLearner, Scenario, ScenarioStep, Targets,
} from '../types/instructor'

type MockLearner = Pick<LearnerSummary, 'id' | 'name' | 'loginCode'> & { linked: boolean }
type MockAssignment = Omit<LearnerAssignmentResult, 'status'> & {
  learnerId: string
  status: ActiveAssignmentStatus | 'closed'
}
type MockState = { learners: MockLearner[]; assignments: MockAssignment[]; nextCode: number }

const storageKey = 'silver-practice-instructor-demo-v1'
const choice = (id: string, label: string, options: [string, string][]): ScenarioStep => ({
  id, label, kind: 'choice', options: options.map(([value, label]) => ({ value, label })),
})

const scenarios: Scenario[] = [
  {
    id: 'cafe', title: '카페 주문', steps: [
      choice('drink', '음료', [['americano', '아메리카노'], ['latte', '카페 라떼']]),
      choice('temperature', '온도', [['hot', 'HOT · 따뜻하게'], ['ice', 'ICE · 차갑게']]),
      choice('size', '크기', [['regular', '보통'], ['large', '큰 것'], ['xlarge', '아주 큰 것']]),
      choice('place', '먹는 곳', [['dine-in', '매장'], ['take-out', '포장']]),
    ],
  },
  {
    id: 'reservation', title: '식당 예약', steps: [
      choice('date', '날짜', [['dec-3', '12월 3일'], ['dec-4', '12월 4일'], ['dec-5', '12월 5일']]),
      choice('time', '시간', [['11', '오전 11시'], ['12', '오후 12시'], ['18', '오후 6시'], ['19', '오후 7시']]),
      { id: 'people', label: '인원', kind: 'count', min: 1, max: 10 },
    ],
  },
]

function labelTargets(scenario: Scenario, targets: Targets) {
  return scenario.steps.map((step) => ({
    stepLabel: step.label,
    valueLabel: step.kind === 'count' ? `${targets[step.id]}명`
      : step.options.find(({ value }) => value === targets[step.id])?.label ?? '',
  }))
}

function createDemoState(): MockState {
  return {
    nextCode: 2820,
    learners: [
      { id: 'learner-1', name: '김순자', loginCode: 'KA2817', linked: true },
      { id: 'learner-2', name: '박영호', loginCode: 'KA2818', linked: true },
      { id: 'learner-3', name: '정복례', loginCode: 'KA2819', linked: true },
    ],
    assignments: [{
      id: 'demo-cafe', learnerId: 'learner-1', scenarioId: 'cafe', scenarioTitle: '카페 주문',
      assignedAt: '2026-12-05T01:00:00Z', status: 'completed',
      targetLabels: labelTargets(scenarios[0], { drink: 'latte', temperature: 'hot', size: 'large', place: 'dine-in' }),
      sessions: [
        {
          id: 'demo-review', kind: 'review', mode: 'solo', status: 'completed', originalSessionId: 'demo-session',
          startedAt: '2026-12-05T04:03:00Z', endedAt: '2026-12-05T04:03:16Z',
          steps: [{ stepId: 'temperature', label: '온도', errors: 0, hints: 0, elapsedMs: 16000 }],
        },
        {
          id: 'demo-session', kind: 'practice', mode: 'solo', status: 'completed', originalSessionId: null,
          startedAt: '2026-12-05T04:00:00Z', endedAt: '2026-12-05T04:02:13Z',
          steps: [
            { stepId: 'drink', label: '음료', errors: 0, hints: 0, elapsedMs: 12000 },
            { stepId: 'temperature', label: '온도', errors: 2, hints: 0, elapsedMs: 48000 },
            { stepId: 'size', label: '크기', errors: 0, hints: 0, elapsedMs: 18000 },
            { stepId: 'place', label: '먹는 곳', errors: 0, hints: 0, elapsedMs: 29000 },
            { stepId: 'confirm', label: '주문 확인', errors: 0, hints: 0, elapsedMs: 26000 },
          ],
        },
      ],
      reviewSteps: [{ stepId: 'temperature', label: '온도', reasons: [{ kind: 'errors', count: 2 }] }],
    }],
  }
}

function readState(): MockState {
  const saved = localStorage.getItem(storageKey)
  return saved ? JSON.parse(saved) : createDemoState()
}

function writeState(state: MockState) {
  localStorage.setItem(storageKey, JSON.stringify(state))
}

function getLinkedLearner(state: MockState, id: string) {
  const learner = state.learners.find((item) => item.linked && item.id === id)
  if (!learner) throw new InstructorApiError('연결된 학습자를 찾을 수 없어요.')
  return learner
}

function activeAssignments(state: MockState, id: string) {
  return state.assignments.filter((item): item is MockAssignment & LearnerAssignmentResult =>
    item.learnerId === id && item.status !== 'closed',
  )
}

function summarize(state: MockState, { id, name, loginCode }: MockLearner): LearnerSummary {
  const assignmentCounts = { not_started: 0, in_progress: 0, aborted: 0, completed: 0 }
  let reviewStepCount = 0
  for (const item of activeAssignments(state, id)) {
    assignmentCounts[item.status] += 1
    reviewStepCount += item.reviewSteps.length
  }
  return { id, name, loginCode, assignmentCounts, reviewStepCount }
}

function validatePin(pin: string) {
  if (!/^\d{4}$/.test(pin)) throw new InstructorApiError('PIN은 숫자 4자리로 입력해 주세요.')
}

function nextMockCode(state: MockState) {
  const sequence = state.nextCode++
  const prefix = 260 + Math.floor(sequence / 10000)
  if (prefix >= 676) throw new InstructorApiError('발급할 로그인 코드가 없어요.')
  const letters = String.fromCharCode(65 + Math.floor(prefix / 26), 65 + (prefix % 26))
  return `${letters}${String(sequence % 10000).padStart(4, '0')}`
}

export const mockInstructorApi = {
  listLearners() {
    const state = readState()
    return { learners: state.learners.filter(({ linked }) => linked).map((learner) => summarize(state, learner)) }
  },
  registerLearner({ name, pin }: NewLearner) {
    validatePin(pin)
    const learnerName = name.trim()
    if (!learnerName) throw new InstructorApiError('학습자 이름을 입력해 주세요.')
    const state = readState()
    const learner = { id: crypto.randomUUID(), name: learnerName, loginCode: nextMockCode(state), linked: true }
    state.learners.push(learner)
    writeState(state)
    return summarize(state, learner)
  },
  resetPin(id: string, pin: string) {
    getLinkedLearner(readState(), id)
    validatePin(pin)
  },
  unlinkLearner(id: string) {
    const state = readState()
    getLinkedLearner(state, id).linked = false
    for (const item of state.assignments) {
      if (item.learnerId === id && item.status !== 'completed') item.status = 'closed'
    }
    writeState(state)
  },
  listScenarios() {
    return { scenarios }
  },
  createAssignments({ scenarioId, targets, learnerIds }: NewAssignment): CreatedAssignment {
    const scenario = scenarios.find(({ id }) => id === scenarioId)
    if (!scenario) throw new InstructorApiError('배정할 시나리오를 고르세요.')
    const missing = scenario.steps.filter(({ id }) => targets[id] === undefined)
    if (missing.length) throw new InstructorApiError('단계별 목표를 선택해 주세요.', missing.map(({ id }) => id))
    const invalidTarget = scenario.steps.some((step) => {
      const value = targets[step.id]
      return step.kind === 'choice' ? !step.options.some((option) => option.value === value)
        : typeof value !== 'number' || !Number.isInteger(value) || value < step.min || value > step.max
    })
    if (invalidTarget || Object.keys(targets).length !== scenario.steps.length) {
      throw new InstructorApiError('단계별 목표를 다시 확인해 주세요.')
    }
    const recipients = [...new Set(learnerIds)]
    if (!recipients.length) throw new InstructorApiError('과제를 배정할 학습자를 고르세요.')
    const state = readState()
    recipients.forEach((id) => getLinkedLearner(state, id))
    const targetLabels = labelTargets(scenario, targets)
    const assignedAt = new Date().toISOString()
    const assignments = recipients.map((learnerId) => ({ id: crypto.randomUUID(), learnerId, status: 'not_started' as const }))
    state.assignments.unshift(...assignments.map((assignment) => ({
      ...assignment, scenarioId, scenarioTitle: scenario.title, assignedAt, targetLabels, sessions: [], reviewSteps: [],
    })))
    writeState(state)
    return { assignments }
  },
  getResults(id: string) {
    const state = readState()
    const { name } = getLinkedLearner(state, id)
    const assignments = activeAssignments(state, id)
    return { learner: { id, name }, assignments }
  },
}
