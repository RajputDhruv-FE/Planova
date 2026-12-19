import { useQuery } from '@tanstack/react-query'
import { Activity, AlertCircle, CheckCircle2, RefreshCw, Server } from 'lucide-react'
import { Link } from 'react-router'

import { getBackendHealth } from '@/api/health'
import { normalizeApiError } from '@/api/errors'
import { queryKeys } from '@/app/queryKeys'

import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { Separator } from '@/components/ui/separator'

import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'

export default function ConnectivityPage() {
  const healthQuery = useQuery({
    queryKey: queryKeys.health.backend(),

    queryFn: ({ signal }) => getBackendHealth(signal),
  })

  const health = healthQuery.data

  const normalizedError = healthQuery.isError ? normalizeApiError(healthQuery.error) : null

  const isHealthy = health?.status === 'UP' && !healthQuery.isError

  const connectionDetails = [
    ['Frontend', window.location.origin],
    ['Backend target', 'http://localhost:8080'],
    ['Endpoint', '/actuator/health'],
    ['HTTP client', 'Axios'],
    ['Server state', 'TanStack Query'],
    ['Response validation', 'Zod'],
    ['Request timeout', '30 seconds'],
    ['Automatic polling', 'Disabled'],
  ]

  return (
    <main className="mx-auto max-w-5xl space-y-6 p-6">
      <div className="space-y-2">
        <h1 className="text-page">Backend Connectivity</h1>

        <p className="text-muted-foreground">
          Verify live communication between React and Spring Boot.
        </p>

        <div className="flex flex-wrap gap-3">
          <Link to="/" className="text-sm text-primary hover:underline">
            Home
          </Link>

          <Link to="/foundation" className="text-sm text-primary hover:underline">
            UI Foundation
          </Link>

          <Link to="/foundation/state" className="text-sm text-primary hover:underline">
            State Verification
          </Link>
        </div>
      </div>

      <Card>
        <CardHeader>
          <div className="flex items-center justify-between gap-4">
            <CardTitle className="flex items-center gap-2">
              <Activity className="size-5" />
              Backend Health
            </CardTitle>

            {healthQuery.isFetching ? (
              <Badge variant="secondary">Checking</Badge>
            ) : healthQuery.isError ? (
              <Badge variant="destructive">Error</Badge>
            ) : health ? (
              <Badge variant={isHealthy ? 'default' : 'destructive'}>{health.status}</Badge>
            ) : (
              <Badge variant="secondary">Pending</Badge>
            )}
          </div>

          <CardDescription>Live Spring Boot Actuator response.</CardDescription>
        </CardHeader>

        <CardContent className="space-y-5">
          <div aria-live="polite" aria-busy={healthQuery.isFetching}>
            {healthQuery.isPending && (
              <div className="space-y-3">
                <Skeleton className="h-6 w-48" />
                <Skeleton className="h-4 w-full" />
                <Skeleton className="h-4 w-2/3" />

                <p className="text-sm text-muted-foreground">Connecting to backend...</p>
              </div>
            )}

            {healthQuery.isError && normalizedError && (
              <div
                role="alert"
                className="space-y-3 rounded-lg border border-destructive/30 bg-destructive/5 p-4"
              >
                <div className="flex items-center gap-2 text-destructive">
                  <AlertCircle className="size-5" />

                  <span className="font-semibold">Backend health check failed</span>
                </div>

                <p className="text-sm">{normalizedError.message}</p>

                <p className="text-sm text-muted-foreground">Error type: {normalizedError.kind}</p>

                {normalizedError.status !== undefined && (
                  <p className="text-sm text-muted-foreground">
                    HTTP status: {normalizedError.status}
                  </p>
                )}
              </div>
            )}

            {health && !healthQuery.isError && (
              <div className="space-y-4">
                <div className="flex items-center gap-3">
                  {isHealthy ? (
                    <CheckCircle2 className="size-9 text-success" />
                  ) : (
                    <AlertCircle className="size-9 text-warning" />
                  )}

                  <div>
                    <p className="font-semibold">
                      {isHealthy ? 'Backend is healthy' : 'Backend is not fully healthy'}
                    </p>

                    <p className="text-sm text-muted-foreground">
                      Health endpoint responded successfully.
                    </p>
                  </div>
                </div>

                <Separator />

                <div className="space-y-2">
                  <p className="text-sm font-medium">Health groups</p>

                  {health.groups?.length ? (
                    <div className="flex flex-wrap gap-2">
                      {health.groups.map((group) => (
                        <Badge key={group} variant="outline">
                          {group}
                        </Badge>
                      ))}
                    </div>
                  ) : (
                    <p className="text-sm text-muted-foreground">No health groups reported.</p>
                  )}
                </div>
              </div>
            )}
          </div>

          {healthQuery.dataUpdatedAt > 0 && (
            <>
              <Separator />

              <div className="space-y-1">
                <p className="text-sm font-medium">Last successful response</p>

                <p className="text-sm text-muted-foreground">
                  {new Date(healthQuery.dataUpdatedAt).toLocaleString()}
                </p>
              </div>
            </>
          )}

          <Button
            onClick={() => {
              void healthQuery.refetch()
            }}
            disabled={healthQuery.isFetching}
          >
            <RefreshCw className={healthQuery.isFetching ? 'size-4 animate-spin' : 'size-4'} />

            {healthQuery.isFetching ? 'Checking backend...' : 'Refresh health'}
          </Button>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2">
            <Server className="size-5" />
            Connection Details
          </CardTitle>

          <CardDescription>Local development configuration.</CardDescription>
        </CardHeader>

        <CardContent className="space-y-3">
          {connectionDetails.map(([label, value]) => (
            <div
              key={label}
              className="flex flex-wrap items-center justify-between gap-2 border-b pb-3 last:border-b-0 last:pb-0"
            >
              <span className="text-sm text-muted-foreground">{label}</span>

              <span className="break-all text-sm font-medium">{value}</span>
            </div>
          ))}
        </CardContent>
      </Card>
    </main>
  )
}
