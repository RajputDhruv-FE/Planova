import { lazy } from 'react'
import { createBrowserRouter } from 'react-router'

import RootLayout from '@/layouts/RootLayout'
import HomePage from '@/routes/HomePage'
import NotFoundPage from '@/routes/NotFoundPage'
import RouteErrorPage from '@/routes/RouteErrorPage'

import { captureInvitation } from '@/features/invitation'

captureInvitation()

export const router = createBrowserRouter([
  {
    path: '/auth/callback',
    Component: lazy(() => import('@/routes/GoogleAuthCallbackPage')),
    errorElement: <RouteErrorPage />,
  },
  {
    path: '/',
    element: <RootLayout />,
    errorElement: <RouteErrorPage />,
    children: [
      {
        index: true,
        element: <HomePage />,
      },
      {
        path: 'invite',
        Component: lazy(() => import('@/routes/InvitationPage')),
      },
      {
        path: 'workspaces',
        Component: lazy(() => import('@/routes/WorkspacesPage')),
      },
      {
        path: 'w/:w/projects',
        Component: lazy(() => import('@/routes/WorkspacesPage')),
      },
      {
        path: 'p/:p',
        Component: lazy(() => import('@/routes/ProjectPage')),
      },
      {
        path: 'p/:p/settings',
        Component: lazy(() => import('@/routes/ProjectPage')),
      },
      {
        path: 'w/:w/members',
        Component: lazy(() => import('@/routes/WorkspacesPage')),
      },
      {
        path: 'w/:w/settings',
        Component: lazy(() => import('@/routes/WorkspacesPage')),
      },
      {
        path: 'profile',
        Component: lazy(() => import('@/routes/ProfilePage')),
      },
      {
        path: 'login',
        Component: lazy(() => import('@/routes/LoginPage')),
      },
      {
        path: 'register',
        Component: lazy(() => import('@/routes/RegisterPage')),
      },
      {
        path: 'foundation',
        Component: lazy(() => import('@/routes/FoundationPage')),
      },
      {
        path: 'foundation/state',
        Component: lazy(() => import('@/routes/StateVerificationPage')),
      },
      {
        path: 'foundation/connectivity',
        Component: lazy(() => import('@/routes/ConnectivityPage')),
      },
      {
        path: '*',
        element: <NotFoundPage />,
      },
    ],
  },
])
