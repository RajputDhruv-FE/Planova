import { Link, isRouteErrorResponse, useRouteError } from 'react-router'
import { AlertTriangle } from 'lucide-react'

import { Button } from '@/components/ui/button'

export default function RouteErrorPage() {
  const error = useRouteError()

  const notFound = isRouteErrorResponse(error) && error.status === 404

  return (
    <main className="grid min-h-screen place-items-center bg-background p-6 text-foreground">
      <section className="max-w-md space-y-4 text-center">
        <AlertTriangle className="mx-auto size-12 text-warning" aria-hidden="true" />

        <h1 className="text-page-heading">
          {notFound ? 'Page not found' : 'Something went wrong'}
        </h1>

        <p className="text-body text-muted-foreground">
          {notFound
            ? 'The requested page could not be found.'
            : 'Planova could not load this page. Please try again.'}
        </p>

        <div className="flex flex-wrap justify-center gap-3">
          <Button className="min-h-11" onClick={() => window.location.reload()}>
            Reload page
          </Button>

          <Button asChild variant="outline" className="min-h-11">
            <Link to="/">Return home</Link>
          </Button>
        </div>
      </section>
    </main>
  )
}
