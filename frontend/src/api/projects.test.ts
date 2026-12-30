import { it, expect, vi } from 'vitest'
import { fields, changeProject, listProjects, getProject, StaleProject } from './projects'
import { authenticatedGet, authenticatedWrite } from './session'
import { changeInvite } from './invitations'

vi.mock('./session', () => ({ authenticatedWrite: vi.fn(), authenticatedGet: vi.fn() }))
const read = vi.mocked(authenticatedGet)
const write = vi.mocked(authenticatedWrite)
const values = {
  name: 'Delivery',
  description: '',
  startDate: '2028-02-29',
  targetDeadline: '2028-02-29',
}
const project = {
  ...values,
  id: '2',
  workspaceId: '4',
  createdBy: '7',
  role: 'MANAGER' as const,
  canManage: true,
  version: 4,
  graphVersion: 0,
  archived: false,
  workspaceArchived: false,
}
const signal = new AbortController().signal
it('validates calendar dates, trimmed names and code point limits', () => {
  expect(fields.parse({ ...values, name: ' Delivery ' })).toEqual(values)
  for (const invalid of [
    { name: ' x ' },
    { description: 'x'.repeat(2001) },
    { targetDeadline: '2028-02-28' },
    { startDate: '2027-02-29' },
  ])
    expect(fields.safeParse({ ...values, ...invalid }).success).toBe(false)
})
it('encodes literal search and validates project roles and ids', async () => {
  read.mockResolvedValueOnce({ items: [project], total: 1, page: 0, size: 20 })
  expect((await listProjects('4', true, '&?', 0, signal)).items).toEqual([project])
  expect(read).toHaveBeenCalledWith(
    '/workspaces/4/projects?archived=true&search=%26%3F&page=0',
    signal,
  )
  for (const invalid of [{ role: 'ADMIN' }, { id: 2 }, { version: -1 }]) {
    read.mockResolvedValueOnce({ ...project, ...invalid })
    await expect(getProject('2', signal)).rejects.toThrow()
  }
})
it('sends only editable fields and the project version', async () => {
  write.mockResolvedValueOnce({ status: 200, data: project })
  await changeProject({ kind: 'edit', project, values: project })
  expect(write).toHaveBeenLastCalledWith('patch', '/projects/2', { ...values, version: 4 })
  write.mockResolvedValueOnce({ status: 204, data: null })
  await changeProject({
    kind: 'remove',
    project,
    person: { name: 'Ada', role: 'MEMBER', userId: '3' },
  })
  expect(write).toHaveBeenLastCalledWith('delete', '/projects/2/members/3?version=4')
})
it('reports stale projects without replaying a mutation', async () => {
  write.mockClear().mockRejectedValueOnce({
    isAxiosError: true,
    response: { status: 409, data: { code: 'STALE_PROJECT' } },
  })
  await expect(changeProject({ kind: 'archive', project })).rejects.toBeInstanceOf(StaleProject)
  expect(write).toHaveBeenCalledTimes(1)
})
it('does not mix workspace and project invitation roles', async () => {
  write.mockClear()
  await expect(
    changeInvite('projects', '2', { kind: 'send', role: 'ADMIN', email: 'a@example.test' }),
  ).rejects.toThrow()
  await expect(
    changeInvite('workspaces', '2', { kind: 'send', role: 'MANAGER', email: 'a@example.test' }),
  ).rejects.toThrow()
  expect(write).not.toHaveBeenCalled()
})
