import { Link, useLocation } from 'react-router-dom'
import { Calendar, LayoutDashboard, PawPrint, Search, Settings } from 'lucide-react'
import { colors, fontWeight } from '../../theme/tokens'

const itensTutor = [
  { to: '/tutor/dashboard', label: 'Início', icon: LayoutDashboard },
  { to: '/tutor/prestadores', label: 'Buscar', icon: Search },
  { to: '/tutor/agendamentos', label: 'Agendas', icon: Calendar },
  { to: '/tutor/pets', label: 'Pets', icon: PawPrint },
]

const itensPrestador = [
  { to: '/prestador/dashboard', label: 'Início', icon: LayoutDashboard },
  { to: '/prestador/agendamentos', label: 'Agendas', icon: Calendar },
  { to: '/prestador/perfil', label: 'Perfil', icon: Settings },
]

export default function BottomNav() {
  const { pathname } = useLocation()
  const items = pathname.startsWith('/prestador') ? itensPrestador : itensTutor

  return (
    <nav
      aria-label="Navegação principal"
      style={{
        position: 'fixed',
        left: 0,
        right: 0,
        bottom: 0,
        zIndex: 100,
        backgroundColor: colors.white,
        borderTop: `1px solid ${colors.border}`,
        display: 'flex',
        paddingBottom: 'env(safe-area-inset-bottom)',
      }}
    >
      {items.map(({ to, label, icon: Icon }) => {
        const active = pathname === to || pathname.startsWith(`${to}/`)
        return (
          <Link
            key={to}
            to={to}
            aria-current={active ? 'page' : undefined}
            style={{
              flex: 1,
              display: 'flex',
              flexDirection: 'column',
              alignItems: 'center',
              gap: 3,
              padding: '9px 0 7px',
              textDecoration: 'none',
              color: active ? colors.brand[700] : colors.gray[400],
            }}
          >
            <Icon size={21} strokeWidth={active ? 2.2 : 1.8} />
            <span style={{ fontSize: 10.5, fontWeight: active ? fontWeight.bold : fontWeight.medium }}>{label}</span>
          </Link>
        )
      })}
    </nav>
  )
}