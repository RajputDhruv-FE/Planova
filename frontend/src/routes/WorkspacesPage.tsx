import { useState } from 'react'
import { Link, Navigate, useMatch, useNavigate, useParams } from 'react-router'
import { Archive, ArrowLeft, ArrowRight, Building2, Plus, Settings2, Users } from 'lucide-react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { useAppSelector } from '@/app/hooks'
import { queryKeys } from '@/app/queryKeys'
import {
  execute,
  getMembers,
  getWorkspace,
  listWorkspaces,
  workspaceId,
  workspaceName,
  WorkspaceUnavailable,
  WorkspaceConflict,
  type Workspace,
  type Command,
} from '@/api/workspaces'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogTitle,
  DialogHeader,
} from '@/components/ui/dialog'

const keys = queryKeys.workspaces
const panel = 'rounded-xl border bg-card p-5 shadow-sm sm:p-6'
const actions = {
  create: 'Create workspace',
  rename: 'Save changes',
  archive: 'Archive workspace',
  restore: 'Restore workspace',
  promote: 'Make admin',
  demote: 'Make member',
  remove: 'Remove member',
}

function useChange() {
  const client = useQueryClient()
  const navigate = useNavigate()
  return useMutation({
    mutationFn: execute,
    onError: (error) => {
      if (error instanceof WorkspaceConflict || error instanceof WorkspaceUnavailable)
        toast.error(error.message)
    },
    onSuccess: (result, command) => {
      toast.success(command.kind === 'create' ? 'Workspace created' : 'Changes saved')
      if (command.kind === 'create' && result) void navigate('/w/' + result.id + '/members')
      if (command.kind === 'archive' || command.kind === 'restore')
        void navigate('/workspaces', { replace: true })
    },
    onSettled: () => client.invalidateQueries({ queryKey: keys }),
  })
}

function NameForm({ item }: { item?: Workspace }) {
  const [name, setName] = useState(item?.name ?? '')
  const [problem, setProblem] = useState('')
  const change = useChange()
  return (
    <form
      className="space-y-4"
      onSubmit={(event) => {
        event.preventDefault()
        const value = workspaceName.safeParse(name)
        if (!value.success) {
          setProblem('Enter a name with 2 to 100 characters.')
          return
        }
        setProblem('')
        change.mutate(
          item ? { kind: 'rename', item, name: value.data } : { kind: 'create', name: value.data },
        )
      }}
    >
      <div className="space-y-2">
        <Label htmlFor="workspace-name">Workspace name</Label>
        <Input
          id="workspace-name"
          value={name}
          disabled={change.isPending}
          onChange={(e) => {
            setName(e.target.value)
            setProblem('')
            change.reset()
          }}
          placeholder="Studio North"
          className="min-h-11"
        />
      </div>
      {(problem || change.error) && (
        <p role="alert" className="text-sm text-destructive">
          {problem || change.error?.message}
        </p>
      )}
      <Button
        className="min-h-11"
        disabled={change.isPending || (!!item && item.name === name.trim())}
      >
        {change.isPending ? 'Saving…' : item ? actions.rename : actions.create}
      </Button>
    </form>
  )
}

function Confirm({ command }: { command: Exclude<Command, { kind: 'create' | 'rename' }> }) {
  const [open, setOpen] = useState(false)
  const change = useChange()
  const { kind, item } = command
  const danger = kind === 'archive' || kind === 'remove'
  const label = actions[kind]
  const subject = 'target' in command ? command.target.name : item.name
  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        if (!change.isPending) {
          setOpen(next)
          change.reset()
        }
      }}
    >
      <Button
        variant={danger ? 'destructive' : 'outline'}
        className="min-h-11"
        onClick={() => setOpen(true)}
      >
        {label}
      </Button>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{label}?</DialogTitle>
          <DialogDescription className="break-words">
            {subject} ·{' '}
            {kind === 'archive'
              ? 'Members will lose access until you restore it. The name stays reserved.'
              : kind === 'restore'
                ? 'Members will regain access.'
                : kind === 'remove'
                  ? 'Access ends immediately.'
                  : 'This changes workspace administration permissions immediately.'}
          </DialogDescription>
        </DialogHeader>
        {change.error && (
          <p role="alert" className="text-destructive">
            {change.error.message}
          </p>
        )}
        <DialogFooter>
          <Button disabled={change.isPending} variant="outline" onClick={() => setOpen(false)}>
            Cancel
          </Button>
          <Button
            disabled={change.isPending}
            variant={danger ? 'destructive' : 'default'}
            onClick={() => change.mutate(command, { onSuccess: () => setOpen(false) })}
          >
            {label}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}

function Pager({
  data,
  onPage,
}: {
  data: { page: number; size: number; total: number }
  onPage: (page: number) => void
}) {
  const { page, size, total } = data
  if (!page && total <= size) return null
  return (
    <div className="flex items-center justify-between gap-2 text-sm">
      <Button variant="outline" disabled={!page} onClick={() => onPage(page - 1)}>
        Previous
      </Button>
      <span>Page {page + 1}</span>
      <Button
        variant="outline"
        disabled={(page + 1) * size >= total}
        onClick={() => onPage(page + 1)}
      >
        Next
      </Button>
    </div>
  )
}

function Notice({ error, reload }: { error: Error | null; reload: () => void }) {
  return error ? (
    <div role="alert" className={panel}>
      <p>{error.message}</p>
      <Button className="mt-4" variant="outline" onClick={reload}>
        Reload
      </Button>
    </div>
  ) : (
    <p role="status">Loading…</p>
  )
}

function Directory() {
  const [archived, setArchived] = useState(false)
  const [page, setPage] = useState(0)
  const [open, setOpen] = useState(false)
  const { data, error, refetch } = useQuery({
    queryKey: [...keys, 'list', archived, page],
    queryFn: ({ signal }) => listWorkspaces(archived, page, signal),
    staleTime: 0,
  })
  return (
    <>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <h1 className="text-page-heading">Workspaces</h1>
        <Button className="min-h-11 px-4" onClick={() => setOpen(true)}>
          <Plus />
          New workspace
        </Button>
      </div>
      <Dialog open={open} onOpenChange={setOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Create workspace</DialogTitle>
            <DialogDescription>
              You’ll be the first administrator. Choose a name you haven’t used, including archived
              workspaces.
            </DialogDescription>
          </DialogHeader>
          <NameForm />
        </DialogContent>
      </Dialog>
      <div className="flex gap-2 border-b pb-3">
        {[false, true].map((value) => (
          <Button
            key={String(value)}
            variant={value === archived ? 'secondary' : 'ghost'}
            aria-pressed={value === archived}
            onClick={() => {
              setArchived(value)
              setPage(0)
            }}
          >
            {value ? 'Archived' : 'Active'}
          </Button>
        ))}
      </div>
      {error || !data ? (
        <Notice error={error} reload={() => void refetch()} />
      ) : (
        <>
          {data.items.length === 0 ? (
            <section className={panel + ' py-14 text-center'}>
              <Building2 className="mx-auto mb-4 size-9 text-primary" />
              <h2 className="text-section-heading">
                {archived
                  ? 'No archived workspaces'
                  : page
                    ? 'No more workspaces'
                    : 'Create your first workspace'}
              </h2>
              <p className="mt-2 text-sm text-muted-foreground">
                {archived
                  ? 'Workspaces you archive will appear here.'
                  : 'Use New workspace to start a shared space for your team.'}
              </p>
            </section>
          ) : (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {data.items.map((item) => (
                <article key={item.id} className={panel + ' flex min-w-0 flex-col gap-5'}>
                  <div className="flex items-center justify-between gap-2">
                    <span className="rounded-lg bg-primary/10 p-3 text-primary">
                      {archived ? <Archive /> : <Building2 />}
                    </span>
                    <span className="rounded-full bg-muted px-3 py-1 text-xs font-medium">
                      {item.role === 'ADMIN' ? 'Admin' : 'Member'}
                    </span>
                  </div>
                  <h2 className="grow text-section-heading [overflow-wrap:anywhere]">
                    {item.name}
                  </h2>
                  <div className="flex items-center justify-between border-t pt-3">
                    <Link
                      className="inline-flex min-h-11 items-center gap-2 font-medium text-primary"
                      to={'/w/' + item.id + '/members'}
                    >
                      Open workspace <ArrowRight className="size-4" />
                    </Link>
                    {item.role === 'ADMIN' && (
                      <Button asChild variant="ghost" className="size-11">
                        <Link
                          aria-label={'Settings for ' + item.name}
                          to={'/w/' + item.id + '/settings'}
                        >
                          <Settings2 />
                        </Link>
                      </Button>
                    )}
                  </div>
                </article>
              ))}
            </div>
          )}
          <Pager data={data} onPage={setPage} />
        </>
      )}
    </>
  )
}

function Roster({ item }: { item: Workspace }) {
  const [page, setPage] = useState(0)
  const { data, error, refetch } = useQuery({
    queryKey: [...keys, item.id, 'members', page, item.version],
    queryFn: ({ signal }) => getMembers(item.id, page, signal),
    staleTime: 0,
  })
  if (error || !data) return <Notice error={error} reload={() => void refetch()} />
  return (
    <section className={panel}>
      <h2 className="flex items-center gap-2 text-section-heading">
        <Users className="size-5" />
        Members ({data.total})
      </h2>
      <ul className="my-3 divide-y">
        {data.items.map((target) => (
          <li
            key={target.userId}
            className="flex flex-wrap items-center justify-between gap-3 py-4"
          >
            <div className="min-w-0">
              <p className="font-medium [overflow-wrap:anywhere]">{target.name}</p>
              <p className="text-sm text-muted-foreground">
                {target.role === 'ADMIN' ? 'Admin' : 'Member'} · ID {target.userId}
                {target.userId === item.createdBy ? ' · Creator' : ''}
              </p>
            </div>
            {item.role === 'ADMIN' && !item.archived && (
              <div className="flex flex-wrap gap-2">
                <Confirm
                  command={{ kind: target.role === 'ADMIN' ? 'demote' : 'promote', target, item }}
                />
                <Confirm command={{ kind: 'remove', target, item }} />
              </div>
            )}
          </li>
        ))}
      </ul>
      <Pager data={data} onPage={setPage} />
    </section>
  )
}

function Detail({ id }: { id: string }) {
  const settings = useMatch('/w/:w/settings')
  const {
    data: item,
    error,
    refetch,
  } = useQuery({
    queryKey: [...keys, id],
    queryFn: ({ signal }) => getWorkspace(id, signal),
    staleTime: 0,
  })
  const admin = item?.role === 'ADMIN'
  if (error instanceof WorkspaceUnavailable) return <Navigate to="/workspaces" replace />
  return (
    <>
      <Link to="/workspaces" className="inline-flex items-center gap-2 text-sm text-primary">
        <ArrowLeft className="size-4" />
        All workspaces
      </Link>
      {error || !item ? (
        <Notice error={error} reload={() => void refetch()} />
      ) : (
        <>
          <h1 className="text-page-heading [overflow-wrap:anywhere]">{item.name}</h1>
          {item.archived && (
            <p className="rounded-lg bg-muted p-3 text-sm">
              Archived · This workspace is read-only.
            </p>
          )}
          <div className="flex gap-2">
            <Button asChild variant={!settings ? 'secondary' : 'ghost'}>
              <Link to={'/w/' + id + '/members'}>Members</Link>
            </Button>
            {admin && (
              <Button asChild variant={settings ? 'secondary' : 'ghost'}>
                <Link to={'/w/' + id + '/settings'}>Settings</Link>
              </Button>
            )}
          </div>
          {settings ? (
            admin ? (
              <div key={item.version} className="grid items-start gap-5 md:grid-cols-2">
                {!item.archived && (
                  <section className={panel}>
                    <h2 className="mb-5 text-section-heading">General</h2>
                    <NameForm item={item} />
                  </section>
                )}
                <section className={panel}>
                  <h2 className="text-section-heading">
                    {item.archived ? 'Restore workspace' : 'Archive workspace'}
                  </h2>
                  <p className="my-4 text-sm text-muted-foreground">
                    {item.archived
                      ? 'Return this workspace to your active list.'
                      : 'Archived workspaces are read-only. You can restore this workspace later.'}
                  </p>
                  <Confirm command={{ kind: item.archived ? 'restore' : 'archive', item }} />
                </section>
              </div>
            ) : (
              <Navigate to={'/w/' + id + '/members'} replace />
            )
          ) : (
            <Roster item={item} />
          )}
        </>
      )}
    </>
  )
}

export default function WorkspacesPage() {
  const status = useAppSelector((state) => state.session)
  const { w } = useParams()
  if (status === 'restoring') return <p role="status">Checking your session…</p>
  if (status !== 'active') return <Navigate to="/login" replace />
  if (w !== undefined && !workspaceId.safeParse(w).success)
    return <Navigate to="/workspaces" replace />
  return (
    <main className="mx-auto max-w-6xl space-y-6 px-4 py-9 sm:px-8">
      {w ? <Detail key={w} id={w} /> : <Directory />}
    </main>
  )
}
