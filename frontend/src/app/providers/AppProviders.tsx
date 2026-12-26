import type { PropsWithChildren } from 'react'
import { Provider } from 'react-redux'
import { QueryClientProvider } from '@tanstack/react-query'

import { store } from '@/app/store'
import { queryClient } from '@/app/queryClient'
import { ThemeProvider } from './ThemeProvider'
import { Toaster } from '@/components/ui/sonner'

export function AppProviders({ children }: PropsWithChildren) {
  return (
    <ThemeProvider>
      <Provider store={store}>
        <QueryClientProvider client={queryClient}>
          {children}

          <Toaster position="bottom-right" closeButton richColors />
        </QueryClientProvider>
      </Provider>
    </ThemeProvider>
  )
}
