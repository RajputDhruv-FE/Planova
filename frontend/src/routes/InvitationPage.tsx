import { Link, useNavigate } from 'react-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { useAppSelector } from '@/app/hooks'
import { queryKeys } from '@/app/queryKeys'
import { pendingInvitation, clearInvitation } from '@/features/invitation'
import { previewInvite, acceptInvitation } from '@/api/invitations'
import { Button } from '@/components/ui/button'

export default function InvitationPage() {
  const status = useAppSelector((state) => state.session)
  const navigate = useNavigate()
  const client = useQueryClient()
  const present = !!pendingInvitation()
  const preview = useQuery({
    queryKey: ['invitation-preview'],
    queryFn: ({ signal }) => previewInvite(signal),
    enabled: present,
    gcTime: 0,
    retry: false,
    refetchOnWindowFocus: false,
  })
  const join = useMutation({
    mutationFn: acceptInvitation,
    retry: false,
    onSuccess: ({ workspaceId, projectId }) => {
      clearInvitation()
      void client.invalidateQueries({ queryKey: queryKeys.workspaces })
      toast.success(projectId ? 'Project joined.' : 'Workspace joined.')
      void navigate(projectId ? '/p/' + projectId : '/w/' + workspaceId + '/members', {
        replace: true,
      })
    },
  })
  if (!present) return <p className="p-6">Reopen your original invitation link.</p>
  return (
    <main className="mx-auto max-w-md px-4 py-12">
      <section className="space-y-5 rounded-xl border bg-card p-6 shadow-sm">
        <h1 className="text-page-heading">Invitation pending</h1>
        {preview.isPending ? (
          <p role="status">Checking invitation...</p>
        ) : preview.error ? (
          <>
            <p role="alert">{preview.error.message}</p>
            <Button disabled={preview.isFetching} onClick={() => void preview.refetch()}>
              Check again
            </Button>
          </>
        ) : (
          <>
            <h2 className="text-section-heading break-words">
              {preview.data.projectName ?? preview.data.workspaceName}
            </h2>
            {preview.data.projectName && (
              <p className="break-words">
                This project belongs to {preview.data.workspaceName}. Accepting also adds you to
                that workspace if you haven’t joined it yet.
              </p>
            )}
            <p>
              Join as{' '}
              {preview.data.role === 'ADMIN'
                ? 'an admin'
                : preview.data.role === 'MANAGER'
                  ? 'a project manager'
                  : 'a member'}
            </p>
            <p className="text-sm text-muted-foreground">
              Expires {new Date(preview.data.expiresAt).toLocaleString()}
            </p>
            {status === 'restoring' ? (
              <p role="status">Checking your session...</p>
            ) : status === 'active' ? (
              <>
                {join.error && <p role="alert">{join.error.message}</p>}
                <Button className="w-full" disabled={join.isPending} onClick={() => join.mutate()}>
                  {join.isPending ? 'Joining...' : 'Accept invitation'}
                </Button>
              </>
            ) : (
              <>
                <p>Use the email address that received this invitation.</p>
                <div className="flex flex-wrap gap-3">
                  <Button asChild>
                    <Link to="/login">Sign in</Link>
                  </Button>
                  <Button asChild variant="outline">
                    <Link to="/register">Create account</Link>
                  </Button>
                </div>
              </>
            )}
          </>
        )}
        {!join.isPending && (
          <Link
            className="block text-sm underline"
            to={status === 'active' ? '/workspaces' : '/login'}
            onClick={clearInvitation}
          >
            Dismiss invitation
          </Link>
        )}
      </section>
    </main>
  )
}
