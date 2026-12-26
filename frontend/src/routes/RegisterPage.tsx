import { useState } from 'react'
import GoogleAuthButton from '@/components/auth/GoogleAuthButton'
import { useAppSelector } from '@/app/hooks'
import { Link, Navigate } from 'react-router'
import { pendingInvitation } from '@/features/invitation'
import { isAxiosError } from 'axios'
import { CheckCircle2, Eye, EyeOff } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { createAccount, registration } from '@/api/registration'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'

const fields = [
  { key: 'name', label: 'Full name', type: 'text', autoComplete: 'name' },
  { key: 'email', label: 'Email address', type: 'email', autoComplete: 'email' },
  { key: 'password', label: 'Password', type: 'password', autoComplete: 'new-password' },
] as const

export default function RegisterPage() {
  const session = useAppSelector((state) => state.session)
  const [visible, setVisible] = useState(false)
  const [created, setCreated] = useState(false)
  const {
    register,
    handleSubmit,
    setError,
    reset,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(registration),
  })
  const account = useMutation({
    mutationFn: createAccount,
    networkMode: 'always',
    retry: false,
    gcTime: 0,
  })
  const submit = handleSubmit(async (values) => {
    try {
      await account.mutateAsync(values)
      reset()
      setCreated(true)
    } catch (error) {
      const response = isAxiosError<{ fieldErrors?: Record<string, unknown> }>(error)
        ? error.response
        : undefined
      if (response?.status === 409) {
        setError(
          'email',
          { message: 'An account already uses this email address.' },
          { shouldFocus: true },
        )
        return
      }
      if (response?.status === 422) {
        let found = false
        for (const { key } of fields) {
          const message = response.data?.fieldErrors?.[key]
          if (typeof message === 'string' && message) {
            setError(key, { message }, { shouldFocus: !found })
            found = true
          }
        }
        if (found) return
      }
      setError('root', {
        message:
          response?.status === 400
            ? 'Check your details and submit the form again.'
            : 'We couldn’t confirm registration. Check your connection and try again.',
      })
    } finally {
      account.reset()
    }
  })
  return session === 'active' && pendingInvitation() ? (
    <Navigate to="/invite" replace />
  ) : (
    <main className="mx-auto max-w-md px-4 py-10 sm:py-16">
      <Card className="rounded-xl">
        <CardContent>
          {session === 'active' ? (
            <div className="space-y-4">
              <h1 className="text-page-heading">You’re signed in</h1>
              <Button asChild>
                <Link to="/profile">View profile</Link>
              </Button>
            </div>
          ) : created ? (
            <div role="status" className="space-y-4">
              <CheckCircle2 aria-hidden="true" className="size-9 text-success" />
              <h1 className="text-page-heading">Account created</h1>
              <p>Sign in separately to access your account.</p>
              <Button asChild className="min-h-11">
                <Link to="/login">Sign in</Link>
              </Button>
            </div>
          ) : (
            <>
              <h1 className="text-page-heading">Create your account</h1>
              {session !== 'restoring' && <GoogleAuthButton />}
              <p className="mt-2 text-sm text-muted-foreground">
                Use your email address to join Planova.
              </p>
              <form
                className="mt-6 space-y-5"
                noValidate
                onSubmit={submit}
                aria-busy={isSubmitting}
              >
                {fields.map(({ key, label, type, autoComplete }) => (
                  <div key={key} className="space-y-2">
                    <Label htmlFor={key}>{label}</Label>
                    <div className="relative">
                      <Input
                        {...register(key)}
                        required
                        readOnly={isSubmitting}
                        id={key}
                        autoComplete={autoComplete}
                        className={key === 'password' ? 'min-h-11 pr-12' : 'min-h-11'}
                        type={key === 'password' && visible ? 'text' : type}
                        aria-invalid={!!errors[key]}
                        aria-describedby={
                          errors[key]
                            ? key + '-error'
                            : key === 'password'
                              ? 'password-hint'
                              : undefined
                        }
                      />
                      {key === 'password' && (
                        <Button
                          type="button"
                          variant="ghost"
                          className="absolute inset-y-0 right-0 size-11"
                          aria-label={visible ? 'Hide password' : 'Show password'}
                          onClick={() => setVisible(!visible)}
                        >
                          {visible ? <EyeOff /> : <Eye />}
                        </Button>
                      )}
                    </div>
                    {key === 'password' && (
                      <p id="password-hint" className="text-sm text-muted-foreground">
                        Use 8–72 bytes. Some characters take more than one byte.
                      </p>
                    )}
                    {errors[key] && (
                      <p role="alert" id={key + '-error'} className="text-sm text-destructive">
                        {errors[key].message}
                      </p>
                    )}
                  </div>
                ))}
                {errors.root && (
                  <p role="alert" className="text-sm text-destructive">
                    {errors.root.message}
                  </p>
                )}
                <Button type="submit" disabled={isSubmitting} className="min-h-11 w-full">
                  {isSubmitting ? 'Creating account…' : 'Create account'}
                </Button>
              </form>
            </>
          )}
        </CardContent>
      </Card>
    </main>
  )
}
