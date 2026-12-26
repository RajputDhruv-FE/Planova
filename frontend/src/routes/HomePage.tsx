import { Link } from 'react-router'
import { ArrowRight, CheckCircle2 } from 'lucide-react'

import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { ThemeSwitcher } from '@/components/common/ThemeSwitcher'

export default function HomePage() {
  return (
    <main className="mx-auto max-w-4xl space-y-6 px-4 py-10 sm:px-8">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-page-heading">Welcome to Planova</h1>
          <p className="mt-2 text-body text-muted-foreground">AI-Powered Project Management</p>
        </div>

        <ThemeSwitcher />
      </div>

      <Card className="rounded-xl">
        <CardHeader>
          <CardTitle>Frontend Foundation</CardTitle>
          <CardDescription>Development and architecture verification</CardDescription>
        </CardHeader>

        <CardContent className="space-y-5">
          <div className="space-y-3">
            {[
              'React and TypeScript',
              'Tailwind CSS and shadcn/ui',
              'Light, dark and system themes',
              'React Router navigation',
            ].map((item) => (
              <div key={item} className="flex items-center gap-2 text-body">
                <CheckCircle2 className="size-5 text-success" aria-hidden="true" />
                {item}
              </div>
            ))}
          </div>

          <Button asChild className="min-h-11">
            <Link to="/foundation">
              Explore UI components
              <ArrowRight className="size-4" aria-hidden="true" />
            </Link>
          </Button>
        </CardContent>
      </Card>
    </main>
  )
}
