import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { googleError } from '@/api/google'
import { completeGoogleSession } from '@/api/session'
import { Card, CardContent } from '@/components/ui/card'

function complete() {
  const params = new URLSearchParams(window.location.search)
  const result = params.get('result')
  const attempt = params.get('popup')
  window.history.replaceState(window.history.state, '', '/auth/callback')
  if (attempt !== null || window.opener) {
    if (attempt && /^[a-f0-9]{32}$/.test(attempt) && window.opener && !window.opener.closed) {
      window.opener.postMessage({ type: 'planova-google', attempt, result }, window.location.origin)
      window.close()
    }
    return Promise.resolve(
      'Return to your original tab. If it did not reconnect, allow popups and try again.',
    )
  }
  if (result !== 'success') return Promise.resolve(googleError(result))
  return completeGoogleSession().then(
    () => '',
    () => 'Could not restore your session. Please sign in again.',
  )
}

export default function GoogleAuthCallbackPage() {
  const navigate = useNavigate()
  const [message, setMessage] = useState('')
  const operation = useRef<Promise<string> | undefined>(undefined)
  useEffect(() => {
    let active = true
    operation.current ??= complete()
    void operation.current.then((error) => {
      if (!active) return
      if (error) setMessage(error)
      else void navigate('/profile', { replace: true })
    })
    return () => {
      active = false
    }
  }, [navigate])

  return (
    <main className="mx-auto max-w-md px-4 py-10 sm:py-16">
      <Card>
        <CardContent className="space-y-4">
          <h1 className="text-page-heading">{message ? 'Google sign-in' : 'Completing sign-in'}</h1>
          {message ? (
            <>
              <p role="alert">{message}</p>
              <Link to="/login" replace className="underline">
                Back to sign in
              </Link>
            </>
          ) : (
            <p role="status">Restoring your session…</p>
          )}
        </CardContent>
      </Card>
    </main>
  )
}
