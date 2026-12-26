import { Suspense, useState } from 'react'
import { NavLink, Outlet, useNavigate } from 'react-router'
import { CircleUserRound, ChevronDown, LogOut, User } from 'lucide-react'
import { logout } from '@/api/session'
import { Button } from '@/components/ui/button'
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import { cn } from '@/lib/utils'
import { useAppSelector } from '@/app/hooks'

const navigation = [
  { to: '/', label: 'Home', end: true },
  { to: '/foundation', label: 'UI Foundation', end: false },
]

function AccountMenu() {
  const navigate = useNavigate()
  const [busy, setBusy] = useState(false)
  const [failed, setFailed] = useState(false)
  async function signOut() {
    setBusy(true)
    setFailed(false)
    try {
      await logout()
      void navigate('/login', { replace: true })
    } catch {
      setBusy(false)
      setFailed(true)
    }
  }
  return (
    <>
      <DropdownMenu>
        <DropdownMenuTrigger asChild>
          <Button variant="outline" className="min-h-11" disabled={busy}>
            <CircleUserRound />
            {busy ? 'Signing out…' : 'Account'}
            <ChevronDown />
          </Button>
        </DropdownMenuTrigger>
        <DropdownMenuContent align="end" className="min-w-44">
          <DropdownMenuItem asChild className="min-h-11">
            <NavLink to="/profile">
              <User />
              Profile
            </NavLink>
          </DropdownMenuItem>
          <DropdownMenuItem className="min-h-11" onSelect={() => void signOut()}>
            <LogOut />
            Sign out
          </DropdownMenuItem>
        </DropdownMenuContent>
      </DropdownMenu>
      {failed && (
        <p role="alert" className="self-center text-sm text-destructive">
          Couldn’t sign out. Please try again.
        </p>
      )}
    </>
  )
}

export default function RootLayout() {
  const status = useAppSelector((state) => state.session)
  return (
    <div className="min-h-screen bg-background text-foreground">
      <header className="border-b bg-card">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-4 px-4 py-3 sm:px-8">
          <NavLink to="/" className="text-section-heading text-primary">
            Planova
          </NavLink>

          <nav aria-label="Main navigation" className="flex flex-wrap gap-2">
            {(status === 'active'
              ? [
                  navigation[0],
                  { to: '/workspaces', label: 'Workspaces', end: false },
                  navigation[1],
                ]
              : navigation
            ).map(({ to, label, end }) => (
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
            {status === 'active' ? (
              <AccountMenu />
            ) : status === 'restoring' ? (
              <span role="status" className="inline-flex min-h-11 items-center px-3 text-sm">
                Restoring session…
              </span>
            ) : (
              <>
                <NavLink
                  className="inline-flex min-h-11 items-center px-3 text-label text-primary"
                  to="/login"
                >
                  Sign in
                </NavLink>
                <NavLink
                  className="inline-flex min-h-11 items-center rounded-md bg-primary px-4 text-label text-primary-foreground"
                  to="/register"
                >
                  Create account
                </NavLink>
              </>
            )}
          </nav>
        </div>
      </header>
      {status === 'expired' && (
        <p role="alert" className="mx-auto max-w-6xl px-4 pt-4">
          Your session ended.{' '}
          <NavLink className="underline" to="/login">
            Sign in again
          </NavLink>
          .
        </p>
      )}

      <Suspense fallback={<p role="status">Loading page…</p>}>
        <Outlet />
      </Suspense>
    </div>
  )
}
