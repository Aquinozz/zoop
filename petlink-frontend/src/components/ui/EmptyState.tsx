import type { CSSProperties, ReactNode } from 'react'
import { PawPrint, Search, Calendar, Building2, MessageCircle } from 'lucide-react'
import { colors, fontWeight } from '../../theme/tokens'
import { Card } from './Card'

interface EmptyStateProps {
  icon?: ReactNode
  title?: string
  description?: string
  children?: ReactNode
  variant?: 'default' | 'search' | 'pets' | 'appointments' | 'providers' | 'reviews'
}

const paw = (style: CSSProperties): CSSProperties => ({ position: 'absolute', color: colors.brand[100], pointerEvents: 'none', ...style })

const variantDefaults = {
  default: { icon: PawPrint, title: 'Nada por aqui', description: 'Não há itens para exibir.' },
  search: { icon: Search, title: 'Nenhum resultado', description: 'Tente outro termo de busca ou limpe os filtros.' },
  pets: { icon: PawPrint, title: 'Cadastre seu primeiro pet', description: 'Adicione nome, espécie e raça para facilitar os agendamentos.' },
  appointments: { icon: Calendar, title: 'Nenhum agendamento', description: 'Crie um novo agendamento para acompanhar aqui.' },
  providers: { icon: Building2, title: 'Nenhum prestador', description: 'Não há prestadores cadastrados com esses filtros.' },
  reviews: { icon: MessageCircle, title: 'Nenhuma avaliação', description: 'Quando houver avaliações, elas aparecerão aqui.' },
}

export function EmptyState({ icon, title, description, children, variant = 'default' }: EmptyStateProps) {
  const defaults = variantDefaults[variant]
  const finalIcon = icon || defaults.icon
  const finalTitle = title || defaults.title
  const finalDescription = description || defaults.description

  const renderIcon = (IconComponent: any) => {
    if (typeof IconComponent === 'function') {
      return <IconComponent size={26} />
    }
    return IconComponent
  }

  return (
    <Card style={{ textAlign: 'center', padding: '56px 24px', position: 'relative', overflow: 'hidden' }}>
      <PawPrint size={46} style={paw({ top: 16, left: 26, transform: 'rotate(-24deg)' })} />
      <PawPrint size={28} style={paw({ top: 56, left: 68, transform: 'rotate(14deg)', color: colors.brand[50] })} />
      <PawPrint size={40} style={paw({ bottom: -8, right: 22, transform: 'rotate(18deg)' })} />
      {finalIcon && (
        <div
          style={{
            width: 66,
            height: 66,
            margin: '0 auto 16px',
            borderRadius: '50%',
            border: `1.5px dashed ${colors.brand[300]}`,
            padding: 6,
          }}
        >
          <div
            style={{
              width: '100%',
              height: '100%',
              borderRadius: '50%',
              backgroundColor: colors.brand[50],
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              color: colors.brand[600],
            }}
          >
            {renderIcon(finalIcon)}
          </div>
        </div>
      )}
      <p style={{ fontSize: 16, fontWeight: fontWeight.semibold, color: colors.gray[700] }}>{finalTitle}</p>
      {finalDescription && <p style={{ fontSize: 14, color: colors.gray[400], marginTop: 6 }}>{finalDescription}</p>}
      {children && <div style={{ marginTop: 20, display: 'flex', justifyContent: 'center' }}>{children}</div>}
    </Card>
  )
}
