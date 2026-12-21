import { describe, expect, it } from "vitest";
import { actionSchema, createSessionSchema, publicRegisterSchema } from "@/lib/validation";

describe("validation", () => {
  it("strips control characters and markup from names", () => {
    const r = createSessionSchema.parse({ branchId: "00000000-0000-4000-8000-000000000000", name: " <b>Sara</b>\u0007 " });
    expect(r.name).toBe("bSara/b");
  });
  it("normalizes phones and rejects bad ones", () => {
    expect(createSessionSchema.parse({ branchId: "00000000-0000-4000-8000-000000000000", phone: "0501234567" }).phone).toBe("+966501234567");
    expect(createSessionSchema.safeParse({ branchId: "00000000-0000-4000-8000-000000000000", phone: "nope" }).success).toBe(false);
  });
  it("rejects a non-uuid branch", () => {
    expect(createSessionSchema.safeParse({ branchId: "1; drop table x" }).success).toBe(false);
  });
  it("rejects unknown actions", () => {
    expect(actionSchema.safeParse({ action: "delete_everything", version: 1 }).success).toBe(false);
  });
  it("allows anonymous public registration", () => {
    expect(publicRegisterSchema.safeParse({ branchKey: "7d76483b4de1e81358" }).success).toBe(true);
  });
});

describe("push subscription", async () => {
  const { pushSubscriptionSchema, guestRespondSchema } = await import("@/lib/validation");
  it("only accepts https endpoints", () => {
    const keys = { p256dh: "x".repeat(20), auth: "y".repeat(10) };
    expect(pushSubscriptionSchema.safeParse({ endpoint: "http://evil.example/x", keys }).success).toBe(false);
    expect(pushSubscriptionSchema.safeParse({ endpoint: "https://fcm.googleapis.com/fcm/send/abc", keys }).success).toBe(true);
  });
  it("limits guest actions", () => {
    expect(guestRespondSchema.safeParse({ action: "complete" }).success).toBe(false);
  });
});
