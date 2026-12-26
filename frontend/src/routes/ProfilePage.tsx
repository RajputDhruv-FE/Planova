import { useState } from 'react'
import { Navigate } from 'react-router'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { zodResolver } from '@hookform/resolvers/zod'
import { useForm } from 'react-hook-form'
import { isAxiosError } from 'axios'
import { z } from 'zod'
import { toast } from 'sonner'
import { KeyRound, UserRound } from 'lucide-react'
import { changePassword, getProfile, updateName } from '@/api/session'
import { registration, type profile } from '@/api/registration'
import { queryKeys } from '@/app/queryKeys'
import { useAppSelector } from '@/app/hooks'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card'

const passwordSchema = z
  .object({
    currentPassword: registration.shape.password,
    newPassword: registration.shape.password,
    confirmation: z.string(),
  })
  .refine((values) => values.newPassword === values.confirmation, {
    path: ['confirmation'],
    message: 'Passwords do not match.',
  })

const passwordFields = [
  ['currentPassword', 'Current password'],
  ['newPassword', 'New password'],
  ['confirmation', 'Confirm new password'],
] as const

function PasswordForm() {
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm({ resolver: zodResolver(passwordSchema) })
  const submit = handleSubmit(async ({ currentPassword, newPassword }) => {
    const result = await changePassword(currentPassword, newPassword).catch(() => 'failed')
    if (result === 'incorrect') {
      setError(
        'currentPassword',
        { message: 'Current password is incorrect.' },
        { shouldFocus: true },
      )
    } else if (result === 'failed') {
      setError('root', { message: 'Could not confirm the password change. Check your connection.' })
    } else {
      toast.success('Password changed. Sign in again with your new password.')
    }
  })
  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <KeyRound className="size-5 text-primary" />
          Change password
        </CardTitle>
      </CardHeader>
      <CardContent>
        <form noValidate onSubmit={submit} className="space-y-5" aria-busy={isSubmitting}>
          <p className="text-sm text-muted-foreground">
            Use 8–72 UTF-8 bytes. Changing your password ends all refresh sessions. You’ll need to
            sign in again.
          </p>
          {passwordFields.map(([key, label]) => (
            <div key={key} className="space-y-2">
              <Label htmlFor={key}>{label}</Label>
              <Input
                type="password"
                id={key}
                required
                readOnly={isSubmitting}
                autoComplete={key === 'currentPassword' ? 'current-password' : 'new-password'}
                className="min-h-11"
                {...register(key)}
                aria-invalid={!!errors[key]}
                aria-describedby={errors[key] ? key + '-error' : undefined}
              />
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
          <Button type="submit" className="min-h-11" disabled={isSubmitting}>
            {isSubmitting ? 'Updating…' : 'Update password'}
          </Button>
        </form>
      </CardContent>
    </Card>
  )
}

function Details({
  account,
  onConflict,
  onSaved,
}: {
  account: z.output<typeof profile>
  onConflict: () => Promise<void>
  onSaved: () => void
}) {
  const client = useQueryClient()
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting, isDirty },
  } = useForm({
    resolver: zodResolver(registration.pick({ name: true })),
    defaultValues: { name: account.name },
  })
  const submit = handleSubmit(async ({ name }) => {
    try {
      const updated = await updateName(name, account.version)
      client.setQueryData(queryKeys.profile, updated)
      onSaved()
      toast.success('Profile saved.')
    } catch (error) {
      if (isAxiosError(error) && error.response?.status === 409) {
        await onConflict()
        return
      }
      if (isAxiosError(error) && error.response?.status === 422) {
        setError('name', { message: 'Check your name and try again.' }, { shouldFocus: true })
        return
      }
      setError('root', { message: 'Could not save your name. Please try again.' })
    }
  })
  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <UserRound className="size-5 text-primary" />
          Personal details
        </CardTitle>
      </CardHeader>
      <CardContent>
        <form onSubmit={submit} noValidate aria-busy={isSubmitting} className="space-y-5">
          <div className="space-y-2">
            <Label htmlFor="name">Full name</Label>
            <Input
              id="name"
              required
              autoComplete="name"
              className="min-h-11"
              {...register('name')}
              readOnly={isSubmitting}
              aria-invalid={!!errors.name}
              aria-describedby={errors.name ? 'name-error' : undefined}
            />
            {errors.name && (
              <p id="name-error" role="alert" className="text-sm text-destructive">
                {errors.name.message}
              </p>
            )}
          </div>
          <div className="space-y-2">
            <Label htmlFor="email">Email address</Label>
            <Input className="min-h-11 bg-muted" id="email" readOnly value={account.email} />
          </div>
          {errors.root && (
            <p role="alert" className="text-sm text-destructive">
              {errors.root.message}
            </p>
          )}
          <Button type="submit" className="min-h-11" disabled={!isDirty || isSubmitting}>
            {isSubmitting ? 'Saving…' : 'Save changes'}
          </Button>
        </form>
      </CardContent>
    </Card>
  )
}

function Account() {
  const [stale, setStale] = useState(false)
  const { data, isPending, isError, refetch, isFetching } = useQuery({
    queryKey: queryKeys.profile,
    queryFn: ({ signal }) => getProfile(signal),
    retry: false,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
    gcTime: 0,
  })
  if (isPending) return <p role="status">Loading profile…</p>
  if (isError)
    return (
      <div className="space-y-3">
        <p role="alert">Could not load your profile.</p>
        <Button disabled={isFetching} onClick={() => void refetch()}>
          Try again
        </Button>
      </div>
    )
  return (
    <>
      {stale && (
        <p role="alert" className="rounded-lg border bg-muted p-4">
          Your profile changed elsewhere. Review the latest name before editing again.{' '}
          <button type="button" className="underline" onClick={() => setStale(false)}>
            Dismiss
          </button>
        </p>
      )}
      <div className="grid items-start gap-6 md:grid-cols-2">
        <Details
          key={data.version}
          account={data}
          onSaved={() => setStale(false)}
          onConflict={async () => {
            await refetch()
            setStale(true)
          }}
        />
        {data.hasPassword === false ? (
          <section className="space-y-2 rounded-xl border bg-card p-6">
            <h2 className="font-semibold">Sign-in method</h2>
            <p>Google</p>
            <p className="text-sm text-muted-foreground">Your sign-in is managed through Google.</p>
          </section>
        ) : (
          <div className="space-y-3">
            <p className="text-sm text-muted-foreground">Sign-in method · Email and password</p>
            <PasswordForm />
          </div>
        )}
      </div>
    </>
  )
}

export default function ProfilePage() {
  const status = useAppSelector((state) => state.session)
  if (status === 'restoring') return <p role="status">Checking your session…</p>
  if (status !== 'active') return <Navigate to="/login" replace />
  return (
    <main className="mx-auto max-w-5xl space-y-6 px-4 py-10 sm:px-8">
      <h1 className="text-page-heading">Your profile</h1>
      <Account />
    </main>
  )
}
