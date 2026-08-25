import { Star } from 'lucide-react'
import { colors } from '../../theme/tokens'

export function RatingPill({ value, size = 'sm' }: { value?: number | null; size?: 'sm' | 'md' }) {
  const has = value != null && value > 0
  return (
    <span
      style={{
        display: 'inline-flex',
        alignItems: 'center',
        gap: 4,
        backgroundColor: has ? colors.brand[900] : colors.gray[200],
        color: has ? colors.white : colors.gray[500],
        borderRadius: 6,
        padding: size === 'md' ? '4px 8px' : '2px 6px',
        fontSize: size === 'md' ? 13 : 12,
        fontWeight: 700,
        lineHeight: 1.3,
        whiteSpace: 'nowrap',
      }}
    >
      <Star size={size === 'md' ? 13 : 11} fill="currentColor" />
      {has ? value.toFixed(1).replace('.', ',') : '—'}
    </span>
  )
}
