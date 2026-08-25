import { Search } from 'lucide-react'
import { colors, radius, shadow } from '../../theme/tokens'
import { useHover } from './useHover'

interface SearchBarProps {
  value?: string
  placeholder?: string
  onFocus?: () => void
  onChange?: (v: string) => void
  onSubmit?: () => void
}

export function SearchBar({ value, placeholder = 'Buscar prestadores, serviços...', onFocus, onChange, onSubmit }: SearchBarProps) {
  const { hovered, ...hoverProps } = useHover()
  const interactive = Boolean(onChange)
  return (
    <form
      onSubmit={e => {
        e.preventDefault()
        onSubmit?.()
      }}
      {...hoverProps}
      style={{
        display: 'flex',
        alignItems: 'center',
        gap: 10,
        padding: '0 16px',
        height: 48,
        backgroundColor: colors.white,
        border: `1px solid ${hovered && interactive ? colors.brand[400] : colors.border}`,
        boxShadow: hovered && interactive ? shadow.md : shadow.sm,
        borderRadius: radius.xl,
        transition: 'border-color 0.15s ease, box-shadow 0.15s ease',
      }}
    >
      <Search size={18} color={colors.gray[400]} />
      <input
        value={value ?? ''}
        onChange={e => onChange?.(e.target.value)}
        onFocus={onFocus}
        placeholder={placeholder}
        aria-label="Buscar"
        readOnly={!interactive}
        style={{
          flex: 1,
          border: 'none',
          outline: 'none',
          backgroundColor: 'transparent',
          fontSize: 14.5,
          color: colors.gray[900],
          fontFamily: 'inherit',
        }}
      />
    </form>
  )
}
