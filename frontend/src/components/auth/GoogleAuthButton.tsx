import { useEffect, useRef, useState } from 'react'
import { googleChallenge, signIn } from '@/api/session'

type GoogleFrame = Window & {
  google?: {
    accounts: {
      id: {
        initialize(options: {
          client_id: string
          nonce: string
          callback: (result: { credential: string }) => void
        }): void
        renderButton(
          element: HTMLElement,
          options: { text: 'continue_with'; size: 'large'; width: number },
        ): void
      }
    }
  }
}

const clientId = import.meta.env.VITE_GOOGLE_CLIENT_ID
const enabled = import.meta.env.VITE_GOOGLE_AUTH_ENABLED === 'true'

export default function GoogleAuthButton() {
  const [attempt, setAttempt] = useState(0)
  const [message, setMessage] = useState('')
  const [busy, setBusy] = useState(false)
  const container = useRef<HTMLDivElement>(null)

  useEffect(() => {
    const host = container.current
    if (!enabled || !clientId || !host) return
    const controller = new AbortController()
    const { signal } = controller
    // GIS initializes once per document. Each fresh nonce gets a separate same-origin document.
    const frame = document.createElement('iframe')
    frame.title = 'Continue with Google'
    frame.className = 'h-12 w-full border-0'
    host.replaceChildren(frame)
    const scope = frame.contentWindow as GoogleFrame
    const doc = scope.document
    doc.body.style.margin = '0'
    const script = doc.createElement('script')
    let submitted = false
    let timer: ReturnType<typeof setTimeout>
    function fail(text: string) {
      if (signal.aborted) return
      clearTimeout(timer)
      controller.abort()
      frame.remove()
      setBusy(false)
      setMessage(text)
    }
    const unavailable = 'Google sign-in is unavailable. You can still use email.'
    timer = setTimeout(() => fail(unavailable), 35000)
    script.onerror = () => fail(unavailable)
    script.onload = async () => {
      if (signal.aborted) return
      try {
        const api = scope.google?.accounts.id
        if (!api) return fail(unavailable)
        const challenge = await googleChallenge(signal)
        if (signal.aborted) return
        clearTimeout(timer)
        timer = setTimeout(() => fail('Google sign-in expired.'), challenge.expiresIn * 1000)
        api.initialize({
          client_id: clientId,
          nonce: challenge.nonce,
          callback: ({ credential }) => {
            if (signal.aborted || submitted) return
            submitted = true
            clearTimeout(timer)
            setBusy(true)
            void signIn({ challengeId: challenge.challengeId, idToken: credential }).catch(
              (error: unknown) => fail(error instanceof Error ? error.message : unavailable),
            )
          },
        })
        api.renderButton(doc.body, {
          text: 'continue_with',
          size: 'large',
          width: Math.min(host.clientWidth, 400),
        })
      } catch {
        fail(unavailable)
      }
    }
    script.src = 'https://accounts.google.com/gsi/client'
    script.async = true
    doc.head.appendChild(script)
    return () => {
      controller.abort()
      clearTimeout(timer)
      frame.remove()
    }
  }, [attempt])

  if (!enabled) return null
  return (
    <div className="mt-5 space-y-3">
      <div ref={container} hidden={busy || !!message} />
      {busy && <p role="status">Signing in with Google…</p>}
      {(!clientId || message) && (
        <p role="alert" className="text-sm">
          {message || 'Google sign-in is not configured.'}{' '}
          {clientId && (
            <button
              type="button"
              className="underline"
              onClick={() => {
                setMessage('')
                setAttempt((n) => n + 1)
              }}
            >
              Try again
            </button>
          )}
        </p>
      )}
      <div className="flex items-center gap-3 text-xs text-muted-foreground">
        <span className="h-px flex-1 bg-border" />
        or
        <span className="h-px flex-1 bg-border" />
      </div>
    </div>
  )
}
