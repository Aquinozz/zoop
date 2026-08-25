import type { ReactNode } from 'react'
import { useHover } from './useHover'
import { colors, radius } from '../../theme/tokens'

interface CategoryChipProps {
  icon: ReactNode
  label: string
  active?: boolean
  onClick?: () => void
}

export function CategoryChip({ icon, label, active = false, onClick }: CategoryChipProps) {
  const { hovered, ...hoverProps } = useHover()
  return (
    <button
      type="button"
      onClick={onClick}
      aria-pressed={active}
      {...hoverProps}
      style={{
        display: 'inline-flex',
        alignItems: 'center',
        gap: 8,
        padding: '8px 14px 8px 10px',
        borderRadius: radius.lg,
        border: `1px solid ${active ? colors.brand[600] : hovered ? colors.gray[300] : colors.border}`,
        backgroundColor: active ? colors.brand[50] : colors.white,
        color: active ? colors.brand[700] : colors.gray[600],
        fontSize: 13,
        fontWeight: active ? 700 : 500,
        cursor: 'pointer',
        fontFamily: 'inherit',
        whiteSpace: 'nowrap',
        transition: 'border-color 0.15s ease, background-color 0.15s ease',
      }}
    >
      <span
        style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          width: 26,
          height: 26,
          borderRadius: '50%',
          backgroundColor: active ? colors.brand[100] : colors.gray[100],
          color: active ? colors.brand[700] : colors.gray[500],
        }}
      >
        {icon}
      </span>
      {label}
    </button>
  )
}
