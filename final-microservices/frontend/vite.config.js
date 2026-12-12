import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

// 开发环境：前端 5173，后端统一走 API 网关 8080（auth/product/order/wallet/notify/file 都在网关后面）
// 通过代理避免跨域；生产环境由 Nginx 把 /api 与 /uploads 反代到网关
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    port: 5173,
    open: false,
    // Windows 下某些编辑器/工具用"临时目录+原子写入"保存文件，
    // Vite 的文件监听会因 EBUSY 直接崩溃，这里忽略这些临时目录
    watch: {
      ignored: ['**/.*.tmpdir/**', '**/*.tmp', '**/.git/**']
    },
    proxy: {
      // 所有业务请求 → 网关（网关按路径前缀路由到 8 个微服务）
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      // 商品图片：网关 → file 服务（8105）的静态资源映射
      '/uploads': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  },
  build: {
    outDir: 'dist',
    chunkSizeWarningLimit: 1500
  }
})
