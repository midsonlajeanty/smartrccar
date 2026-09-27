import { defineConfig } from "vite";

const BENCH = "http://127.0.0.1:8000";

export default defineConfig({
  base: "./",
  build: { outDir: "dist", emptyOutDir: true, target: "es2022" },
  server: {
    port: 5173,
    proxy: {
      "/events": { target: BENCH, changeOrigin: true },
      "/input": { target: BENCH, changeOrigin: true },
      "/world": { target: BENCH, changeOrigin: true },
      "/stream": { target: BENCH, changeOrigin: true },
      "/pairing": { target: BENCH, changeOrigin: true },
    },
  },
});
