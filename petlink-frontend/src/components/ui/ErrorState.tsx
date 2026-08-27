import type { ReactNode } from 'react'
import { RefreshCw, AlertCircle, WifiOff, Server, Lock } from 'lucide-react'
import { colors, fontWeight } from '../../theme/tokens'
import { Card } from './Card'
import { Button } from './Button'

export interface ErrorStateProps {
  title?: string
  message?: string
  variant?: 'network' | 'permission' | 'notfound' | 'server' | 'validation' | 'generic'
  action?: ReactNode
  onRetry?: () => void
  retryLabel?: string
}

const variantConfig = {
  network: { icon: WifiOff, color: colors.accent, defaultTitle: 'Sem conexão', defaultMessage: 'Verifique sua internet e tente novamente.' },
  permission: { icon: Lock, color: colors.danger[600], defaultTitle: 'Acesso negado', defaultMessage: 'Você não tem permissão para acessar este recurso.' },
  notfound: { icon: AlertCircle, color: colors.gray[500], defaultTitle: 'Não encontrado', defaultMessage: 'O recurso solicitado não existe.' },
  server: { icon: Server, color: colors.danger[600], defaultTitle: 'Erro no servidor', defaultMessage: 'Algo deu errado. Tente novamente mais tarde.' },
  validation: { icon: AlertCircle, color: colors.accent, defaultTitle: 'Dados inválidos', defaultMessage: 'Verifique os campos e tente novamente.' },
  generic: { icon: AlertCircle, color: colors.gray[500], defaultTitle: 'Erro', defaultMessage: 'Ocorreu um erro inesperado.' },
}

export function ErrorState({ title, message, variant = 'generic', action, onRetry, retryLabel = 'Tentar novamente' }: ErrorStateProps) {
  const config = variantConfig[variant]

  return (
    <Card style={{ textAlign: 'center', padding: '56px 24px', borderColor: config.color }}>
      <div
        style={{
          width: 66,
          height: 66,
          margin: '0 auto 16px',
          borderRadius: '50%',
          backgroundColor: `${config.color}15`,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          color: config.color,
        }}
      >
        <config.icon size={28} />
      </div>
      <p style={{ fontSize: 16, fontWeight: fontWeight.semibold, color: colors.gray[700] }}>
        {title || config.defaultTitle}
      </p>
      <p style={{ fontSize: 14, color: colors.gray[400], marginTop: 6 }}>
        {message || config.defaultMessage}
      </p>
      {(onRetry || action) && (
        <div style={{ marginTop: 20, display: 'flex', justifyContent: 'center', gap: 8 }}>
          {onRetry && (
            <Button onClick={onRetry} variant="primary">
              <RefreshCw size={14} /> {retryLabel}
            </Button>
          )}
          {action}
        </div>
      )}
    </Card>
  )
}