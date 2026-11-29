
import { defineConfig } from 'vite'
import base from './vite.config'
// Demostración local S14: conserva los servicios normales en 5173 y 8082.
export default defineConfig({ ...base, server: { ...base.server, port: 5174, strictPort: true,
  proxy: { ...base.server?.proxy, '/api/admin': { target: 'http://127.0.0.1:8084', changeOrigin: false } } } })
