import { defineConfig } from 'vitest/config'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': { target: process.env.VITE_BACKEND_PROXY_TARGET ?? 'http://127.0.0.1:8080', changeOrigin: false },
      '/v3/api-docs': { target: process.env.VITE_BACKEND_PROXY_TARGET ?? 'http://127.0.0.1:8080', changeOrigin: false },
    },
  },
  build: {
    rolldownOptions: {
      output: {
        codeSplitting: {
          groups: [
            { name: 'react-vendor', test: /node_modules[\\/]react(?:-dom)?|node_modules[\\/]react-router|node_modules[\\/]scheduler/ },
            { name: 'ui-vendor', test: /node_modules[\\/]@mui|node_modules[\\/]@emotion/ },
            { name: 'data-vendor', test: /node_modules[\\/]@tanstack|node_modules[\\/]react-hook-form|node_modules[\\/]zod/ },
            { name: 'i18n-vendor', test: /node_modules[\\/]i18next|node_modules[\\/]react-i18next/ },
          ],
        },
      },
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: './src/test/setup.ts',
    exclude: ['e2e/**', 'node_modules/**', 'dist/**'],
    css: true,
    restoreMocks: true,
  },
})
