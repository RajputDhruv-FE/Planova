import { isAxiosError } from 'axios'
import { z } from 'zod'
import { authenticatedGet, authenticatedWrite } from './session'
import { pageOf, workspaceId as id, workspaceName } from './workspaces'
import { queryKeys } from '@/app/queryKeys'

// Keep all project data under the workspace prefix cleared on session expiry.
export const projectsKey = [...queryKeys.workspaces, 'projects'] as const
const role = z.enum(['MANAGER', 'MEMBER'])
const day = z.iso.date().refine((value) => !value.startsWith('0000'))
export const fields = z
  .object({
    name: workspaceName,
    description: z
      .string()
      .trim()
      .refine(
        (v) => Array.from(v).length <= 2000 && !v.includes(String.fromCharCode(0)),
        'Use up to 2,000 characters.',
      ),
    startDate: day,
    targetDeadline: day,
  })
  .refine((v) => v.startDate <= v.targetDeadline, {
    message: 'Choose a deadline on or after the start date.',
    path: ['targetDeadline'],
  })
const project = z.object({
  id,
  workspaceId: id,
  name: z.string(),
  description: z.string().nullish(),
  startDate: day,
  targetDeadline: day,
  createdBy: id,
  archived: z.boolean(),
  workspaceArchived: z.boolean(),
  role: role.nullish(),
  canManage: z.boolean(),
  version: z.number().int().nonnegative(),
  graphVersion: z.number().int().nonnegative(),
})
const member = z.object({ userId: id, name: z.string(), role })
export type Project = z.infer<typeof project>
export type Person = z.infer<typeof member>
export type Fields = z.infer<typeof fields>
export type Change =
  | { kind: 'create'; workspace: string; values: Fields }
  | { kind: 'edit'; project: Project; values: Fields }
  | { kind: 'archive' | 'restore'; project: Project }
  | { kind: 'promote' | 'demote' | 'remove'; project: Project; person: Person }

export class StaleProject extends Error {}
export class MissingProject extends Error {}
function problem(error: unknown) {
  const response = isAxiosError(error) ? error.response : undefined
  switch (response?.data?.code) {
    case 'PROJECT_NAME_EXISTS':
      return new Error(
        'This workspace already has a project with that name. Check archived projects too.',
      )
    case 'LAST_PROJECT_MANAGER':
      return new Error('Appoint another manager first.')
    case 'STALE_PROJECT':
    case 'PROJECT_STATE_CONFLICT':
      return new StaleProject('The project changed. Review the latest details before trying again.')
  }
  switch (response?.status) {
    case 404:
      return new MissingProject('Project or membership unavailable.')
    case 403:
      return new StaleProject('You no longer have permission to make this change.')
    case 422:
    case 400:
      return new Error('Check the project details and try again.')
    default:
      return new Error('Could not confirm the project data. Check your connection and reload.')
  }
}
const path = (p: string) => '/projects/' + id.parse(p)
async function read<T extends z.ZodType>(url: string, schema: T, signal: AbortSignal) {
  try {
    return schema.parse(await authenticatedGet(url, signal))
  } catch (error) {
    throw problem(error)
  }
}
export function listProjects(
  w: string,
  archived: boolean,
  search: string,
  page: number,
  signal: AbortSignal,
) {
  const params = new URLSearchParams({ archived: String(archived), search, page: String(page) })
  return read('/workspaces/' + id.parse(w) + '/projects?' + params, pageOf(project), signal)
}
export const getProject = (p: string, signal: AbortSignal) => read(path(p), project, signal)
export const roster = (p: string, page: number, signal: AbortSignal) =>
  read(path(p) + '/members?page=' + page, pageOf(member), signal)

export async function changeProject(command: Change) {
  try {
    if (command.kind === 'create') {
      const res = await authenticatedWrite(
        'post',
        '/workspaces/' + id.parse(command.workspace) + '/projects',
        fields.parse(command.values),
      )
      if (res.status !== 201) throw new Error()
      return project.parse(res.data)
    }
    const url = path(command.project.id)
    const { version } = command.project
    if ('person' in command) {
      const target = url + '/members/' + id.parse(command.person.userId)
      const res =
        command.kind === 'remove'
          ? await authenticatedWrite('delete', target + '?version=' + version)
          : await authenticatedWrite('patch', target, {
              role: command.kind === 'promote' ? 'MANAGER' : 'MEMBER',
              version,
            })
      if (res.status !== 204) throw new Error()
      return
    }
    const res =
      command.kind === 'edit'
        ? await authenticatedWrite('patch', url, { ...fields.parse(command.values), version })
        : await authenticatedWrite('post', url + '/' + command.kind, { version })
    if (res.status !== 200) throw new Error()
    return project.parse(res.data)
  } catch (error) {
    throw problem(error)
  }
}
