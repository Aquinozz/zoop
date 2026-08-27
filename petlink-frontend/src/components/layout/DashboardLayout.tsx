import { useState } from 'react'
import { useLocation } from 'react-router-dom'
import Sidebar from './Sidebar'
import Topbar from './Topbar'
import BottomNav from './BottomNav'
import { colors } from '../../theme/tokens'
import { useIsTablet } from '../../hooks/useMediaQuery'

export default function DashboardLayout({ children }: { children: React.ReactNode }) {
  const isTablet = useIsTablet()
  const [sidebarOpen, setSidebarOpen] = useState(false)
  const { pathname } = useLocation()
  const ehMobileApp = isTablet && (pathname.startsWith('/tutor') || pathname.startsWith('/prestador'))

  // Mobile/tablet: navegação por bottom tabs, sem sidebar nem hamburger (padrão marketplace)
  if (ehMobileApp) {
    return (
      <div style={{ minHeight: '100vh', backgroundColor: colors.bg }}>
        <Topbar />
        <main style={{ padding: '20px 16px 84px' }}>
          <div style={{ maxWidth: 1080, margin: '0 auto' }}>{children}</div>
        </main>
        <BottomNav />
      </div>
    )
  }

  return (
    <div style={{ display: 'flex', minHeight: '100vh', backgroundColor: colors.bg }}>
      <Sidebar open={sidebarOpen} onClose={() => setSidebarOpen(false)} />
      <div style={{ flex: 1, display: 'flex', flexDirection: 'column', minWidth: 0 }}>
        <Topbar onMenuClick={isTablet ? () => setSidebarOpen(o => !o) : undefined} />
        <main style={{ flex: 1, overflowY: 'auto', padding: isTablet ? '20px 16px' : '32px 40px' }}>
          <div style={{ maxWidth: 1080, margin: '0 auto' }}>{children}</div>
        </main>
      </div>
    </div>
  )
}
