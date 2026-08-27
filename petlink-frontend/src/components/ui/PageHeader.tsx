import type { ReactNode } from 'react'
import { colors, fontSize, fontWeight, lineHeight } from '../../theme/tokens'

interface PageHeaderProps {
  title: ReactNode
  subtitle?: string
  actions?: ReactNode
}

export function PageHeader({ title, subtitle, actions }: PageHeaderProps) {
  return (
    <div style={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between', gap: 16, marginBottom: 28, flexWrap: 'wrap' }}>
      <div>
        <h1 style={{ fontSize: fontSize['2xl'], fontWeight: fontWeight.display, color: colors.gray[900], lineHeight: lineHeight.tight }}>{title}</h1>
        {subtitle && <p style={{ color: colors.gray[500], fontSize: fontSize.base, marginTop: 4, lineHeight: lineHeight.normal }}>{subtitle}</p>}
      </div>
      {actions && <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>{actions}</div>}
    </div>
  )
}
