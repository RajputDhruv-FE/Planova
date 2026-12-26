import { useState } from 'react'
import { toast } from 'sonner'
import { CheckCircle2, MoreHorizontal } from 'lucide-react'

import { ThemeSwitcher } from '@/components/common/ThemeSwitcher'
import { useTheme } from '@/hooks/useTheme'

import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Badge } from '@/components/ui/badge'
import { Separator } from '@/components/ui/separator'
import { Skeleton } from '@/components/ui/skeleton'
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip'
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from '@/components/ui/dialog'
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
  SheetTrigger,
} from '@/components/ui/sheet'

export default function FoundationPage() {
  const { theme, resolvedTheme } = useTheme()
  const [projectName, setProjectName] = useState('')

  return (
    <TooltipProvider>
      <main className="min-h-screen bg-background p-4 sm:p-8">
        <div className="mx-auto max-w-5xl space-y-6">
          <header className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <h1 className="text-page-heading text-primary">Planova</h1>
              <p className="text-body text-muted-foreground">AI-Powered Project Management</p>
            </div>

            <ThemeSwitcher />
          </header>

          <Separator />

          <div>
            <h2 className="text-section-heading">UI Component Library</h2>
            <p className="mt-1 text-body text-muted-foreground">
              Preference: {theme} | Active theme: {resolvedTheme}
            </p>
          </div>

          <div className="grid gap-6 md:grid-cols-2">
            <Card className="rounded-xl">
              <CardHeader>
                <CardTitle>Buttons</CardTitle>
                <CardDescription>Standard action variants</CardDescription>
              </CardHeader>

              <CardContent className="flex flex-wrap gap-3">
                <Button className="min-h-11" onClick={() => toast.success('Primary action')}>
                  Primary
                </Button>

                <Button
                  variant="secondary"
                  className="min-h-11"
                  onClick={() => toast.info('Secondary action')}
                >
                  Secondary
                </Button>

                <Button
                  variant="outline"
                  className="min-h-11"
                  onClick={() => toast('Outline action')}
                >
                  Outline
                </Button>

                <Button
                  variant="destructive"
                  className="min-h-11"
                  onClick={() => toast.error('Destructive action preview')}
                >
                  Destructive
                </Button>

                <Button disabled className="min-h-11">
                  Disabled
                </Button>
              </CardContent>
            </Card>

            <Card className="rounded-xl">
              <CardHeader>
                <CardTitle>Form Controls</CardTitle>
                <CardDescription>Input and accessible label</CardDescription>
              </CardHeader>

              <CardContent>
                <form
                  className="space-y-3"
                  onSubmit={(event) => {
                    event.preventDefault()

                    if (!projectName.trim()) {
                      toast.warning('Enter a project name')
                      return
                    }

                    toast.success(`Validated: ${projectName.trim()}`)
                  }}
                >
                  <Label htmlFor="project-name">Project name</Label>

                  <Input
                    id="project-name"
                    className="min-h-11"
                    placeholder="Enter project name"
                    value={projectName}
                    onChange={(event) => setProjectName(event.target.value)}
                  />

                  <Button type="submit" className="min-h-11">
                    Validate input
                  </Button>
                </form>
              </CardContent>
            </Card>

            <Card className="rounded-xl">
              <CardHeader>
                <CardTitle>Status Indicators</CardTitle>
                <CardDescription>Reusable badges</CardDescription>
              </CardHeader>

              <CardContent className="flex flex-wrap gap-2">
                <Badge>Default</Badge>
                <Badge variant="secondary">Secondary</Badge>
                <Badge variant="outline">Outline</Badge>
                <Badge variant="destructive">Error</Badge>
                <Badge variant="outline" className="border-success/30 text-success">
                  Completed
                </Badge>
                <Badge variant="outline" className="border-warning/30 text-warning">
                  Pending
                </Badge>
              </CardContent>
            </Card>

            <Card className="rounded-xl">
              <CardHeader>
                <CardTitle>Loading State</CardTitle>
                <CardDescription>Skeleton placeholders</CardDescription>
              </CardHeader>

              <CardContent>
                <div className="flex items-center gap-4">
                  <Skeleton className="size-12 rounded-full" />
                  <div className="flex-1 space-y-2">
                    <Skeleton className="h-4 w-3/4" />
                    <Skeleton className="h-4 w-1/2" />
                  </div>
                </div>
              </CardContent>
            </Card>

            <Card className="rounded-xl">
              <CardHeader>
                <CardTitle>Interactive Components</CardTitle>
                <CardDescription>Dialog, sheet, dropdown and tooltip</CardDescription>
              </CardHeader>

              <CardContent className="flex flex-wrap gap-3">
                <Dialog>
                  <DialogTrigger asChild>
                    <Button variant="outline" className="min-h-11">
                      Open dialog
                    </Button>
                  </DialogTrigger>
                  <DialogContent>
                    <DialogHeader>
                      <DialogTitle>Planova Dialog</DialogTitle>
                      <DialogDescription>Dialog component verification.</DialogDescription>
                    </DialogHeader>
                    <p className="text-body">This is a temporary demonstration.</p>
                  </DialogContent>
                </Dialog>

                <Sheet>
                  <SheetTrigger asChild>
                    <Button variant="outline" className="min-h-11">
                      Open sheet
                    </Button>
                  </SheetTrigger>
                  <SheetContent>
                    <SheetHeader>
                      <SheetTitle>Planova Sheet</SheetTitle>
                      <SheetDescription>Side panel component verification.</SheetDescription>
                    </SheetHeader>
                  </SheetContent>
                </Sheet>

                <DropdownMenu>
                  <DropdownMenuTrigger asChild>
                    <Button variant="outline" className="min-h-11">
                      <MoreHorizontal aria-hidden="true" />
                      Actions
                    </Button>
                  </DropdownMenuTrigger>
                  <DropdownMenuContent align="start">
                    <DropdownMenuItem onSelect={() => toast.info('View selected')}>
                      View
                    </DropdownMenuItem>
                    <DropdownMenuItem onSelect={() => toast.info('Edit selected')}>
                      Edit
                    </DropdownMenuItem>
                  </DropdownMenuContent>
                </DropdownMenu>

                <Tooltip>
                  <TooltipTrigger asChild>
                    <Button variant="outline" className="min-h-11">
                      Hover or focus
                    </Button>
                  </TooltipTrigger>
                  <TooltipContent>Planova tooltip verification</TooltipContent>
                </Tooltip>
              </CardContent>
            </Card>

            <Card className="rounded-xl">
              <CardHeader>
                <CardTitle>Notifications</CardTitle>
                <CardDescription>Sonner toast variants</CardDescription>
              </CardHeader>

              <CardContent className="flex flex-wrap gap-3">
                <Button
                  variant="outline"
                  className="min-h-11 text-success"
                  onClick={() => toast.success('Operation successful')}
                >
                  Success
                </Button>

                <Button
                  variant="outline"
                  className="min-h-11 text-destructive"
                  onClick={() => toast.error('Operation failed')}
                >
                  Error
                </Button>

                <Button
                  variant="outline"
                  className="min-h-11 text-warning"
                  onClick={() => toast.warning('Attention required')}
                >
                  Warning
                </Button>

                <Button
                  variant="outline"
                  className="min-h-11 text-info"
                  onClick={() => toast.info('Information message')}
                >
                  Information
                </Button>
              </CardContent>
            </Card>
          </div>

          <Separator />

          <footer className="flex items-center gap-2 text-success">
            <CheckCircle2 className="size-5" aria-hidden="true" />
            <span className="text-body">UI foundation verification page</span>
          </footer>
        </div>
      </main>
    </TooltipProvider>
  )
}
