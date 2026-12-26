import { Link, Navigate } from 'react-router'
import { useAppSelector } from '@/app/hooks'
import { pendingInvitation, clearInvitation } from '@/features/invitation'

export default function InvitationPage() {
  const status = useAppSelector((state) => state.session)
  if (!pendingInvitation()) return <p className="p-6">Reopen your original invitation link.</p>
  if (status === 'restoring') return <p role="status">Checking your session…</p>
  if (status !== 'active') return <Navigate to="/login" replace />
  // The workspace/project module will provide explicit acceptance here. Never consume on navigation.
  return (
    <main className="mx-auto max-w-md space-y-4 p-6">
      <h1 className="text-page-heading">Invitation pending</h1>
      <p>
        You’re signed in. Invitation acceptance isn’t available yet. Keep the original link for
        later.
      </p>
      <Link to="/profile" className="underline" onClick={clearInvitation}>
        Continue to profile
      </Link>
    </main>
  )
}
