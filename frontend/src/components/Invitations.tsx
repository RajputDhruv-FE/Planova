import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { queryKeys } from '@/app/queryKeys'
import { registration } from '@/api/registration'
import { listInvites, changeInvite, type Action, type Scope } from '@/api/invitations'
import { Pager } from './Pager'
import { Button } from './ui/button'
import { Label } from './ui/label'
import { Input } from './ui/input'
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogFooter } from './ui/dialog'

const titles = { send: 'Invite member', resend: 'Resend invitation', revoke: 'Revoke invitation' }
const delivery = { SENT: 'Sent', FAILED: 'Delivery failed', PENDING: 'Sending' }

export default function Invitations({ id, scope = 'workspaces' }: { id: string; scope?: Scope }) {
  const project = scope === 'projects'
  const elevated = project ? 'MANAGER' : 'ADMIN'
  const [page, setPage] = useState(0)
  const [action, setAction] = useState<Action>()
  const client = useQueryClient()
  const key = [...queryKeys.workspaces, scope, id, 'invites']
  const list = useQuery({
    queryKey: [...key, page],
    staleTime: 0,
    queryFn: ({ signal }) => listInvites(scope, id, page, signal),
    retry: false,
  })
  const change = useMutation({
    mutationFn: (input: Action) => changeInvite(scope, id, input),
    retry: false,
    onSuccess: (result, input) => {
      setAction(undefined)
      if (input.kind === 'send' || (input.kind === 'revoke' && list.data?.items.length === 1))
        setPage(0)
      if (result?.deliveryStatus === 'FAILED')
        toast.error('Email delivery failed. Resend from pending invitations.')
      else
        toast.success(
          !result
            ? 'Invitation revoked.'
            : result.deliveryStatus === 'SENT'
              ? 'Invitation sent.'
              : 'Invitation created. Delivery is pending.',
        )
    },
    onSettled: (_, error, input) => {
      if (error && input.kind !== 'send') {
        setAction(undefined)
        toast.error(error.message)
      }
      return client.invalidateQueries({ queryKey: key })
    },
  })
  function open(input: Action) {
    change.reset()
    setAction(input)
  }
  const busy = change.isPending
  const data = list.data
  return (
    <section className="space-y-4 rounded-xl border bg-card p-5 shadow-sm sm:p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-section-heading">
          Pending invitations{data && ' (' + data.total + ')'}
        </h2>
        <div className="flex gap-2">
          <Button
            variant="outline"
            disabled={busy || list.isFetching}
            onClick={() => void list.refetch()}
          >
            Refresh
          </Button>
          <Button disabled={busy} onClick={() => open({ kind: 'send', email: '', role: 'MEMBER' })}>
            Invite member
          </Button>
        </div>
      </div>
      {!data && !list.error ? (
        <p role="status">Loading invitations...</p>
      ) : !data || list.error ? (
        <p role="alert">{list.error?.message}</p>
      ) : (
        <>
          {!data.items.length ? (
            <p className="text-sm text-muted-foreground">No pending invitations on this page.</p>
          ) : (
            <ul className="divide-y">
              {data.items.map((invite) => (
                <li
                  key={invite.id}
                  className="flex flex-wrap items-center justify-between gap-3 py-4"
                >
                  <div className="min-w-0">
                    <p className="font-medium break-all">{invite.email}</p>
                    <p className="text-sm text-muted-foreground">
                      {invite.role === 'ADMIN'
                        ? 'Admin'
                        : invite.role === 'MANAGER'
                          ? 'Manager'
                          : 'Member'}{' '}
                      &middot;{' '}
                      <span
                        className={invite.deliveryStatus === 'FAILED' ? 'text-destructive' : ''}
                      >
                        {delivery[invite.deliveryStatus]}
                      </span>{' '}
                      &middot; Expires {new Date(invite.expiresAt).toLocaleString()}
                    </p>
                  </div>
                  <div className="flex gap-2">
                    <Button
                      variant="outline"
                      disabled={busy}
                      onClick={() => open({ kind: 'resend', invite })}
                    >
                      Resend
                    </Button>
                    <Button
                      variant="outline"
                      disabled={busy}
                      onClick={() => open({ kind: 'revoke', invite })}
                    >
                      Revoke
                    </Button>
                  </div>
                </li>
              ))}
            </ul>
          )}
          <Pager data={data} onPage={setPage} />
        </>
      )}
      <Dialog
        open={!!action}
        onOpenChange={(v) => {
          if (!v && !busy) setAction(undefined)
        }}
      >
        {action && (
          <DialogContent>
            <DialogTitle>{titles[action.kind]}</DialogTitle>
            <DialogDescription className="break-words">
              {action.kind === 'send'
                ? 'Access starts when the recipient accepts. The link expires in seven days.'
                : action.kind === 'resend'
                  ? 'Send a new link to ' +
                    action.invite.email +
                    '? The previous link will stop working.'
                  : 'Disable the link sent to ' + action.invite.email + '?'}
            </DialogDescription>
            <form
              className="space-y-4"
              onSubmit={(e) => {
                e.preventDefault()
                if (busy) return
                if (action.kind === 'send') {
                  const email = registration.shape.email.safeParse(action.email)
                  if (!email.success) {
                    toast.error('Enter a valid email address.')
                    return
                  }
                  change.mutate({ ...action, email: email.data })
                } else change.mutate(action)
              }}
            >
              {action.kind === 'send' && (
                <>
                  <Label htmlFor="invite-email">Email address</Label>
                  <Input
                    id="invite-email"
                    type="email"
                    required
                    maxLength={254}
                    disabled={busy}
                    value={action.email}
                    onChange={(e) => setAction({ ...action, email: e.target.value })}
                  />
                  <Label htmlFor="invite-role">{project ? 'Project role' : 'Workspace role'}</Label>
                  <select
                    id="invite-role"
                    className="h-11 w-full rounded-md border bg-background px-3"
                    disabled={busy}
                    value={action.role}
                    onChange={(e) =>
                      setAction({
                        ...action,
                        role: e.target.value === elevated ? elevated : 'MEMBER',
                      })
                    }
                  >
                    <option value="MEMBER">Member</option>
                    <option value={elevated}>{project ? 'Manager' : 'Admin'}</option>
                  </select>
                  {action.role === 'MANAGER' && (
                    <p className="text-sm">
                      Managers can edit this project and manage its members and invitations.
                    </p>
                  )}
                  {action.role === 'ADMIN' && (
                    <p className="text-sm">
                      Admins can manage members, invitations and workspace settings.
                    </p>
                  )}
                </>
              )}
              {change.error && <p role="alert">{change.error.message}</p>}
              <DialogFooter>
                <Button
                  type="button"
                  variant="outline"
                  disabled={busy}
                  onClick={() => setAction(undefined)}
                >
                  Cancel
                </Button>
                <Button
                  type="submit"
                  variant={action.kind === 'revoke' ? 'destructive' : 'default'}
                  disabled={busy}
                >
                  {busy
                    ? 'Working...'
                    : action.kind === 'send'
                      ? 'Send invitation'
                      : titles[action.kind]}
                </Button>
              </DialogFooter>
            </form>
          </DialogContent>
        )}
      </Dialog>
    </section>
  )
}
