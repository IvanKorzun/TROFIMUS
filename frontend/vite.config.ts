import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import path from "path";

export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: {
      "@": path.resolve(__dirname, "./src"),
    },
  },
  server: {
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true,
        secure: false,
        // Настройки для предотвращения обрывов на длинных запросах (SSE)
        timeout: 0,              // Отключаем таймаут (ждем бесконечно)
        proxyTimeout: 0,         // Отключаем таймаут прокси
        headers: {
          'Connection': 'keep-alive',
          'Cache-Control': 'no-cache',
        },
      }
    }
  }
});