import { useState } from 'react'
import { Eye, EyeOff } from 'lucide-react'
import { Input } from '../ui/Input'
import { colors } from '../../theme/tokens'

interface AuthFieldProps {
  icon: React.ReactNode
  type?: 'text' | 'email' | 'password'
  placeholder: string
  value: string
  onChange: (v: string) => void
  onBlur?: () => void
  autoComplete?: string
  error?: string
  label?: string
}

export function AuthField({ icon, type = 'text', placeholder, value, onChange, autoComplete, error, label = placeholder }: AuthFieldProps) {
  const [focused, setFocused] = useState(false)
  const [reveal, setReveal] = useState(false)
  const isPassword = type === 'password'

  return (
    <Input
      label={label}
      type={isPassword && reveal ? 'text' : type}
      placeholder={placeholder}
      value={value}
      onChange={e => onChange(e.target.value)}
      onFocus={() => setFocused(true)}
      onBlur={() => setFocused(false)}
      autoComplete={autoComplete}
      error={error}
      style={{
        height: 46,
        fontSize: 14,
      }}
      startIcon={icon}
      endIcon={isPassword && (
        <button
          type="button"
          aria-label={reveal ? 'Ocultar senha' : 'Mostrar senha'}
          onClick={() => setReveal(r => !r)}
          style={{
            background: 'none',
            border: 'none',
            padding: 0,
            cursor: 'pointer',
            color: focused ? colors.brand[600] : colors.gray[400],
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
          }}
        >
          {reveal ? <EyeOff size={18} /> : <Eye size={18} />}
        </button>
      )}
    />
  )
}