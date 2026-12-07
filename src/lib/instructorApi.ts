import type {
  CreatedAssignment, LearnerResults, LearnerSummary, NewAssignment, NewLearner, Scenario,
} from '../types/instructor'

export const usesInstructorServer = import.meta.env.VITE_INSTRUCTOR_API === 'server'

export class InstructorApiError extends Error {
  readonly missingStepIds: string[]

  constructor(message: string, missingStepIds: string[] = []) {
    super(message)
    this.missingStepIds = missingStepIds
  }
}

export function instructorErrorMessage(error: unknown): string {
  return error instanceof InstructorApiError ? error.message : '요청을 처리하지 못했어요. 다시 시도해 주세요.'
}

async function request<T>(path: string, { method = 'GET', body }: { method?: string; body?: object } = {}): Promise<T> {
  const response = await fetch(`/api/v1${path}`, {
    method,
    credentials: 'same-origin',
    ...(body && { headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }),
  })

  if (!response.ok) {
    const error: { message?: string; details?: { missingStepIds?: string[] } } | null =
      await response.json().catch(() => null)
    const fallback = response.status === 401
      ? '다시 로그인해 주세요.'
      : '요청을 처리하지 못했어요. 다시 시도해 주세요.'
    throw new InstructorApiError(error?.message || fallback, error?.details?.missingStepIds)
  }

  if (response.status === 204) return undefined as T
  return response.json()
}

const loadMock = () => import('../mocks/instructorApi').then(({ mockInstructorApi }) => mockInstructorApi)
const learnerPath = (id: string) => `/instructor/learners/${encodeURIComponent(id)}`

export const instructorApi = {
  listLearners: (): Promise<{ learners: LearnerSummary[] }> => usesInstructorServer
    ? request('/instructor/learners') : loadMock().then((mock) => mock.listLearners()),
  registerLearner: (input: NewLearner): Promise<LearnerSummary> => usesInstructorServer
    ? request('/instructor/learners', { method: 'POST', body: input })
    : loadMock().then((mock) => mock.registerLearner(input)),
  resetPin: (id: string, pin: string): Promise<void> => usesInstructorServer
    ? request(`${learnerPath(id)}/pin`, { method: 'PUT', body: { pin } })
    : loadMock().then((mock) => mock.resetPin(id, pin)),
  unlinkLearner: (id: string): Promise<void> => usesInstructorServer
    ? request(`${learnerPath(id)}/link`, { method: 'DELETE' })
    : loadMock().then((mock) => mock.unlinkLearner(id)),
  listScenarios: (): Promise<{ scenarios: Scenario[] }> => usesInstructorServer
    ? request('/instructor/scenarios') : loadMock().then((mock) => mock.listScenarios()),
  createAssignments: (input: NewAssignment): Promise<CreatedAssignment> => usesInstructorServer
    ? request('/instructor/assignments', { method: 'POST', body: input })
    : loadMock().then((mock) => mock.createAssignments(input)),
  getResults: (id: string): Promise<LearnerResults> => usesInstructorServer
    ? request(`${learnerPath(id)}/results`) : loadMock().then((mock) => mock.getResults(id)),
  logout: (): Promise<void> => usesInstructorServer
    ? request('/auth/session', { method: 'DELETE' }) : Promise.resolve(),
}
