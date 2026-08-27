import { Component, type ErrorInfo, type ReactNode } from 'react'
import { colors, radius } from '../theme/tokens'

interface Props {
  children: ReactNode
  fallback?: ReactNode
}

interface State {
  hasError: boolean
  error: Error | null
}

export class ErrorBoundary extends Component<Props, State> {
  constructor(props: Props) {
    super(props)
    this.state = { hasError: false, error: null }
  }

  static getDerivedStateFromError(error: Error): State {
    return { hasError: true, error }
  }

  componentDidCatch(error: Error, errorInfo: ErrorInfo) {
    console.error('[ErrorBoundary]', error, errorInfo)
  }

  render() {
    if (this.state.hasError) {
      if (this.props.fallback) return this.props.fallback
      return (
        <div style={{
          minHeight: '100vh',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          backgroundColor: colors.bg,
          padding: 24,
        }}>
          <div style={{
            maxWidth: 420,
            textAlign: 'center',
            backgroundColor: colors.white,
            borderRadius: radius.lg,
            border: `1px solid ${colors.border}`,
            padding: '40px 32px',
          }}>
            <p style={{ fontSize: 40, marginBottom: 16 }}>🐾</p>
            <h2 style={{ fontSize: 20, fontWeight: 700, color: colors.gray[900], marginBottom: 8 }}>
              Algo deu errado
            </h2>
            <p style={{ fontSize: 14, color: colors.gray[500], marginBottom: 24 }}>
              Ocorreu um erro inesperado. Tente recarregar a página.
            </p>
            <button
              onClick={() => window.location.reload()}
              style={{
                padding: '10px 24px',
                backgroundColor: colors.brand[600],
                color: colors.white,
                border: 'none',
                borderRadius: radius.md,
                fontSize: 14,
                fontWeight: 600,
                cursor: 'pointer',
              }}
            >
              Recarregar página
            </button>
          </div>
        </div>
      )
    }

    return this.props.children
  }
}