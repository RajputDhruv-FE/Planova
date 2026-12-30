import { useState } from 'react'
import { Link, Navigate, useParams, useMatch } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import { ArrowLeft, CalendarDays, Flag, Users } from 'lucide-react'
import { getProject, projectsKey, roster, type Project } from '@/api/projects'
import { workspaceId } from '@/api/workspaces'
import { useAppSelector } from '@/app/hooks'
import { ConfirmProject, EditProject } from '@/components/ProjectActions'
import Invitations from '@/components/Invitations'
import { Pager } from '@/components/Pager'
import { Button } from '@/components/ui/button'

const panel = 'min-w-0 space-y-4 rounded-xl border bg-card p-5 shadow-sm sm:p-6'
function Members({ project, manage }: { project: Project; manage: boolean }) {
  const [page, setPage] = useState(0)
  const { data, error, refetch } = useQuery({
    queryKey: [...projectsKey, project.id, 'members', project.version, page],
    queryFn: ({ signal }) => roster(project.id, page, signal),
    staleTime: 0,
  })
  return (
    <section className={panel}>
      <h2 className="flex items-center gap-2 text-section-heading">
        <Users className="size-5" />
        Members{data && ' (' + data.total + ')'}
      </h2>
      {error ? (
        <div role="alert">
          {error.message}{' '}
          <Button variant="outline" onClick={() => void refetch()}>
            Reload
          </Button>
        </div>
      ) : !data ? (
        <p role="status">Loading members...</p>
      ) : (
        <>
          <ul className="divide-y">
            {data.items.map((person) => (
              <li
                key={person.userId}
                className="flex flex-wrap items-center justify-between gap-3 py-4"
              >
                <div className="min-w-0">
                  <p className="font-medium [overflow-wrap:anywhere]">{person.name}</p>
                  <p className="text-sm text-muted-foreground">
                    {person.role === 'MANAGER' ? 'Manager' : 'Member'} &middot; ID {person.userId}
                  </p>
                </div>
                {manage && (
                  <div className="flex flex-wrap gap-2">
                    <ConfirmProject
                      action={{
                        kind: person.role === 'MANAGER' ? 'demote' : 'promote',
                        project,
                        person,
                      }}
                    />
                    <ConfirmProject action={{ kind: 'remove', project, person }} />
                  </div>
                )}
              </li>
            ))}
          </ul>
          <Pager data={data} onPage={setPage} />
        </>
      )}
    </section>
  )
}

function Overview({ project }: { project: Project }) {
  return (
    <section className={panel}>
      <h2 className="text-section-heading">Project details</h2>
      <p className="whitespace-pre-wrap [overflow-wrap:anywhere]">
        {project.description || 'No description yet.'}
      </p>
      <dl className="grid gap-5 border-t pt-4 sm:grid-cols-2">
        <div>
          <dt className="flex items-center gap-2 text-sm text-muted-foreground">
            <CalendarDays className="size-4" />
            Planned start
          </dt>
          <dd className="mt-1 font-medium">{project.startDate}</dd>
        </div>
        <div>
          <dt className="flex items-center gap-2 text-sm text-muted-foreground">
            <Flag className="size-4" />
            Target deadline
          </dt>
          <dd className="mt-1 font-medium">{project.targetDeadline}</dd>
        </div>
      </dl>
    </section>
  )
}

function Detail({ id }: { id: string }) {
  const settings = useMatch('/p/:p/settings')
  const {
    data: project,
    error,
    refetch,
  } = useQuery({
    queryKey: [...projectsKey, id],
    queryFn: ({ signal }) => getProject(id, signal),
    staleTime: 0,
  })
  if (error)
    return (
      <>
        <Link to="/workspaces" className="text-primary">
          All workspaces
        </Link>
        <p role="alert">{error.message}</p>
        <Button onClick={() => void refetch()}>Reload</Button>
      </>
    )
  if (!project) return <p role="status">Loading project...</p>
  const url = '/p/' + id
  if (settings && !project.canManage) return <Navigate to={url} replace />
  const locked = project.archived || project.workspaceArchived
  return (
    <>
      <Link
        to={'/w/' + project.workspaceId + '/projects'}
        className="inline-flex items-center gap-2 text-sm text-primary"
      >
        <ArrowLeft className="size-4" />
        Workspace projects
      </Link>
      <div className="space-y-2">
        <h1 className="text-page-heading [overflow-wrap:anywhere]">{project.name}</h1>
        <p className="text-sm text-muted-foreground">
          {project.role === 'MANAGER'
            ? 'Project manager'
            : project.canManage
              ? 'Workspace admin'
              : 'Project member'}
        </p>
      </div>
      {locked && (
        <p className="rounded-lg bg-muted p-3 text-sm">
          {project.workspaceArchived ? 'Workspace archived.' : 'Project archived.'} This project is
          read-only.
        </p>
      )}
      <nav aria-label="Project" className="flex gap-2">
        <Button asChild variant={!settings ? 'secondary' : 'ghost'}>
          <Link to={url}>Overview</Link>
        </Button>
        {project.canManage && (
          <Button asChild variant={settings ? 'secondary' : 'ghost'}>
            <Link to={url + '/settings'}>Settings</Link>
          </Button>
        )}
      </nav>
      {settings ? (
        <div className="grid items-start gap-5 md:grid-cols-2">
          {!locked && (
            <section className={panel}>
              <h2 className="text-section-heading">Project details</h2>
              <EditProject key={project.version} project={project} />
            </section>
          )}
          {!project.workspaceArchived && (
            <section key={project.version} className={panel}>
              <h2 className="text-section-heading">Project status</h2>
              <p className="text-sm text-muted-foreground">
                {project.archived
                  ? 'Restore this project to resume work.'
                  : 'Archive to keep the project available for reference.'}
              </p>
              <ConfirmProject
                action={{ kind: project.archived ? 'restore' : 'archive', project }}
              />
            </section>
          )}
        </div>
      ) : (
        <Overview project={project} />
      )}
      <Members key={project.version} project={project} manage={!!settings && !locked} />
      {settings && !locked && <Invitations scope="projects" id={id} />}
    </>
  )
}

export default function ProjectPage() {
  const status = useAppSelector((state) => state.session)
  const { p } = useParams()
  if (status === 'restoring') return <p role="status">Checking your session...</p>
  if (status !== 'active') return <Navigate to="/login" replace />
  if (!p || !workspaceId.safeParse(p).success) return <Navigate to="/workspaces" replace />
  return (
    <main className="mx-auto max-w-6xl space-y-6 px-4 py-9 sm:px-8">
      <Detail key={p} id={p} />
    </main>
  )
}
