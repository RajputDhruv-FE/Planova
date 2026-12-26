import { useEffect, useRef, useState } from 'react'
import { googleAvailable, googleError, googleStart, popupResult } from '@/api/google'
import { completeGoogleSession } from '@/api/session'
import { pendingInvitation } from '@/features/invitation'
import { Button } from '@/components/ui/button'

export default function GoogleAuthButton() {
  const [enabled, setEnabled] = useState(false)
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const dispose = useRef<() => void>(() => {})

  useEffect(() => {
    const controller = new AbortController()
    void googleAvailable(controller.signal).then(
      (available) => {
        if (!controller.signal.aborted) setEnabled(available)
      },
      () => {
        if (!controller.signal.aborted)
          setMessage('Google sign-in is unavailable. You can still use email.')
      },
    )
    const reset = () => {
      dispose.current()
      setBusy(false)
    }
    window.addEventListener('pageshow', reset)
    return () => {
      controller.abort()
      window.removeEventListener('pageshow', reset)
      dispose.current()
    }
  }, [])

  function start() {
    if (busy) return
    setBusy(true)
    setMessage('')
    if (!pendingInvitation()) {
      window.location.assign(googleStart())
      return
    }

    const id = crypto.randomUUID().replaceAll('-', '')
    const popup = window.open(googleStart(id), '_blank', 'popup,width=520,height=700')
    if (!popup) {
      setMessage('Allow popups for Planova to sign in without losing your invitation.')
      setBusy(false)
      return
    }
    function finish(text: string) {
      dispose.current()
      setMessage(text)
      setBusy(false)
    }
    function receive(event: MessageEvent) {
      if (!popup) return
      const result = popupResult(event, popup, id)
      if (!result) return
      if (result !== 'success') return finish(googleError(result))
      dispose.current()
      void completeGoogleSession().catch(() => finish('Please sign in again.'))
    }
    window.addEventListener('message', receive)
    // A completion message may already be queued when the popup closes.
    let closedAt = 0
    const poll = window.setInterval(() => {
      if (!popup.closed) return
      closedAt ||= Date.now()
      if (Date.now() - closedAt > 1000)
        finish('Google sign-in closed or lost contact. Allow popups and try again.')
    }, 500)
    const timeout = window.setTimeout(() => finish(googleError('expired')), 300000)
    dispose.current = () => {
      window.removeEventListener('message', receive)
      window.clearTimeout(timeout)
      window.clearInterval(poll)
      if (!popup.closed) popup.close()
    }
  }

  if (!enabled && !message) return null
  return (
    <div className="mt-5 space-y-3">
      {enabled && (
        <Button
          className="min-h-11 w-full"
          type="button"
          variant="outline"
          disabled={busy}
          aria-busy={busy}
          onClick={start}
        >
          {busy ? 'Waiting for Google…' : 'Continue with Google'}
        </Button>
      )}
      {message && (
        <p role="alert" className="text-sm">
          {message}
        </p>
      )}
      {enabled && (
        <div className="flex items-center gap-3 text-xs text-muted-foreground">
          <span className="h-px flex-1 bg-border" />
          or
          <span className="h-px flex-1 bg-border" />
        </div>
      )}
    </div>
  )
}
