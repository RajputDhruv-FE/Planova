import { useState } from 'react'
import GoogleAuthButton from '@/components/auth/GoogleAuthButton'
import { Link, Navigate } from 'react-router'
import { pendingInvitation } from '@/features/invitation'
import { Eye, EyeOff, CheckCircle2 } from 'lucide-react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { credentials, signIn } from '@/api/session'
import { useAppSelector } from '@/app/hooks'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'

export default function LoginPage() {
  const status = useAppSelector((state) => state.session)
  const [visible, setVisible] = useState(false)
  const {
    register,
    handleSubmit,
    reset,
    setError,
    formState: { errors, isSubmitting },
  } = useForm({ resolver: zodResolver(credentials) })
  const submit = handleSubmit(async (values) => {
    try {
      await signIn(values)
      reset()
    } catch (error) {
      setError('root', { message: error instanceof Error ? error.message : 'Sign-in failed.' })
    }
  })
  return status === 'active' && pendingInvitation() ? (
    <Navigate to="/invite" replace />
  ) : (
    <main className="mx-auto max-w-md px-4 py-10 sm:py-16">
      <Card className="rounded-xl">
        <CardContent>
          {status === 'active' ? (
            <div className="space-y-4">
              <CheckCircle2 aria-hidden="true" className="size-9 text-success" />
              <h1 className="text-page-heading">You’re signed in</h1>
              <Button asChild className="min-h-11 w-full">
                <Link to="/workspaces">Open workspaces</Link>
              </Button>
              <Button asChild variant="outline" className="min-h-11 w-full">
                <Link to="/profile">View profile</Link>
              </Button>
            </div>
          ) : status === 'restoring' ? (
            <p>Checking your session…</p>
          ) : (
            <>
              <h1 className="text-page-heading">Sign in to Planova</h1>
              <GoogleAuthButton />
              <form
                noValidate
                onSubmit={submit}
                aria-busy={isSubmitting}
                className="mt-6 space-y-5"
              >
                <div className="space-y-2">
                  <Label htmlFor="email">Email address</Label>
                  <Input
                    id="email"
                    type="email"
                    autoComplete="username"
                    className="min-h-11"
                    required
                    readOnly={isSubmitting}
                    {...register('email')}
                    aria-invalid={!!errors.email}
                    aria-describedby={errors.email ? 'email-error' : undefined}
                  />
                  {errors.email && (
                    <p id="email-error" role="alert" className="text-sm text-destructive">
                      {errors.email.message}
                    </p>
                  )}
                </div>
                <div className="space-y-2">
                  <Label htmlFor="password">Password</Label>
                  <div className="relative">
                    <Input
                      id="password"
                      autoComplete="current-password"
                      type={visible ? 'text' : 'password'}
                      className="min-h-11 pr-12"
                      required
                      readOnly={isSubmitting}
                      {...register('password')}
                      aria-invalid={!!errors.password}
                      aria-describedby={errors.password ? 'password-error' : undefined}
                    />
                    <Button
                      type="button"
                      variant="ghost"
                      className="absolute inset-y-0 right-0 size-11"
                      aria-label={visible ? 'Hide password' : 'Show password'}
                      onClick={() => setVisible(!visible)}
                    >
                      {visible ? <EyeOff /> : <Eye />}
                    </Button>
                  </div>
                  {errors.password && (
                    <p id="password-error" role="alert" className="text-sm text-destructive">
                      {errors.password.message}
                    </p>
                  )}
                </div>
                {errors.root && (
                  <p role="alert" className="text-sm text-destructive">
                    {errors.root.message}
                  </p>
                )}
                <Button type="submit" disabled={isSubmitting} className="min-h-11 w-full">
                  {isSubmitting ? 'Signing in…' : 'Sign in'}
                </Button>
              </form>
              <p className="mt-5 text-sm">
                New to Planova?{' '}
                <Link className="text-primary underline" to="/register">
                  Create an account
                </Link>
              </p>
            </>
          )}
        </CardContent>
      </Card>
    </main>
  )
}
