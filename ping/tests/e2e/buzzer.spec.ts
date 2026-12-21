import { card, expect, guestPage, joinQueue, staffPage, test } from "./fixtures";
import { service } from "../integration/helpers";

test("register by QR, staff sees it live, PING reaches only that customer, acknowledgement returns", async ({ browser, tenant }) => {
  const started = new Date().toISOString();
  const staff = await staffPage(browser, tenant.owner.email, tenant.owner.password, tenant.branch.id);
  const g1 = await guestPage(browser);
  const g2 = await guestPage(browser, false);
  const t1 = await joinQueue(g1, tenant.branch.public_key, "Ahmed");
  const t2 = await joinQueue(g2, tenant.branch.public_key);
  expect(t1).not.toBe(t2);
  await expect(g2.getByTestId("position")).toHaveText("2");

  await expect(card(staff, t1)).toBeVisible();
  await expect(card(staff, t2)).toBeVisible();
  await card(staff, t1).getByTestId("btn-ping").click();

  await expect(g1.getByTestId("turn-overlay")).toBeVisible();
  await expect(g1.getByTestId("turn-overlay")).toContainText(/your turn/i);
  // The other customer is not alerted, but moves up.
  await expect(g2.getByTestId("position")).toHaveText("1");
  await expect(g2.getByTestId("turn-overlay")).toHaveCount(0);

  await g1.getByTestId("overlay-coming").click();
  await expect(card(staff, t1)).toHaveAttribute("data-status", "acknowledged");

  // A guest page never contains other customers' details.
  await expect(g2.locator("body")).not.toContainText("Ahmed");

  // The after-ping notification pipeline ran without errors.
  const { data: errors } = await service().from("error_logs").select("message, context").eq("source", "notifications").gte("created_at", started);
  expect(errors).toEqual([]);
});

test("refresh, close and reopen keep the session; ping during a refresh is not lost", async ({ browser, tenant }) => {
  const staff = await staffPage(browser, tenant.owner.email, tenant.owner.password, tenant.branch.id);
  const guest = await guestPage(browser);
  const ticket = await joinQueue(guest, tenant.branch.public_key);
  const url = guest.url();

  await guest.reload();
  await expect(guest.getByTestId("ticket-code")).toHaveText(ticket);

  await guest.close();
  await card(staff, ticket).getByTestId("btn-ping").click();
  await expect(card(staff, ticket)).toHaveAttribute("data-status", "notified");

  const reopened = await guestPage(browser);
  await reopened.goto(url);
  await expect(reopened.getByTestId("ticket-code")).toHaveText(ticket);
  await expect(reopened.getByTestId("turn-overlay")).toBeVisible();
});

test("reconnects after network loss and still receives the PING", async ({ browser, tenant }) => {
  const staff = await staffPage(browser, tenant.owner.email, tenant.owner.password, tenant.branch.id);
  const guest = await guestPage(browser);
  const ticket = await joinQueue(guest, tenant.branch.public_key);

  await guest.context().setOffline(true);
  await card(staff, ticket).getByTestId("btn-ping").click();
  await expect(card(staff, ticket)).toHaveAttribute("data-status", "notified");
  await guest.waitForTimeout(1500);
  await guest.context().setOffline(false);
  await expect(guest.getByTestId("turn-overlay")).toBeVisible({ timeout: 30_000 });
});

test("'I need more time' postpones and staff can ping again after the cooldown", async ({ browser, tenant }) => {
  const staff = await staffPage(browser, tenant.owner.email, tenant.owner.password, tenant.branch.id);
  const guest = await guestPage(browser);
  const ticket = await joinQueue(guest, tenant.branch.public_key);
  await card(staff, ticket).getByTestId("btn-ping").click();
  await guest.getByTestId("overlay-more-time").click();
  await expect(card(staff, ticket)).toHaveAttribute("data-status", "postponed");
  await expect(guest.getByTestId("status")).toHaveAttribute("data-status", "postponed");

  await staff.waitForTimeout(5200);
  await card(staff, ticket).getByTestId("btn-ping").click();
  await expect(guest.getByTestId("turn-overlay")).toBeVisible();
});

test("double-clicking PING sends exactly one ping", async ({ browser, tenant }) => {
  const staff = await staffPage(browser, tenant.owner.email, tenant.owner.password, tenant.branch.id);
  const guest = await guestPage(browser);
  const ticket = await joinQueue(guest, tenant.branch.public_key);
  const btn = card(staff, ticket).getByTestId("btn-ping");
  await btn.dblclick();
  await expect(card(staff, ticket)).toHaveAttribute("data-status", "notified");
  await staff.waitForTimeout(800);
  const { data } = await service().from("queue_sessions").select("ping_count").eq("branch_id", tenant.branch.id).eq("ticket_code", ticket).single();
  expect(data!.ping_count).toBe(1);
});

test("no-show and staff cancel are reflected on the customer's phone", async ({ browser, tenant }) => {
  const staff = await staffPage(browser, tenant.owner.email, tenant.owner.password, tenant.branch.id);
  const g1 = await guestPage(browser);
  const g2 = await guestPage(browser);
  const t1 = await joinQueue(g1, tenant.branch.public_key);
  const t2 = await joinQueue(g2, tenant.branch.public_key);

  await card(staff, t1).getByRole("button", { name: /more/i }).click();
  await staff.getByTestId("menu-no-show").click();
  await expect(g1.getByTestId("status")).toHaveAttribute("data-status", "no_show");

  await card(staff, t2).getByRole("button", { name: /more/i }).click();
  await staff.getByTestId("menu-cancel").click();
  await expect(g2.getByTestId("status")).toHaveAttribute("data-status", "cancelled");
});

test("the customer can leave the queue", async ({ browser, tenant }) => {
  const staff = await staffPage(browser, tenant.owner.email, tenant.owner.password, tenant.branch.id);
  const guest = await guestPage(browser);
  const ticket = await joinQueue(guest, tenant.branch.public_key);
  await guest.getByTestId("btn-leave").click();
  await guest.getByTestId("btn-confirm-leave").click();
  await expect(guest.getByTestId("status")).toHaveAttribute("data-status", "cancelled");
  await expect(card(staff, ticket)).toHaveAttribute("data-status", "cancelled");
});

test("staff can add a walk-in and complete the full cycle", async ({ browser, tenant }) => {
  const staff = await staffPage(browser, tenant.owner.email, tenant.owner.password, tenant.branch.id);
  await staff.getByTestId("btn-quick").click();
  // A quick ticket opens the share dialog (QR code + link) for the customer.
  await expect(staff.getByTestId("share-qr")).toBeVisible();
  const link = await staff.getByTestId("share-url").textContent();
  expect(link).toMatch(/\/s\/[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+/);
  await staff.keyboard.press("Escape");
  const c = staff.locator("[data-testid=session-card][data-status=waiting]").first();
  await expect(c).toBeVisible();
  const ticket = (await c.getAttribute("data-ticket"))!;
  await card(staff, ticket).getByTestId("btn-ping").click();
  await card(staff, ticket).getByTestId("btn-arrive").click();
  await expect(card(staff, ticket)).toHaveAttribute("data-status", "arrived");
  await card(staff, ticket).getByTestId("btn-complete").click();
  await expect(card(staff, ticket)).toHaveAttribute("data-status", "completed");
});
