// Keep the link secret out of router state, navigation URLs, provider requests and browser storage.
let pending: string | undefined

export function captureInvitation() {
  if (window.location.pathname !== '/invite' || !window.location.hash) return
  const values = new URLSearchParams(window.location.hash.slice(1)).getAll('token')
  window.history.replaceState(null, '', '/invite')
  pending = values.length === 1 && /^[A-Za-z0-9_-]{43}$/.test(values[0]) ? values[0] : undefined
}

export function pendingInvitation() {
  return pending
}

export function clearInvitation() {
  pending = undefined
}
