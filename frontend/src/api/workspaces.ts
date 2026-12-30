import { isAxiosError } from 'axios'
import { z } from 'zod'
import { authenticatedGet, workspaceWrite } from './session'
import { registration } from './registration'

export const workspaceName = registration.shape.name
export const workspaceId = z.string().regex(/^[1-9][0-9]*$/)
const role = z.enum(['ADMIN', 'MEMBER'])
const number = z.number().int().nonnegative()
export const workspace = z.object({
  id: workspaceId,
  name: z.string(),
  createdBy: workspaceId,
  role,
  archived: z.boolean(),
  version: number,
})
export const member = z.object({ userId: workspaceId, name: z.string(), role })
export type Workspace = z.infer<typeof workspace>
export type Member = z.infer<typeof member>
export function pageOf<T extends z.ZodType>(schema: T) {
  return z.object({ items: z.array(schema), page: number, size: number.positive(), total: number })
}

export class WorkspaceUnavailable extends Error {}
export class WorkspaceConflict extends Error {}

export function workspaceProblem(error: unknown) {
  if (!isAxiosError(error)) return new Error('Could not verify the response. Reload and try again.')
  const status = error.response?.status
  const code = error.response?.data?.code
  if (status === 404)
    return new WorkspaceUnavailable('This workspace or membership is no longer available.')
  if (status === 403) return new Error('You need administrator access for this action.')
  if (status === 422) return new Error('Check your input and try again.')
  if (status === 409) {
    if (code === 'WORKSPACE_NAME_EXISTS')
      return new Error(
        'This name is taken, possibly by an archived workspace. Choose another name.',
      )
    if (code === 'LAST_PROJECT_MANAGER')
      return new Error('Appoint another manager in each affected project first.')
    if (code === 'LAST_WORKSPACE_ADMIN') return new Error('Appoint another administrator first.')
    return new WorkspaceConflict(
      'This workspace changed. Review the latest details before trying again.',
    )
  }
  return new Error('Could not reach the workspace. Check your connection and reload.')
}

async function read<T extends z.ZodType>(suffix: string, schema: T, signal: AbortSignal) {
  try {
    return schema.parse(await authenticatedGet('/workspaces' + suffix, signal))
  } catch (error) {
    throw workspaceProblem(error)
  }
}

export const listWorkspaces = (archived: boolean, page: number, signal: AbortSignal) =>
  read('?archived=' + archived + '&page=' + page + '&size=12', pageOf(workspace), signal)
export const getWorkspace = (id: string, signal: AbortSignal) =>
  read('/' + workspaceId.parse(id), workspace, signal)
export const getMembers = (id: string, page: number, signal: AbortSignal) =>
  read('/' + workspaceId.parse(id) + '/members?page=' + page, pageOf(member), signal)

export type Command =
  | { kind: 'create'; name: string }
  | { kind: 'rename'; item: Workspace; name: string }
  | { kind: 'archive' | 'restore'; item: Workspace }
  | { kind: 'promote' | 'demote' | 'remove'; item: Workspace; target: Member }

export async function execute(command: Command) {
  try {
    if (command.kind === 'create') {
      const response = await workspaceWrite('post', '', { name: workspaceName.parse(command.name) })
      if (response.status !== 201) throw new Error()
      return workspace.parse(response.data)
    }
    const { id, version } = command.item
    const path = '/' + workspaceId.parse(id)
    if ('target' in command) {
      const url = path + '/members/' + workspaceId.parse(command.target.userId)
      const response =
        command.kind === 'remove'
          ? await workspaceWrite('delete', url + '?version=' + version)
          : await workspaceWrite('patch', url, {
              role: command.kind === 'promote' ? 'ADMIN' : 'MEMBER',
              version,
            })
      if (response.status !== 204) throw new Error()
      return
    }
    const response =
      command.kind === 'rename'
        ? await workspaceWrite('patch', path, { name: workspaceName.parse(command.name), version })
        : await workspaceWrite('post', path + '/' + command.kind, { version })
    if (response.status !== 200) throw new Error()
    return workspace.parse(response.data)
  } catch (error) {
    throw workspaceProblem(error)
  }
}
