import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { instructorApi, instructorErrorMessage } from '../../lib/instructorApi'
import type { LearnerSummary } from '../../types/instructor'
import useInstructorQuery from './useInstructorQuery'
import styles from './Instructor.module.css'

type DialogAction =
  | { kind: 'register' }
  | { kind: 'registered'; learner: LearnerSummary }
  | { kind: 'reset' | 'unlink'; learner: LearnerSummary }

type DialogProps = {
  action: DialogAction
  close: () => void
  onRegistered: (learner: LearnerSummary) => void
  onComplete: (message: string) => void
}

function LearnerDialog({ action, close, onRegistered, onComplete }: DialogProps) {
  const dialog = useRef<HTMLDialogElement>(null)
  const [name, setName] = useState('')
  const [pin, setPin] = useState('')
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    if (dialog.current && !dialog.current.open) dialog.current.showModal()
  }, [])

  const heading = {
    register: '학습자 등록', registered: '학습자 등록 완료', reset: 'PIN 재지정', unlink: '연결 해제',
  }[action.kind]

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (saving || action.kind === 'registered') return
    setSaving(true)
    setError('')
    try {
      if (action.kind === 'register') {
        onRegistered(await instructorApi.registerLearner({ name: name.trim(), pin }))
      } else if (action.kind === 'reset') {
        await instructorApi.resetPin(action.learner.id, pin)
        onComplete(`${action.learner.name} 님의 PIN을 재지정했어요.`)
      } else {
        await instructorApi.unlinkLearner(action.learner.id)
        onComplete(`${action.learner.name} 님과의 연결을 해제했어요.`)
      }
    } catch (reason) {
      setError(instructorErrorMessage(reason))
    } finally {
      setSaving(false)
    }
  }

  return (
    <dialog
      ref={dialog} className={styles.dialog} aria-labelledby="learner-dialog-title"
      onCancel={(event) => { event.preventDefault(); if (!saving) close() }}
    >
      <h2 id="learner-dialog-title">{heading}</h2>
      {action.kind === 'registered' ? (
        <>
          <p>{action.learner.name} 님의 로그인 코드</p>
          <output className={styles.loginCode}>{action.learner.loginCode}</output>
          <p className={styles.muted}>이 코드와 설정한 PIN으로 로그인할 수 있게 학습자에게 안내해 주세요.</p>
          <button className={styles.primary} onClick={close}>확인</button>
        </>
      ) : (
        <form onSubmit={submit}>
          {action.kind === 'register' && (
            <label className={styles.field}>
              학습자 이름 또는 별칭
              <input required value={name} disabled={saving} onChange={(event) => setName(event.target.value)} />
            </label>
          )}
          {action.kind === 'reset' && <p>{action.learner.name} 님의 새 PIN을 입력해 주세요.</p>}
          {action.kind !== 'unlink' && (
            <label className={styles.field}>
              {action.kind === 'register' ? '초기 PIN' : '새 PIN'}
              <input
                type="password" inputMode="numeric" pattern="[0-9]{4}" maxLength={4} required
                autoComplete="new-password" aria-describedby="learner-pin-hint" value={pin} disabled={saving}
                onChange={(event) => setPin(event.target.value)}
              />
              <span id="learner-pin-hint" className={styles.muted}>숫자 4자리</span>
            </label>
          )}
          {action.kind === 'unlink' && (
            <p>{action.learner.name} 님과의 연결을 해제할까요? 배정한 미완료 과제가 종료됩니다. 학습자 본인은 기존 연습 기록을 계속 볼 수 있어요.</p>
          )}
          {error && <p role="alert" className={styles.error}>{error}</p>}
          <div className={styles.actions}>
            <button type="button" className={styles.secondary} disabled={saving} onClick={close}>취소</button>
            <button type="submit" className={styles.primary} disabled={saving}>
              {saving ? '처리 중…' : action.kind === 'register' ? '등록하기' : heading}
            </button>
          </div>
        </form>
      )}
    </dialog>
  )
}

export default function InstructorHomePage() {
  const { data, error, refresh } = useInstructorQuery(instructorApi.listLearners)
  const [action, setAction] = useState<DialogAction>()
  const [notice, setNotice] = useState('')
  const registerButton = useRef<HTMLButtonElement>(null)
  const opener = useRef<HTMLElement>(null)
  const learners = data?.learners ?? []
  const reviewCount = learners.reduce((sum, learner) => sum + learner.reviewStepCount, 0)

  function openDialog(nextAction: DialogAction, element: HTMLElement) {
    opener.current = element
    setNotice('')
    setAction(nextAction)
  }

  function closeDialog() {
    setAction(undefined)
    const trigger = opener.current
    requestAnimationFrame(() => (trigger?.isConnected ? trigger : registerButton.current)?.focus())
  }

  return (
    <>
      <header className={styles.heading}>
        <h1>강사 홈</h1>
        <div className={styles.actions}>
          <button
            ref={registerButton} className={styles.secondary}
            onClick={(event) => openDialog({ kind: 'register' }, event.currentTarget)}
          >학습자 등록</button>
          <Link className={styles.primary} to="/instructor/assignments/new">새 과제 배정</Link>
        </div>
      </header>

      {notice && <p className={styles.notice} role="status">{notice}</p>}
      {error && (
        <div className={styles.error}>
          <p role="alert">{error}</p>
          <button className={styles.secondary} onClick={refresh}>다시 불러오기</button>
        </div>
      )}
      {!data && !error && <p role="status">학습자 목록을 불러오는 중이에요.</p>}
      {data && (
        <>
          <dl className={styles.stats}>
            <div><dt>연결된 학습자</dt><dd>{learners.length}명</dd></div>
            <div><dt>다시 연습할 단계</dt><dd>{reviewCount}개</dd></div>
          </dl>
          <section className={styles.panel} aria-labelledby="learners-title">
            <h2 id="learners-title">담당 학습자</h2>
            {learners.length === 0 ? <p>등록한 학습자가 없어요. 학습자를 등록해 연습을 시작하세요.</p> : (
              <div className={styles.tableScroll}>
                <table className={styles.table}>
                  <thead><tr><th scope="col">학습자</th><th scope="col">로그인 코드</th><th scope="col">배정 과제</th><th scope="col">관리</th></tr></thead>
                  <tbody>{learners.map((learner) => (
                    <tr key={learner.id}>
                      <th scope="row">{learner.name}</th>
                      <td className={styles.codeText}>{learner.loginCode}</td>
                      <td>{Object.values(learner.assignmentCounts).reduce((total, count) => total + count, 0)}개</td>
                      <td><div className={styles.actions}>
                        <Link className={styles.secondary} to={`/instructor/results/${encodeURIComponent(learner.id)}`} aria-label={`${learner.name} 님 결과 보기`}>결과 보기</Link>
                        <button className={styles.secondary} aria-label={`${learner.name} 님 PIN 재지정`} onClick={(event) => openDialog({ kind: 'reset', learner }, event.currentTarget)}>PIN 재지정</button>
                        <button className={styles.secondary} aria-label={`${learner.name} 님 연결 해제`} onClick={(event) => openDialog({ kind: 'unlink', learner }, event.currentTarget)}>연결 해제</button>
                      </div></td>
                    </tr>
                  ))}</tbody>
                </table>
              </div>
            )}
          </section>
        </>
      )}

      {action && (
        <LearnerDialog
          key={action.kind} action={action} close={closeDialog}
          onRegistered={(learner) => { refresh(); setAction({ kind: 'registered', learner }) }}
          onComplete={(message) => { setNotice(message); refresh(); closeDialog() }}
        />
      )}
    </>
  )
}
