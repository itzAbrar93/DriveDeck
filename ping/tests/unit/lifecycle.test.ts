import { describe, expect, it } from "vitest";
import { ACTIVE_STATUSES, ALLOWED_FROM, TARGET, TERMINAL_STATUSES, canDo, type StaffAction } from "@/lib/queue/lifecycle";

describe("queue lifecycle", () => {
  it("never leaves a terminal state except requeue from no_show", () => {
    for (const [action, from] of Object.entries(ALLOWED_FROM) as [StaffAction, string[]][]) {
      for (const t of TERMINAL_STATUSES) {
        if (action === "requeue" && t === "no_show") continue;
        expect(from.includes(t), `${action} from ${t}`).toBe(false);
      }
    }
  });
  it("cannot complete a customer who was never called", () => expect(canDo("complete", "waiting")).toBe(false));
  it("can ping again after a ping", () => expect(canDo("ping", "notified")).toBe(true));
  it("requeue returns to waiting", () => expect(TARGET.requeue).toBe("waiting"));
  it("statuses partition into active and terminal", () => {
    expect(new Set([...ACTIVE_STATUSES, ...TERMINAL_STATUSES]).size).toBe(8);
  });
});
