import type { ReactNode } from 'react'

export function HScroll({ children, gap = 12 }: { children: ReactNode; gap?: number }) {
  return (
    <div className="hscroll" style={{ display: 'flex', gap, overflowX: 'auto', paddingBottom: 4 }}>
      {children}
    </div>
  )
}
