import { Suspense } from 'react'
import { NavLink, Outlet } from 'react-router'
import { cn } from '@/lib/utils'

const navigation = [
  { to: '/', label: 'Home', end: true },
  { to: '/foundation', label: 'UI Foundation', end: false },
]

export default function RootLayout() {
  return (
    <div className="min-h-screen bg-background text-foreground">
      <header className="border-b bg-card">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-4 px-4 py-3 sm:px-8">
          <NavLink to="/" className="text-section-heading text-primary">
            Planova
          </NavLink>

          <nav aria-label="Main navigation" className="flex flex-wrap gap-2">
            {navigation.map(({ to, label, end }) => (
              <NavLink
                key={to}
                to={to}
                end={end}
                className={({ isActive }) =>
                  cn(
                    'inline-flex min-h-11 items-center rounded-md px-4 text-label transition-colors',
                    'focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring',
                    isActive
                      ? 'bg-primary text-primary-foreground'
                      : 'text-muted-foreground hover:bg-accent hover:text-accent-foreground',
                  )
                }
              >
                {label}
              </NavLink>
            ))}
          </nav>
        </div>
      </header>

      <Suspense fallback={<p role="status">Loading page…</p>}>
        <Outlet />
      </Suspense>
    </div>
  )
}
