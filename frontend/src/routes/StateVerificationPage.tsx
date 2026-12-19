import { useState } from 'react'
import { Link } from 'react-router'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'

import { useAppDispatch, useAppSelector } from '@/app/hooks'

import { queryKeys } from '@/app/queryKeys'

import {
  toggleSidebar,
  setTaskView,
  resetPreferences,
} from '@/features/preferences/preferencesSlice'

import type { TaskView } from '@/features/preferences/preferencesSlice'

import { useTheme } from '@/hooks/useTheme'
import { ThemeSwitcher } from '@/components/common/ThemeSwitcher'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { Skeleton } from '@/components/ui/skeleton'

import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'

interface VerificationResult {
  message: string
  fetchedAt: string
}

async function fetchVerification(shouldFail: boolean): Promise<VerificationResult> {
  await new Promise<void>((resolve) => {
    setTimeout(resolve, 800)
  })

  if (shouldFail) {
    throw new Error('Simulated verification failure')
  }

  return {
    message: 'TanStack Query is working',
    fetchedAt: new Date().toISOString(),
  }
}

export default function StateVerificationPage() {
  const dispatch = useAppDispatch()
  const preferences = useAppSelector((state) => state.preferences)

  const { theme, resolvedTheme } = useTheme()
  const queryClient = useQueryClient()
  const [shouldFail, setShouldFail] = useState(false)

  const verification = useQuery({
    queryKey: [...queryKeys.foundation.verification(), shouldFail ? 'failure' : 'success'],
    queryFn: () => fetchVerification(shouldFail),
  })

  const taskViews: TaskView[] = ['list', 'board', 'calendar']

  return (
    <main className="mx-auto max-w-5xl space-y-6 px-4 py-8 sm:px-8">
      <header className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-page-heading">State Management Verification</h1>

          <p className="mt-2 text-body text-muted-foreground">
            Redux, TanStack Query and application providers
          </p>
        </div>

        <ThemeSwitcher />
      </header>

      <div className="grid gap-6 md:grid-cols-2">
        <Card className="rounded-xl">
          <CardHeader>
            <CardTitle>Redux Toolkit</CardTitle>
            <CardDescription>Global client state verification</CardDescription>
          </CardHeader>

          <CardContent className="space-y-4">
            <div className="flex flex-wrap items-center gap-2">
              <span className="text-body">Sidebar:</span>

              <Badge variant="outline">
                {preferences.sidebarCollapsed ? 'Collapsed' : 'Expanded'}
              </Badge>
            </div>

            <Button
              variant="outline"
              className="min-h-11"
              onClick={() => dispatch(toggleSidebar())}
            >
              Toggle sidebar
            </Button>

            <div className="space-y-2">
              <p className="text-label">Task view</p>

              <div className="flex flex-wrap gap-2">
                {taskViews.map((view) => (
                  <Button
                    key={view}
                    className="min-h-11 capitalize"
                    variant={preferences.taskView === view ? 'default' : 'outline'}
                    aria-pressed={preferences.taskView === view}
                    onClick={() => dispatch(setTaskView(view))}
                  >
                    {view}
                  </Button>
                ))}
              </div>
            </div>

            <pre className="overflow-x-auto rounded-lg bg-muted p-3 text-xs">
              {JSON.stringify(preferences, null, 2)}
            </pre>

            <Button
              variant="secondary"
              className="min-h-11"
              onClick={() => {
                dispatch(resetPreferences())
                toast.success('Preferences reset')
              }}
            >
              Reset preferences
            </Button>
          </CardContent>
        </Card>

        <Card className="rounded-xl">
          <CardHeader>
            <CardTitle>TanStack Query</CardTitle>
            <CardDescription>Simulated server state verification</CardDescription>
          </CardHeader>

          <CardContent className="space-y-4">
            <div className="flex flex-wrap gap-2">
              <Badge variant="outline">Status: {verification.status}</Badge>

              <Badge variant="outline">Fetch: {verification.fetchStatus}</Badge>
            </div>

            <div aria-live="polite">
              {verification.isPending && (
                <div className="space-y-2">
                  <Skeleton className="h-5 w-3/4" />
                  <Skeleton className="h-4 w-1/2" />
                </div>
              )}

              {verification.isError && (
                <p className="text-body text-destructive">Simulated query failure</p>
              )}

              {verification.data && (
                <div className="space-y-2">
                  <p className="text-body text-success">{verification.data.message}</p>

                  <p className="break-all text-caption text-muted-foreground">
                    Fetched at: {verification.data.fetchedAt}
                  </p>
                </div>
              )}
            </div>

            <div className="flex flex-wrap gap-2">
              <Button
                className="min-h-11"
                disabled={verification.isFetching}
                onClick={() => {
                  void verification.refetch()
                }}
              >
                Refetch
              </Button>

              <Button
                variant="outline"
                className="min-h-11"
                disabled={verification.isFetching}
                onClick={() => {
                  void queryClient.invalidateQueries({
                    queryKey: queryKeys.foundation.all,
                  })
                }}
              >
                Invalidate cache
              </Button>

              <Button
                variant="outline"
                className="min-h-11"
                disabled={verification.isFetching}
                onClick={() => setShouldFail(!shouldFail)}
              >
                {shouldFail ? 'Restore success' : 'Simulate error'}
              </Button>
            </div>
          </CardContent>
        </Card>

        <Card className="rounded-xl md:col-span-2">
          <CardHeader>
            <CardTitle>Provider Integration</CardTitle>
            <CardDescription>Theme, notifications and routing</CardDescription>
          </CardHeader>

          <CardContent className="space-y-4">
            <p className="text-body">
              Theme preference: {theme}
              {' | '}
              Active theme: {resolvedTheme}
            </p>

            <div className="flex flex-wrap gap-2">
              <Button
                className="min-h-11"
                onClick={() => toast.success('Provider integration active')}
              >
                Test notification
              </Button>

              <Button asChild variant="outline" className="min-h-11">
                <Link to="/">Return home</Link>
              </Button>

              <Button asChild variant="outline" className="min-h-11">
                <Link to="/foundation">UI components</Link>
              </Button>
            </div>
          </CardContent>
        </Card>
      </div>
    </main>
  )
}
