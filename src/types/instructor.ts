export type ActiveAssignmentStatus = 'not_started' | 'in_progress' | 'aborted' | 'completed'
export type Targets = Record<string, string | number>

export type LearnerSummary = {
  id: string
  name: string
  loginCode: string
  assignmentCounts: Record<ActiveAssignmentStatus, number>
  reviewStepCount: number
}

type GoalStep = { id: string; label: string }
export type ScenarioStep = GoalStep & (
  | { kind: 'choice'; options: { value: string; label: string }[] }
  | { kind: 'count'; min: number; max: number }
)

export type Scenario = { id: string; title: string; steps: ScenarioStep[] }
export type NewLearner = { name: string; pin: string }
export type NewAssignment = { scenarioId: string; targets: Targets; learnerIds: string[] }
export type CreatedAssignment = {
  assignments: { id: string; learnerId: string; status: 'not_started' }[]
}

export type PracticeSession = {
  id: string
  kind: 'practice' | 'review'
  mode: 'follow' | 'solo'
  status: 'in_progress' | 'aborted' | 'completed'
  originalSessionId: string | null
  startedAt: string
  endedAt: string | null
  steps: { stepId: string; label: string; errors: number; hints: number; elapsedMs: number }[]
}

export type LearnerAssignmentResult = {
  id: string
  scenarioId: string
  scenarioTitle: string
  status: ActiveAssignmentStatus
  assignedAt: string
  targetLabels: { stepLabel: string; valueLabel: string }[]
  sessions: PracticeSession[]
  reviewSteps: { stepId: string; label: string; reasons: { kind: 'errors' | 'hints'; count: number }[] }[]
}

export type LearnerResults = {
  learner: Pick<LearnerSummary, 'id' | 'name'>
  assignments: LearnerAssignmentResult[]
}
