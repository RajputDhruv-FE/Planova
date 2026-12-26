// Keep the link secret out of router state, navigation URLs, provider requests and browser storage.
let pending: string | undefined

export function captureInvitation() {
  if (window.location.pathname !== '/invite' || !window.location.hash) return
  const values = new URLSearchParams(window.location.hash.slice(1)).getAll('token')
  window.history.replaceState(null, '', '/invite')
  pending = values.length === 1 && values[0].length <= 1024 ? values[0] : undefined
}

export function pendingInvitation() {
  return pending
}

export function clearInvitation() {
  pending = undefined
}
