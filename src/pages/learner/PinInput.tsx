import { useRef, type ClipboardEvent, type KeyboardEvent } from 'react'
import { PIN_LENGTH } from '../../lib/auth'
import styles from './PinInput.module.css'

type PinInputProps = {
  value: string
  onChange: (value: string) => void
  disabled?: boolean
  labelledBy: string
}

/** 숫자 4칸 PIN 입력. 입력하면 다음 칸으로 넘어가고, 지우면 앞 칸으로 돌아간다. */
export default function PinInput({ value, onChange, disabled, labelledBy }: PinInputProps) {
  const refs = useRef<Array<HTMLInputElement | null>>([])
  const digits = Array.from({ length: PIN_LENGTH }, (_, i) => value[i] ?? '')

  const focusAt = (index: number) => refs.current[index]?.focus()

  const handleInput = (index: number, raw: string) => {
    const entered = raw.replace(/\D/g, '')
    if (!entered) return
    const next = digits.slice()
    // 여러 글자가 한 번에 들어오면(자동 완성 등) 뒤 칸까지 채운다
    entered
      .slice(0, PIN_LENGTH - index)
      .split('')
      .forEach((d, i) => {
        next[index + i] = d
      })
    onChange(next.join('').slice(0, PIN_LENGTH))
    focusAt(Math.min(index + entered.length, PIN_LENGTH - 1))
  }

  const handleKeyDown = (index: number, e: KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Backspace') {
      e.preventDefault()
      const next = digits.slice()
      if (next[index]) {
        next[index] = ''
        onChange(next.join(''))
      } else if (index > 0) {
        next[index - 1] = ''
        onChange(next.join(''))
        focusAt(index - 1)
      }
    } else if (e.key === 'ArrowLeft' && index > 0) {
      focusAt(index - 1)
    } else if (e.key === 'ArrowRight' && index < PIN_LENGTH - 1) {
      focusAt(index + 1)
    }
  }

  const handlePaste = (e: ClipboardEvent<HTMLInputElement>) => {
    const pasted = e.clipboardData.getData('text').replace(/\D/g, '').slice(0, PIN_LENGTH)
    if (!pasted) return
    e.preventDefault()
    onChange(pasted)
    focusAt(Math.min(pasted.length, PIN_LENGTH - 1))
  }

  return (
    <div className={styles.row} role="group" aria-labelledby={labelledBy}>
      {digits.map((digit, i) => (
        <input
          key={i}
          ref={(el) => {
            refs.current[i] = el
          }}
          className={styles.box}
          type="password"
          inputMode="numeric"
          autoComplete="off"
          maxLength={1}
          value={digit}
          disabled={disabled}
          aria-label={`PIN ${i + 1}번째 자리`}
          onChange={(e) => handleInput(i, e.target.value)}
          onKeyDown={(e) => handleKeyDown(i, e)}
          onPaste={handlePaste}
          onFocus={(e) => e.target.select()}
        />
      ))}
    </div>
  )
}
