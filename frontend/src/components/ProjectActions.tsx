import { useState } from 'react'
import { useNavigate } from 'react-router'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { toast } from 'sonner'
import { Plus } from 'lucide-react'
import {
  changeProject,
  fields,
  StaleProject,
  MissingProject,
  projectsKey,
  type Project,
  type Change,
} from '@/api/projects'
import { Button } from './ui/button'
import { Label } from './ui/label'
import { Input } from './ui/input'
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogDescription,
  DialogFooter,
  DialogTrigger,
} from './ui/dialog'

function useChange(done?: () => void) {
  const client = useQueryClient()
  const navigate = useNavigate()
  return useMutation({
    mutationFn: changeProject,
    onSuccess: (result, action) => {
      done?.()
      toast.success(action.kind === 'create' ? 'Project created.' : 'Changes saved.')
      if (result && action.kind === 'create') void navigate('/p/' + result.id)
    },
    onError: (error) => {
      if (error instanceof StaleProject || error instanceof MissingProject) {
        done?.()
        toast.error(error.message)
      }
    },
    onSettled: () => client.invalidateQueries({ queryKey: projectsKey }),
  })
}

function DetailsForm({
  workspace,
  project,
  close,
  change,
}: {
  workspace: string
  project?: Project
  close?: () => void
  change: ReturnType<typeof useChange>
}) {
  const {
    register,
    handleSubmit,
    formState: { errors, isDirty },
  } = useForm({
    resolver: zodResolver(fields),
    defaultValues: {
      name: project?.name ?? '',
      description: project?.description ?? '',
      startDate: project?.startDate ?? '',
      targetDeadline: project?.targetDeadline ?? '',
    },
  })
  const save = handleSubmit((values) =>
    change.mutate(
      project ? { kind: 'edit', project, values } : { kind: 'create', workspace, values },
    ),
  )
  return (
    <form className="space-y-4" onSubmit={save} noValidate>
      <fieldset className="min-w-0 space-y-4" disabled={change.isPending}>
        <div className="space-y-2">
          <Label htmlFor="project-name">Project name</Label>
          <Input id="project-name" required {...register('name')} aria-invalid={!!errors.name} />
          {errors.name && <p role="alert">{errors.name.message}</p>}
        </div>
        <div className="space-y-2">
          <Label htmlFor="description">Description (optional)</Label>
          <textarea
            className="min-h-24 w-full rounded-md border border-input bg-background p-3 text-sm"
            id="description"
            {...register('description')}
            aria-invalid={!!errors.description}
          />
          {errors.description && <p role="alert">{errors.description.message}</p>}
        </div>
        <div className="grid gap-4 sm:grid-cols-2">
          <div className="min-w-0 space-y-2">
            <Label htmlFor="start-date">Planned start</Label>
            <Input
              id="start-date"
              type="date"
              required
              {...register('startDate')}
              aria-invalid={!!errors.startDate}
            />
            {errors.startDate && <p role="alert">Enter a valid start date.</p>}
          </div>
          <div className="min-w-0 space-y-2">
            <Label htmlFor="deadline">Target deadline</Label>
            <Input
              id="deadline"
              type="date"
              required
              {...register('targetDeadline')}
              aria-invalid={!!errors.targetDeadline}
            />
            {errors.targetDeadline && (
              <p role="alert">
                {errors.targetDeadline.type === 'custom'
                  ? errors.targetDeadline.message
                  : 'Enter a valid deadline.'}
              </p>
            )}
          </div>
        </div>
      </fieldset>
      {change.error && <p role="alert">{change.error.message}</p>}
      <div className="flex flex-wrap justify-end gap-2">
        {close && (
          <Button type="button" variant="outline" disabled={change.isPending} onClick={close}>
            Cancel
          </Button>
        )}
        <Button type="submit" disabled={change.isPending || (!!project && !isDirty)}>
          {change.isPending ? 'Saving...' : project ? 'Save changes' : 'Create project'}
        </Button>
      </div>
    </form>
  )
}

export function NewProject({ workspace }: { workspace: string }) {
  const [open, setOpen] = useState(false)
  const change = useChange(() => setOpen(false))
  return (
    <Dialog
      open={open}
      onOpenChange={(value) => {
        if (!change.isPending) {
          change.reset()
          setOpen(value)
        }
      }}
    >
      <DialogTrigger asChild>
        <Button>
          <Plus /> New project
        </Button>
      </DialogTrigger>
      <DialogContent className="max-h-[90dvh] overflow-y-auto sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>Create project</DialogTitle>
          <DialogDescription>You’ll be the first project manager.</DialogDescription>
        </DialogHeader>
        <DetailsForm change={change} workspace={workspace} close={() => setOpen(false)} />
      </DialogContent>
    </Dialog>
  )
}

export function EditProject({ project }: { project: Project }) {
  const change = useChange()
  return <DetailsForm change={change} workspace={project.workspaceId} project={project} />
}

const labels = {
  archive: 'Archive project',
  restore: 'Restore project',
  promote: 'Make manager',
  demote: 'Make member',
  remove: 'Remove member',
}
const notes = {
  archive: 'The project will become read-only and move to Archived. Its name stays reserved.',
  restore: 'Members will be able to work on this project again.',
  promote: 'Managers can edit the project and manage membership.',
  demote: 'This removes the manager role. Workspace admins retain administrative access.',
  remove:
    'This removes project membership. Workspace membership and workspace admin permissions are unchanged.',
}

export function ConfirmProject({
  action,
}: {
  action: Exclude<Change, { kind: 'create' | 'edit' }>
}) {
  const [open, setOpen] = useState(false)
  const change = useChange(() => setOpen(false))
  const label = labels[action.kind]
  const danger = action.kind === 'archive' || action.kind === 'remove'
  return (
    <Dialog
      open={open}
      onOpenChange={(v) => {
        if (!change.isPending) {
          change.reset()
          setOpen(v)
        }
      }}
    >
      <DialogTrigger asChild>
        <Button variant={danger ? 'destructive' : 'outline'}>{label}</Button>
      </DialogTrigger>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{label}?</DialogTitle>
          <DialogDescription className="break-words">
            <strong>{'person' in action ? action.person.name : action.project.name}</strong>{' '}
            &middot; {notes[action.kind]}
          </DialogDescription>
        </DialogHeader>
        {change.error && <p role="alert">{change.error.message}</p>}
        <DialogFooter>
          <Button variant="outline" disabled={change.isPending} onClick={() => setOpen(false)}>
            Cancel
          </Button>
          <Button
            variant={danger ? 'destructive' : 'default'}
            disabled={change.isPending}
            onClick={() => change.mutate(action)}
          >
            {change.isPending ? 'Saving...' : label}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
