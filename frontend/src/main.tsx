import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'

import '@/styles/globals.css'
import App from '@/App'
import { AppProviders } from '@/app/providers/AppProviders'
import { restoreSession } from '@/api/session'

// A popup can inherit the opener's sessionStorage. Only the original tab may rotate.
if (window.location.pathname !== '/auth/callback') restoreSession()

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <AppProviders>
      <App />
    </AppProviders>
  </StrictMode>,
)
