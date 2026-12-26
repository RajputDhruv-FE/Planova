export const queryKeys = {
  workspaces: ['workspaces'] as const,
  profile: ['account', 'profile'] as const,
  foundation: {
    all: ['foundation'] as const,

    verification: () => ['foundation', 'verification'] as const,
  },

  health: {
    all: ['health'] as const,

    backend: () => ['health', 'backend'] as const,
  },
} as const
