import { useCallback, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { instructorApi } from '../../lib/instructorApi'
import type { ActiveAssignmentStatus, LearnerAssignmentResult, PracticeSession } from '../../types/instructor'
import useInstructorQuery from './useInstructorQuery'
import styles from './Instructor.module.css'

const statusLabels: Record<ActiveAssignmentStatus, string> = {
  not_started: '미시작', in_progress: '진행 중', aborted: '중단', completed: '완료',
}

const dateTime = new Intl.DateTimeFormat('ko-KR', { dateStyle: 'medium', timeStyle: 'short' })

function duration(milliseconds: number) {
  const seconds = Math.floor(milliseconds / 1000)
  const minutes = Math.floor(seconds / 60)
  return minutes ? `${minutes}분 ${seconds % 60}초` : `${seconds}초`
}

function AssignmentResult({ assignment }: { assignment: LearnerAssignmentResult }) {
  const [kind, setKind] = useState<PracticeSession['kind']>(assignment.sessions.some((session) => session.kind === 'practice') ? 'practice' : 'review')
  const [sessionId, setSessionId] = useState('')
  const practiceCount = assignment.sessions.filter((session) => session.kind === 'practice').length
  const reviewCount = assignment.sessions.length - practiceCount
  const matchingSessions = assignment.sessions.filter((session) => session.kind === kind)
  const session = matchingSessions.find(({ id }) => id === sessionId) ?? matchingSessions[0]

  return (
    <div className={styles.split}>
      <section className={styles.panel} aria-labelledby="steps-title">
        <h2 id="steps-title">단계별 기록</h2>
        <div className={styles.actions} role="group" aria-label="연습 기록 종류">
          <button className={styles.secondary} aria-pressed={kind === 'practice'} onClick={() => setKind('practice')}>원래 연습 {practiceCount}회</button>
          <button className={styles.secondary} aria-pressed={kind === 'review'} onClick={() => setKind('review')}>부분 복습 {reviewCount}회</button>
        </div>
        {matchingSessions.length > 1 && (
          <label className={styles.field}>
            조회할 기록
            <select value={session.id} onChange={(event) => setSessionId(event.target.value)}>
              {matchingSessions.map((item) => <option key={item.id} value={item.id}>{dateTime.format(new Date(item.startedAt))} · {statusLabels[item.status]}</option>)}
            </select>
          </label>
        )}
        {session ? (
          <>
            <p className={styles.muted}>
              <time dateTime={session.startedAt}>{dateTime.format(new Date(session.startedAt))}</time>
              {' · '}{session.mode === 'solo' ? '혼자 하기' : '따라 하기'}{' · '}{statusLabels[session.status]}
            </p>
            {session.steps.length ? (
              <div className={styles.tableScroll}>
                <table className={styles.table}>
                  <thead><tr><th scope="col">단계</th><th scope="col">오류</th><th scope="col">힌트</th><th scope="col">소요 시간</th></tr></thead>
                  <tbody>{session.steps.map((step) => <tr key={step.stepId}>
                    <th scope="row">{step.label}</th><td>{step.errors}회</td><td>{step.hints}회</td><td>{duration(step.elapsedMs)}</td>
                  </tr>)}</tbody>
                </table>
              </div>
            ) : <p>저장된 단계 기록이 없어요.</p>}
          </>
        ) : <p>{kind === 'practice' ? '원래 연습' : '부분 복습'} 기록이 아직 없어요.</p>}
      </section>

      <div className={styles.formSections}>
        <section className={styles.panel} aria-labelledby="review-steps-title">
          <h2 id="review-steps-title">다시 연습할 단계</h2>
          {assignment.reviewSteps.length ? (
            <ul className={styles.reviewList}>{assignment.reviewSteps.map(({ stepId, label, reasons }) => (
              <li key={stepId}><strong>{label}</strong><span>{reasons.map(({ kind: reason, count }) => `${reason === 'errors' ? '오류' : '힌트'} ${count}회`).join(', ')}</span></li>
            ))}</ul>
          ) : <p>현재 다시 연습할 단계가 없어요.</p>}
        </section>
        <section className={styles.panel} aria-labelledby="assignment-goals-title">
          <h2 id="assignment-goals-title">과제 목표</h2>
          <dl className={styles.details}>{assignment.targetLabels.map(({ stepLabel, valueLabel }) => (
            <div key={stepLabel}><dt>{stepLabel}</dt><dd>{valueLabel}</dd></div>
          ))}</dl>
        </section>
      </div>
    </div>
  )
}

function LearnerResult({ learnerId }: { learnerId: string }) {
  const load = useCallback(() => instructorApi.getResults(learnerId), [learnerId])
  const { data, error, refresh } = useInstructorQuery(load)
  const [assignmentId, setAssignmentId] = useState('')
  const assignment = data?.assignments.find(({ id }) => id === assignmentId) ?? data?.assignments[0]

  return (
    <>
      <header className={styles.heading}>
        <h1>{data ? `${data.learner.name} 님의 연습 결과` : '학습자 연습 결과'}</h1>
        <Link className={styles.secondary} to="/instructor/results">학습자 목록</Link>
      </header>
      {error && <div className={styles.error}><p role="alert">{error}</p><button className={styles.secondary} onClick={refresh}>다시 불러오기</button></div>}
      {!data && !error && <p role="status">연습 기록을 불러오는 중이에요.</p>}
      {data && !assignment && <p>배정된 과제가 없어요.</p>}
      {data && assignment && (
        <>
          <label className={styles.field}>
            배정 과제 · 수행 상태
            <select value={assignment.id} onChange={(event) => setAssignmentId(event.target.value)}>
              {data.assignments.map((item) => (
                <option key={item.id} value={item.id}>{item.scenarioTitle} · {statusLabels[item.status]} · {dateTime.format(new Date(item.assignedAt))}</option>
              ))}
            </select>
          </label>
          <AssignmentResult key={assignment.id} assignment={assignment} />
        </>
      )}
    </>
  )
}

function ResultList() {
  const { data, error, refresh } = useInstructorQuery(instructorApi.listLearners)

  return (
    <>
      <header className={styles.heading}><h1>학습자 결과</h1></header>
      {error && <div className={styles.error}><p role="alert">{error}</p><button className={styles.secondary} onClick={refresh}>다시 불러오기</button></div>}
      {!data && !error && <p role="status">학습자 목록을 불러오는 중이에요.</p>}
      {data && (data.learners.length ? (
        <ul className={styles.resultList}>
          {data.learners.map(({ id, name, assignmentCounts }) => (
            <li key={id} className={styles.panel}>
              <h2>{name}</h2>
              <p>{Object.entries(assignmentCounts).map(([status, count]) => `${statusLabels[status as ActiveAssignmentStatus]} ${count}개`).join(' · ')}</p>
              <Link className={styles.secondary} to={`/instructor/results/${encodeURIComponent(id)}`} aria-label={`${name} 님 결과 보기`}>결과 보기</Link>
            </li>
          ))}
        </ul>
      ) : <p>연결된 학습자가 없어요.</p>)}
    </>
  )
}

export default function InstructorResultsPage() {
  const { learnerId } = useParams()
  return learnerId ? <LearnerResult key={learnerId} learnerId={learnerId} /> : <ResultList />
}
