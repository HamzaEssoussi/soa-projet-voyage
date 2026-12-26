import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// En développement (npm run dev), même routage que nginx : aucun CORS nécessaire
const vers = (port, prefixe) => ({
  target: `http://localhost:${port}`,
  rewrite: (chemin) => chemin.replace(prefixe, ''),
})

export default defineConfig({
  plugins: [react()],
  server: {
    port: 3000,
    proxy: {
      '/o/': vers(8080, /^\/o/),
      '/p/': vers(8081, /^\/p/),
      '/h/': vers(8082, /^\/h/),
      '/v/': vers(8083, /^\/v/),
    },
  },
})
