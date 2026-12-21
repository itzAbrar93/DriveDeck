import { defineConfig, devices } from "@playwright/test";

// Local credentials for the test stack (never committed). CI provides real environment variables.
try {
  process.loadEnvFile(".env.local");
} catch {}

/**
 * End-to-end tests. Requires the local Supabase stack (`npx supabase start`) and `.env.local`.
 * Starts `next dev` unless PING_E2E_BASE_URL points at an already running server.
 */
const baseURL = process.env.PING_E2E_BASE_URL ?? "http://localhost:3000";

export default defineConfig({
  testDir: "tests/e2e",
  timeout: 60_000,
  expect: { timeout: 15_000 },
  fullyParallel: true,
  workers: 3,
  reporter: [["list"]],
  use: { baseURL, trace: "off", locale: "en-US" },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }],
  webServer: process.env.PING_E2E_BASE_URL
    ? undefined
    : { command: "npx next dev -p 3000", url: `${baseURL}/api/health`, reuseExistingServer: true, timeout: 120_000 },
});
