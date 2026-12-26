import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 生产产物由 Gradle 复制进 guild-server-community 的 classpath:/static/admin，
// 页面入口 /admin/ 与 API /api/web 同源；开发时通过 Vite 代理到 8080。
export default defineConfig({
  base: '/admin/',
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://127.0.0.1:8080'
    }
  },
  build: {
    outDir: 'dist',
    chunkSizeWarningLimit: 900
  }
})
