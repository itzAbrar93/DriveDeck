import { test as base, devices, expect, type Browser, type BrowserContext, type Page } from "@playwright/test";
import { makeOrg, service } from "../integration/helpers";

export { expect };

// Contexts opened by helpers are closed after each test (see the tenant fixture).
const opened: BrowserContext[] = [];

export async function staffPage(browser: Browser, email: string, password: string, branchId: string): Promise<Page> {
  const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 } });
  opened.push(ctx);
  await ctx.addCookies([{ name: "ping_locale", value: "en", url: process.env.PING_E2E_BASE_URL ?? "http://localhost:3000" }]);
  const page = await ctx.newPage();
  page.on("dialog", (d) => d.accept());
  await page.goto("/login");
  await page.fill("#email", email);
  await page.fill("#password", password);
  await page.click("button[type=submit]");
  await page.waitForURL(/\/dashboard/);
  await page.goto(`/dashboard/queue/${branchId}`);
  await expect(page.getByTestId("staff-connection")).toHaveAttribute("data-state", "live");
  return page;
}

export async function guestPage(browser: Browser, iphone = true): Promise<Page> {
  const ctx = await browser.newContext(iphone ? { ...devices["iPhone 13"] } : { ...devices["Pixel 7"] });
  opened.push(ctx);
  await ctx.addCookies([{ name: "ping_locale", value: "en", url: process.env.PING_E2E_BASE_URL ?? "http://localhost:3000" }]);
  return ctx.newPage();
}

export async function joinQueue(guest: Page, branchKey: string, name?: string) {
  await guest.goto(`/q/${branchKey}?src=qr`);
  if (name) {
    await guest.fill("#name", name);
    await guest.check("[data-testid=consent]");
  }
  await guest.click("[data-testid=btn-join]");
  await guest.waitForURL(/\/s\//);
  await expect(guest.getByTestId("connection")).toHaveAttribute("data-state", "live");
  return (await guest.getByTestId("ticket-code").textContent())!.trim();
}

export const card = (staff: Page, ticket: string) => staff.locator(`[data-testid=session-card][data-ticket="${ticket}"]`);

type Tenant = Awaited<ReturnType<typeof makeOrg>>;

export const test = base.extend<{ tenant: Tenant }>({
  // A fresh organization per test keeps tests independent and parallel-safe.
  tenant: async ({}, run) => {
    const t = await makeOrg();
    await service().from("branches").update({ ping_cooldown_seconds: 5 }).eq("id", t.branch.id);
    await run(t);
    await Promise.all(opened.splice(0).map((c) => c.close()));
  },
});
