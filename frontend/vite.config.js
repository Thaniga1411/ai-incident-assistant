import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

export default defineConfig({
  plugins: [react()],
  // During development, API calls go to Spring Boot on port 8080.
  server: { port: 5173, proxy: { "/api": "http://localhost:8080" } },
});
