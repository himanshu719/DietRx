import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// In development the proxy forwards /api to Spring Boot, so the browser never hits CORS.
export default defineConfig({
  plugins: [react()],
  server: { port: 5173, proxy: { "/api": "http://localhost:8080" } },
});
