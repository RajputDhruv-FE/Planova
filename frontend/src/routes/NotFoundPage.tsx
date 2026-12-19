import { Link } from 'react-router'
import { ArrowLeft } from 'lucide-react'
import { Button } from '@/components/ui/button'

export default function NotFoundPage() {
  return (
    <main className="grid min-h-[70vh] place-items-center p-6">
      <section className="max-w-md space-y-4 text-center">
        <p className="text-6xl font-bold text-primary">404</p>

        <h1 className="text-page-heading">Page not found</h1>

        <p className="text-body text-muted-foreground">
          The page you are looking for does not exist or may have been moved.
        </p>

        <Button asChild className="min-h-11">
          <Link to="/">
            <ArrowLeft className="size-4" aria-hidden="true" />
            Return home
          </Link>
        </Button>
      </section>
    </main>
  )
}
