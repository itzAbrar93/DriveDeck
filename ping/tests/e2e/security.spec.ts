import { expect, test } from "./fixtures";
import { addStaff } from "../integration/helpers";

test("forged and tampered waiting links show the not-found page", async ({ page, tenant }) => {
  void tenant;
  const res = await page.goto("/s/AAAAAAAAAAAAAAAAAAAAAAAA.BBBBBBBBBBBBBBBBBBBBBBBB");
  expect(res!.status()).toBe(200);
  await expect(page.getByTestId("ticket-code")).toHaveCount(0);
  const api = await page.request.get("/api/guest/AAAAAAAAAAAAAAAAAAAAAAAA.BBBBBBBBBBBBBBBBBBBBBBBB");
  expect(api.status()).toBe(404);
});

test("queue APIs require a signed-in staff member and same-origin requests", async ({ request, tenant }) => {
  const r1 = await request.post("/api/sessions", { data: { branchId: tenant.branch.id } });
  expect([401, 403]).toContain(r1.status());
  const r2 = await request.post("/api/sessions", { data: { branchId: tenant.branch.id }, headers: { origin: "https://evil.example" } });
  expect(r2.status()).toBe(403);
});

test("public registration rejects bots (honeypot) and unknown branches", async ({ request, tenant }) => {
  const bot = await request.post("/api/public/register", { data: { branchKey: tenant.branch.public_key, website: "http://spam" } });
  expect(bot.status()).toBeGreaterThanOrEqual(400);
  const unknown = await request.post("/api/public/register", { data: { branchKey: "000000000000000000" } });
  expect(unknown.status()).toBe(404);
});

test("signed-out users are sent to login; receptionists cannot reach admin areas", async ({ browser, page, tenant }) => {
  await page.goto("/dashboard");
  await expect(page).toHaveURL(/\/login/);
  await page.goto("/admin");
  await expect(page).toHaveURL(/\/login/);

  const rec = await addStaff(tenant.owner.client, tenant.orgId, "receptionist", [tenant.branch.id]);
  const ctx = await browser.newContext();
  const p = await ctx.newPage();
  await p.goto("/login");
  await p.fill("#email", rec.email);
  await p.fill("#password", rec.password);
  await p.click("button[type=submit]");
  await p.waitForURL(/\/dashboard/);
  for (const path of ["/admin", "/dashboard/staff", "/dashboard/business", "/dashboard/billing"]) {
    await p.goto(path);
    await expect(p, path).not.toHaveURL(new RegExp(path.replace(/\//g, "\\/") + "$"));
  }
});
