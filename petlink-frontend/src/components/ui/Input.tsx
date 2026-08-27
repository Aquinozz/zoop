import { useState, type InputHTMLAttributes, type TextareaHTMLAttributes, type ReactNode } from 'react'
import { colors } from '../../theme/tokens'
import { fieldControl, fieldLabel, fieldError } from './field'

interface InputProps extends InputHTMLAttributes<HTMLInputElement> {
  label?: string
  error?: string
  hint?: string
  noMargin?: boolean
  required?: boolean
  startIcon?: ReactNode
  endIcon?: ReactNode
}

export function Input({ label, error, hint, noMargin, style, onFocus, onBlur, required, 'aria-describedby': ariaDescribedBy, startIcon, endIcon, ...rest }: InputProps) {
  const [focused, setFocused] = useState(false)
  const errorId = error ? `${rest.id}-error` : undefined
  
  return (
    <div style={{ marginBottom: noMargin ? 0 : 16 }}>
      {label && (
        <label htmlFor={rest.id} style={fieldLabel(required)}>
          {label} {required && <span style={{ color: colors.danger[600] }}>*</span>}
        </label>
      )}
      <div style={{ position: 'relative', display: 'flex', alignItems: 'center' }}>
        {startIcon && (
          <div style={{
            position: 'absolute',
            left: 12,
            color: focused ? colors.brand[600] : colors.gray[400],
            display: 'flex',
            pointerEvents: 'none',
          }}>
            {startIcon}
          </div>
        )}
        <input
          {...rest}
          onFocus={(e) => { setFocused(true); onFocus?.(e) }}
          onBlur={(e) => { setFocused(false); onBlur?.(e) }}
          aria-invalid={error ? 'true' : 'false'}
          aria-describedby={ariaDescribedBy || errorId}
          style={{
            ...fieldControl(focused, !!error),
            ...style,
            paddingLeft: startIcon ? 40 : undefined,
            paddingRight: endIcon ? 44 : undefined,
          }}
        />
        {endIcon && (
          <div style={{
            position: 'absolute',
            right: 12,
            color: focused ? colors.brand[600] : colors.gray[400],
            display: 'flex',
            pointerEvents: 'none',
          }}>
            {endIcon}
          </div>
        )}
      </div>
      {hint && !error && <p style={{ fontSize: 12, color: colors.gray[400], marginTop: 6 }}>{hint}</p>}
      {error && <p id={errorId} style={fieldError()} aria-live="polite">{error}</p>}
    </div>
  )
}

interface TextareaProps extends TextareaHTMLAttributes<HTMLTextAreaElement> {
  label?: string
  error?: string
  noMargin?: boolean
  required?: boolean
}

export function Textarea({ label, error, noMargin, style, onFocus, onBlur, required, 'aria-describedby': ariaDescribedBy, ...rest }: TextareaProps) {
  const [focused, setFocused] = useState(false)
  const errorId = error ? `${rest.id}-error` : undefined
  return (
    <div style={{ marginBottom: noMargin ? 0 : 16 }}>
      {label && (
        <label htmlFor={rest.id} style={fieldLabel(required)}>
          {label} {required && <span style={{ color: colors.danger[600] }}>*</span>}
        </label>
      )}
      <textarea
        {...rest}
        onFocus={(e) => { setFocused(true); onFocus?.(e) }}
        onBlur={(e) => { setFocused(false); onBlur?.(e) }}
        aria-invalid={error ? 'true' : 'false'}
        aria-describedby={ariaDescribedBy || errorId}
        style={{ ...fieldControl(focused, !!error), resize: 'vertical', ...style }}
      />
      {error && <p id={errorId} style={fieldError()} aria-live="polite">{error}</p>}
    </div>
  )
}

interface SelectProps extends React.SelectHTMLAttributes<HTMLSelectElement> {
  label?: string
  children: ReactNode
  noMargin?: boolean
  required?: boolean
}

export function Select({ label, children, noMargin, style, onFocus, onBlur, required, 'aria-describedby': ariaDescribedBy, ...rest }: SelectProps) {
  const [focused, setFocused] = useState(false)
  const error = rest['aria-invalid'] === 'true' || (rest as any).error
  const errorId = error ? `${rest.id}-error` : undefined
  return (
    <div style={{ marginBottom: noMargin ? 0 : 16 }}>
      {label && (
        <label htmlFor={rest.id} style={fieldLabel(required)}>
          {label} {required && <span style={{ color: colors.danger[600] }}>*</span>}
        </label>
      )}
      <select
        {...rest}
        onFocus={(e) => { setFocused(true); onFocus?.(e) }}
        onBlur={(e) => { setFocused(false); onBlur?.(e) }}
        aria-invalid={error ? 'true' : 'false'}
        aria-describedby={ariaDescribedBy || errorId}
        style={{ ...fieldControl(focused, !!error), ...style }}
      >
        {children}
      </select>
      {error && <p id={errorId} style={fieldError()} aria-live="polite">{error}</p>}
    </div>
  )
}
