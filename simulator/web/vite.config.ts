import { defineConfig } from "vite";

// The console is served by simulator/console.py from dist/, on the same
// origin as the bench. During `bun run dev`, Vite proxies the two bench
// endpoints so the page behaves exactly as it does once built.
const BENCH = "http://127.0.0.1:8000";

export default defineConfig({
  base: "./",
  build: {
    outDir: "dist",
    emptyOutDir: true,
    target: "es2022",
    rollupOptions: {
      input: {
        main: "index.html",
        piste: "piste.html",
      },
    },
  },
  server: {
    port: 5173,
    proxy: {
      "/events": { target: BENCH, changeOrigin: true },
      "/input": { target: BENCH, changeOrigin: true },
    },
  },
});
