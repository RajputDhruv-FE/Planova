import { useState } from 'react'
import { Link } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import { Folder, ArrowRight, Search } from 'lucide-react'
import { listProjects, projectsKey } from '@/api/projects'
import type { Workspace } from '@/api/workspaces'
import { NewProject } from './ProjectActions'
import { Pager } from './Pager'
import { Button } from './ui/button'
import { Input } from './ui/input'

export default function ProjectDirectory({ workspace }: { workspace: Workspace }) {
  const [page, setPage] = useState(0)
  const [search, setSearch] = useState('')
  const [archived, setArchived] = useState(false)
  const { data, error, refetch } = useQuery({
    queryKey: [...projectsKey, 'list', workspace.id, page, search, archived],
    queryFn: ({ signal }) => listProjects(workspace.id, archived, search.trim(), page, signal),
    staleTime: 0,
  })
  return (
    <section className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-section-heading">Projects{data && ' (' + data.total + ')'}</h2>
        {workspace.role === 'ADMIN' && !workspace.archived && (
          <NewProject workspace={workspace.id} />
        )}
      </div>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="relative w-full sm:max-w-sm">
          <Search
            aria-hidden
            className="absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground"
          />
          <Input
            type="search"
            aria-label="Search projects"
            placeholder="Search projects"
            className="pl-9"
            value={search}
            maxLength={100}
            onChange={(e) => {
              setSearch(e.target.value)
              setPage(0)
            }}
          />
        </div>
        <div className="flex gap-1 rounded-lg border bg-card p-1">
          {[false, true].map((value) => (
            <Button
              key={String(value)}
              variant={archived === value ? 'secondary' : 'ghost'}
              aria-pressed={archived === value}
              onClick={() => {
                setArchived(value)
                setPage(0)
              }}
            >
              {value ? 'Archived' : 'Active'}
            </Button>
          ))}
        </div>
      </div>
      {error ? (
        <div role="alert">
          {error.message}{' '}
          <Button variant="outline" onClick={() => void refetch()}>
            Reload
          </Button>
        </div>
      ) : !data ? (
        <p role="status">Loading projects...</p>
      ) : (
        <>
          {!data.items.length ? (
            <div className="rounded-xl border border-dashed p-10 text-center">
              <Folder className="mx-auto mb-3 text-primary" />
              <p>
                {search
                  ? 'No projects match your search.'
                  : archived
                    ? 'No archived projects.'
                    : 'No active projects yet.'}
              </p>
              {search && (
                <Button
                  variant="ghost"
                  onClick={() => {
                    setSearch('')
                    setPage(0)
                  }}
                >
                  Clear search
                </Button>
              )}
            </div>
          ) : (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {data.items.map((item) => (
                <Link
                  key={item.id}
                  to={'/p/' + item.id}
                  className="group flex min-w-0 flex-col gap-4 rounded-xl border bg-card p-5 shadow-sm transition-colors hover:border-primary focus-visible:ring-2"
                >
                  <div className="flex items-center gap-2 text-sm text-muted-foreground">
                    <Folder className="size-5 text-primary" />
                    {item.role === 'MANAGER'
                      ? 'Manager'
                      : item.canManage
                        ? 'Workspace admin'
                        : 'Member'}
                    <ArrowRight className="ml-auto size-4 group-hover:text-primary" />
                  </div>
                  <h3 className="grow text-section-heading [overflow-wrap:anywhere]">
                    {item.name}
                  </h3>
                  <dl className="grid grid-cols-2 gap-2 border-t pt-3 text-sm">
                    <div>
                      <dt className="text-muted-foreground">Planned start</dt>
                      <dd>{item.startDate}</dd>
                    </div>
                    <div>
                      <dt className="text-muted-foreground">Deadline</dt>
                      <dd>{item.targetDeadline}</dd>
                    </div>
                  </dl>
                </Link>
              ))}
            </div>
          )}
          <Pager data={data} onPage={setPage} />
        </>
      )}
    </section>
  )
}
