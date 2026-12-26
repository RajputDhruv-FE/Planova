import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },

  test: {
    environment: 'node',
    coverage: {
      provider: 'v8',
      enabled: false,
      clean: true,
      reportsDirectory: 'coverage',
      reporter: ['text', 'html', 'json-summary', 'lcov'],
      include: [
        'src/api/client.ts',
        'src/api/errors.ts',
        'src/api/health.ts',
        'src/api/registration.ts',
        'src/app/queryClient.ts',
        'src/app/queryKeys.ts',
        'src/app/store.ts',
        'src/features/preferences/preferencesSlice.ts',
      ],
      thresholds: { perFile: true, statements: 100, branches: 100, functions: 100, lines: 100 },
    },

    include: ['src/**/*.{test,spec}.{ts,tsx}'],

    globals: false,

    isolate: true,

    clearMocks: true,

    restoreMocks: true,

    testTimeout: 5_000,

    hookTimeout: 10_000,
  },
})
