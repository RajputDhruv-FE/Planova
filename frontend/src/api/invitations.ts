import { isAxiosError } from 'axios'
import { z } from 'zod'
import { apiClient } from './client'
import { authenticatedGet, authenticatedWrite, acceptLink } from './session'
import { workspaceId, pageOf } from './workspaces'
import { pendingInvitation } from '@/features/invitation'

const details = z.object({
  role: z.enum(['ADMIN', 'MEMBER', 'MANAGER']),
  expiresAt: z.string().datetime({ offset: true }),
})
const pending = details.extend({
  id: workspaceId,
  email: z.string(),
  deliveryStatus: z.enum(['PENDING', 'SENT', 'FAILED']),
  version: z.number().int().nonnegative(),
})
export type Invite = z.infer<typeof pending>
export type Action =
  | { kind: 'send'; email: string; role: Invite['role'] }
  | { kind: 'resend' | 'revoke'; invite: Invite }

async function checked<T>(request: () => Promise<T>, link = false) {
  try {
    return await request()
  } catch (error) {
    // Raw Axios errors may include the secret link or Authorization header.
    throw invitationProblem(error, link)
  }
}

function invitationProblem(error: unknown, link: boolean) {
  const response = isAxiosError(error) ? error.response : undefined
  switch (response?.status) {
    case 401:
      return new Error('Sign in again to continue.')
    case 403:
      return new Error('You need permission to manage invitations.')
    case 404:
      return new Error(
        link
          ? 'This invitation may have expired, been revoked, replaced or used. Check that you signed in with the invited email.'
          : 'This invitation is no longer available.',
      )
    case 409:
      if (response.data?.code === 'WORKSPACE_ADMIN_INVITATION_PENDING')
        return new Error(
          'Resolve the workspace admin invitation first, then reopen this project link.',
        )
      return new Error(
        response.data?.code === 'STALE_INVITATION'
          ? 'This invitation changed. Review the latest version before trying again.'
          : 'A membership or pending invitation already exists.',
      )
    case 429:
      return new Error('Too many requests. Please wait before trying again.')
    case 400:
    case 422:
      return new Error(
        link
          ? 'Invalid invitation. Open the latest email link.'
          : 'Check the email address and role.',
      )
    default:
      return new Error(
        'Could not confirm the invitation status. Check your connection and refresh.',
      )
  }
}

export type Scope = 'workspaces' | 'projects'
const root = (scope: Scope, id: string) => '/' + scope + '/' + workspaceId.parse(id) + '/invites'
export function listInvites(scope: Scope, id: string, page: number, signal: AbortSignal) {
  return checked(async () =>
    pageOf(pending).parse(await authenticatedGet(root(scope, id) + '?page=' + page, signal)),
  )
}

export function changeInvite(scope: Scope, id: string, action: Action) {
  return checked(async () => {
    const path = root(scope, id)
    if (action.kind === 'send') {
      if (action.role !== 'MEMBER' && action.role !== (scope === 'projects' ? 'MANAGER' : 'ADMIN'))
        throw new Error()
      const res = await authenticatedWrite('post', path, { email: action.email, role: action.role })
      if (res.status !== 201) throw new Error()
      return pending.parse(res.data)
    }
    const url = path + '/' + action.invite.id
    const version = action.invite.version
    if (action.kind === 'revoke') {
      const res = await authenticatedWrite('delete', url + '?version=' + version)
      if (res.status !== 204) throw new Error()
      return
    }
    const res = await authenticatedWrite('post', url + '/resend', { version })
    if (res.status !== 200) throw new Error()
    return pending.parse(res.data)
  })
}

// Read the secret only when sending. Never include it in Query keys, results or mutation variables.
export function previewInvite(signal: AbortSignal) {
  return checked(async () => {
    const res = await apiClient.post('/invites/preview', { token: pendingInvitation() }, { signal })
    return details
      .extend({ workspaceName: z.string(), projectName: z.string().min(1).optional() })
      .parse(res.data)
  }, true)
}
export function acceptInvitation() {
  return checked(async () => {
    const token = pendingInvitation()
    if (!token) throw new Error()
    const res = await acceptLink(token)
    return z.object({ workspaceId, projectId: workspaceId.optional() }).parse(res.data)
  }, true)
}
