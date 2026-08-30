import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { resolve } from 'node:path';
import { createReadStream, existsSync, statSync } from 'node:fs';

const legacyWebRoot = resolve(import.meta.dirname, '../doc/nginx-1.18.0/html/hmdp');
const contentTypes = {
  '.css': 'text/css; charset=utf-8',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.gif': 'image/gif',
  '.svg': 'image/svg+xml',
  '.webp': 'image/webp',
  '.ico': 'image/x-icon'
};

function serveLegacyStaticAssets() {
  return {
    name: 'serve-legacy-static-assets',
    configureServer(server) {
      server.middlewares.use((request, response, next) => {
        const pathname = decodeURIComponent((request.url || '').split('?')[0]);
        if (!pathname.startsWith('/css/') && !pathname.startsWith('/imgs/')) return next();
        const absolutePath = resolve(legacyWebRoot, pathname.replace(/^\/+/, ''));
        if (!absolutePath.startsWith(legacyWebRoot) || !existsSync(absolutePath) || !statSync(absolutePath).isFile()) return next();
        const extension = absolutePath.slice(absolutePath.lastIndexOf('.')).toLowerCase();
        response.setHeader('Content-Type', contentTypes[extension] || 'application/octet-stream');
        response.setHeader('Cache-Control', 'no-cache');
        createReadStream(absolutePath).pipe(response);
      });
    }
  };
}

export default defineConfig({
  base: './',
  plugins: [react(), serveLegacyStaticAssets()],
  server: {
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:8083',
        changeOrigin: true,
        rewrite: path => path.replace(/^\/api/, '')
      }
    }
  },
  build: {
    outDir: '../doc/nginx-1.18.0/html/hmdp',
    emptyOutDir: false,
    rollupOptions: {
      input: {
        home: resolve(import.meta.dirname, 'index.html'),
        analytics: resolve(import.meta.dirname, 'analytics.html')
      }
    }
  }
});
