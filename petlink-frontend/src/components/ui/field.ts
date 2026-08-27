import type { CSSProperties } from 'react'
import { colors, radius } from '../../theme/tokens'

export function fieldControl(focused: boolean, hasError: boolean = false): CSSProperties {
  return {
    width: '100%',
    padding: '10px 12px',
    borderRadius: radius.md,
    border: `1px solid ${hasError ? colors.danger[600] : focused ? colors.brand[600] : colors.gray[300]}`,
    fontSize: 14,
    color: colors.gray[900],
    outline: 'none',
    boxSizing: 'border-box',
    fontFamily: 'inherit',
    transition: 'border-color 0.15s ease, box-shadow 0.15s ease',
    backgroundColor: colors.white,
    boxShadow: focused ? `0 0 0 3px ${colors.brand[100]}` : 'none',
  }
}

export function fieldLabel(_required: boolean = false): CSSProperties {
  return {
    display: 'block',
    fontSize: 13,
    fontWeight: 600,
    color: colors.gray[700],
    marginBottom: 6,
  }
}

export function fieldError(): CSSProperties {
  return {
    fontSize: 12,
    color: colors.danger[600],
    marginTop: 6,
    display: 'flex',
    alignItems: 'center',
    gap: 4,
  }
}
