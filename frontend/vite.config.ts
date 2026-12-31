import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'

const backend = process.env.CAMPUSBRIDGE_API_TARGET ?? 'http://127.0.0.1:8080'

export default defineConfig({
  plugins: [vue(), Components({ dirs: [], resolvers: [ElementPlusResolver({ importStyle: false })], dts: false })],
  optimizeDeps: { include: ['element-plus/es', '@a2ui/lit/v0_9', '@a2ui/web_core/v0_9'] },
  resolve: { alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) } },
  server: {
    port: 5173,
    proxy: {
      '/api/agent/': { target: process.env.CAMPUSBRIDGE_AGENT_TARGET ?? 'http://127.0.0.1:8000', changeOrigin: true },
      '/api': {
        target: backend,
        changeOrigin: true,
        ws: true,
        configure(proxy) {
          proxy.on('proxyReqWs', (upstream, request) => {
            // Spring checks the browser origin against the handshake host.
            const host = request.headers.host
            if (host) upstream.setHeader('host', host)
          })
        }
      }
    }
  }
})
