import { describe, expect, it, vi } from 'vitest'
import contract from '../../../docs/Workspace.openapi.json'
import {
  execute,
  getMembers,
  getWorkspace,
  listWorkspaces,
  member,
  workspace,
  workspaceName,
  workspaceProblem,
} from './workspaces'
import { authenticatedGet, workspaceWrite } from './session'

vi.mock('./session', () => ({ workspaceWrite: vi.fn(), authenticatedGet: vi.fn() }))
const read = vi.mocked(authenticatedGet)
const write = vi.mocked(workspaceWrite)
const schemas = contract.components.schemas
const item = workspace.parse(schemas.Workspace.example)
const target = member.parse(schemas.Member.example)
const signal = new AbortController().signal
describe('workspace API', () => {
  it('validates list, detail and member examples', async () => {
    read
      .mockResolvedValueOnce(schemas.WorkspacePage.example)
      .mockResolvedValueOnce(item)
      .mockResolvedValueOnce(schemas.MemberPage.example)
    expect((await listWorkspaces(false, 0, signal)).items).toEqual([item])
    await expect(getWorkspace('1', signal)).resolves.toEqual(item)
    expect((await getMembers('1', 0, signal)).items).toEqual([target])
    expect(read).toHaveBeenCalledWith('/workspaces/1/members?page=0', signal)
  })
  it('rejects malformed roles, versions and numeric IDs', async () => {
    for (const update of [{ id: 1 }, { version: -1 }, { role: 'MANAGER' }]) {
      read.mockResolvedValueOnce({ ...item, ...update })
      await expect(getWorkspace('1', signal)).rejects.toThrow('verify')
    }
    expect(workspaceName.parse('  Studio  ')).toBe('Studio')
    expect(workspaceName.safeParse(' x ').success).toBe(false)
  })
  it('writes versioned changes to existing members only', async () => {
    for (const kind of ['promote', 'demote', 'remove'] as const) {
      write.mockResolvedValueOnce({ status: 204, data: undefined })
      await execute({ kind, item, target })
    }
    expect(write.mock.calls).toEqual([
      ['patch', '/1/members/42', { version: 0, role: 'ADMIN' }],
      ['patch', '/1/members/42', { version: 0, role: 'MEMBER' }],
      ['delete', '/1/members/42?version=0'],
    ])
  })
  it('sends no client-provided creator or role', async () => {
    write.mockResolvedValueOnce({ status: 201, data: item })
    await execute({ kind: 'create', name: ' Studio ' })
    expect(write).toHaveBeenCalledWith('post', '', { name: 'Studio' })
    for (const kind of ['archive', 'restore'] as const) {
      write.mockResolvedValueOnce({ status: 200, data: item })
      await execute({ kind, item })
      expect(write).toHaveBeenCalledWith('post', '/1/' + kind, { version: 0 })
    }
  })
  it('sanitizes conflicts and never retries a failed edit', async () => {
    write.mockRejectedValueOnce({
      isAxiosError: true,
      response: { status: 409, data: { code: 'STALE_WORKSPACE' } },
    })
    await expect(execute({ kind: 'rename', item, name: 'Revised' })).rejects.toThrow(
      'Review the latest',
    )
    expect(write).toHaveBeenCalledTimes(1)
    for (const status of [403, 404, 409, 422, 500]) {
      expect(
        workspaceProblem({
          isAxiosError: true,
          response: { status, data: { detail: 'private detail' } },
        }).message,
      ).not.toContain('private detail')
    }
  })
})
