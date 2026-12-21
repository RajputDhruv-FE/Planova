import { fileURLToPath, URL } from 'node:url'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import { defineConfig } from 'vite'

const backendTarget =
  process.env.PLANOVA_LIVE_TEST === 'true' ? 'http://127.0.0.1:18082' : 'http://localhost:8080'

export default defineConfig({
  plugins: [react(), tailwindcss()],

  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },

  server: {
    host: 'localhost',
    port: 5173,
    strictPort: true,

    proxy: {
      '^/api/v1(?:/|$)': {
        target: backendTarget,
        changeOrigin: true,
      },

      '^/actuator/health$': {
        target: backendTarget,
        changeOrigin: true,
      },
    },
  },
})
