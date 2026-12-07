import { useState } from 'react'
import type { FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { instructorApi, InstructorApiError, instructorErrorMessage } from '../../lib/instructorApi'
import type { LearnerSummary, Scenario, Targets } from '../../types/instructor'
import useInstructorQuery from './useInstructorQuery'
import styles from './Instructor.module.css'

async function loadOptions() {
  const [{ scenarios }, { learners }] = await Promise.all([instructorApi.listScenarios(), instructorApi.listLearners()])
  return { scenarios, learners }
}

function AssignmentForm({ scenarios, learners }: { scenarios: Scenario[]; learners: LearnerSummary[] }) {
  const [scenarioId, setScenarioId] = useState(scenarios[0]?.id ?? '')
  const [targets, setTargets] = useState<Targets>({})
  const [learnerIds, setLearnerIds] = useState<string[]>([])
  const [missingSteps, setMissingSteps] = useState<string[]>([])
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)
  const [assignedCount, setAssignedCount] = useState(0)

  const scenario = scenarios.find(({ id }) => id === scenarioId)
  const recipients = learners.filter(({ id }) => learnerIds.includes(id))

  function chooseScenario(id: string) {
    setScenarioId(id)
    setTargets({})
    setMissingSteps([])
    setError('')
  }

  function saveGoal(stepId: string, value: string | number) {
    setTargets((previous) => ({ ...previous, [stepId]: value }))
    setMissingSteps((steps) => steps.filter((id) => id !== stepId))
    setError('')
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (saving || !scenario) return
    const missing = scenario.steps.filter(({ id }) => targets[id] === undefined)
    setMissingSteps(missing.map(({ id }) => id))
    if (missing.length) {
      setError(`목표를 선택해 주세요. ${missing.map(({ label }) => label).join(', ')}`)
      return
    }
    if (learnerIds.length === 0) {
      setError('과제를 배정할 학습자를 한 명 이상 고르세요.')
      return
    }

    setSaving(true)
    setError('')
    try {
      const { assignments } = await instructorApi.createAssignments({ scenarioId, targets, learnerIds })
      setAssignedCount(assignments.length)
    } catch (reason) {
      if (reason instanceof InstructorApiError) setMissingSteps(reason.missingStepIds)
      setError(instructorErrorMessage(reason))
    } finally {
      setSaving(false)
    }
  }

  if (assignedCount) {
    return (
      <section className={styles.panel}>
        <h2>과제 배정 완료</h2>
        <p role="status">{recipients.map(({ name }) => name).join(', ')} 님에게 {scenario?.title} 과제를 배정했어요. 총 {assignedCount}명입니다.</p>
        <div className={styles.actions}>
          <Link className={styles.primary} to="/instructor">강사 홈</Link>
          <button className={styles.secondary} onClick={() => {
            setAssignedCount(0)
            setLearnerIds([])
            chooseScenario(scenarios[0]?.id ?? '')
          }}>다른 과제 배정</button>
        </div>
      </section>
    )
  }

  if (!scenario || learners.length === 0) {
    return (
      <section className={styles.panel}>
        <p>{!scenario ? '배정할 수 있는 시나리오가 없어요.' : '배정할 학습자가 없어요. 강사 홈에서 학습자를 등록해 주세요.'}</p>
        <Link className={styles.secondary} to="/instructor">강사 홈</Link>
      </section>
    )
  }

  return (
    <form className={styles.split} onSubmit={submit}>
      <fieldset className={styles.formSections} disabled={saving}>
        <section className={styles.panel} aria-labelledby="scenario-title">
          <h2 id="scenario-title">연습할 상황</h2>
          <div className={styles.options} role="group" aria-labelledby="scenario-title">
            {scenarios.map((item) => (
              <label className={styles.option} key={item.id}>
                <input type="radio" name="scenario" checked={item.id === scenarioId} onChange={() => chooseScenario(item.id)} />
                {item.title}
              </label>
            ))}
          </div>
        </section>

        <section className={styles.panel} aria-labelledby="goals-title">
          <h2 id="goals-title">단계별 목표</h2>
          {scenario.steps.map((step) => {
            const missing = missingSteps.includes(step.id)
            const hintId = `goal-error-${step.id}`
            return (
              <fieldset key={step.id} className={styles.goal} aria-describedby={missing ? hintId : undefined}>
                <legend>{step.label}</legend>
                {step.kind === 'choice' ? (
                  <div className={styles.options}>
                    {step.options.map(({ value, label }) => (
                      <label className={styles.option} key={value}>
                        <input type="radio" name={`goal-${step.id}`} checked={targets[step.id] === value} onChange={() => saveGoal(step.id, value)} />
                        {label}
                      </label>
                    ))}
                  </div>
                ) : (
                  <select
                    aria-label={step.label} aria-invalid={missing} value={targets[step.id] ?? ''}
                    onChange={(event) => saveGoal(step.id, Number(event.target.value))}
                  >
                    <option value="" disabled>인원을 선택하세요</option>
                    {Array.from({ length: step.max - step.min + 1 }, (_, index) => index + step.min).map((count) => (
                      <option key={count} value={count}>{count}명</option>
                    ))}
                  </select>
                )}
                {missing && <p className={styles.fieldError} id={hintId}>{step.label}의 목표를 선택해 주세요.</p>}
              </fieldset>
            )
          })}
        </section>

        <section className={styles.panel} aria-labelledby="recipients-title">
          <h2 id="recipients-title">배정할 학습자</h2>
          <div className={styles.options} role="group" aria-labelledby="recipients-title">
            {learners.map(({ id, name }) => (
              <label className={styles.option} key={id}>
                <input type="checkbox" checked={learnerIds.includes(id)} onChange={(event) => {
                  const checked = event.target.checked
                  setLearnerIds((previous) => checked ? [...previous, id] : previous.filter((entry) => entry !== id))
                  setError('')
                }} />
                {name}
              </label>
            ))}
          </div>
        </section>
      </fieldset>

      <aside className={styles.panel} aria-labelledby="preview-title">
        <h2 id="preview-title">과제 미리보기</h2>
        <p className={styles.previewTitle}>{scenario.title}</p>
        <dl className={styles.details}>
          {scenario.steps.map((step) => {
            const value = targets[step.id]
            const label = step.kind === 'count' && typeof value === 'number' ? `${value}명`
              : step.kind === 'choice' ? step.options.find((option) => option.value === value)?.label : undefined
            return <div key={step.id}><dt>{step.label}</dt><dd>{label ?? '미선택'}</dd></div>
          })}
          <div><dt>선택한 학습자</dt><dd>{recipients.length}명</dd></div>
        </dl>
        {error && <p className={styles.error} role="alert">{error}</p>}
        <div className={styles.actions}>
          <button className={styles.primary} disabled={saving}>{saving ? '배정 중…' : '과제 배정하기'}</button>
          <Link className={styles.secondary} to="/instructor">취소</Link>
        </div>
      </aside>
    </form>
  )
}

export default function InstructorAssignmentPage() {
  const { data, error, refresh } = useInstructorQuery(loadOptions)

  return (
    <>
      <header className={styles.heading}><h1>새 과제 배정</h1></header>
      {error && <div className={styles.error}><p role="alert">{error}</p><button className={styles.secondary} onClick={refresh}>다시 불러오기</button></div>}
      {!data && !error && <p role="status">시나리오와 학습자 목록을 불러오는 중이에요.</p>}
      {data && <AssignmentForm scenarios={data.scenarios} learners={data.learners} />}
    </>
  )
}
