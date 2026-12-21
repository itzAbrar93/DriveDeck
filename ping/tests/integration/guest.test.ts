import { beforeAll, describe, expect, it } from "vitest";
import { code, enabled, makeOrg, nonce, phone, publicRegister, service, staffCreate } from "./helpers";

const GUEST_KEYS = [
  "id", "ticket_code", "status", "version", "customer_name", "party_size", "ping_count", "last_pinged_at",
  "customer_response", "created_at", "position", "ahead", "eta_minutes", "response_timeout_seconds", "alert_sound",
  "branch", "organization",
].sort();

describe.skipIf(!enabled)("guest sessions", () => {
  let O: Awaited<ReturnType<typeof makeOrg>>;
  beforeAll(async () => {
    O = await makeOrg();
    await service().from("branches").update({ ping_cooldown_seconds: 5 }).eq("id", O.branch.id);
  });

  it("a guest sees only their own session, never other customers' details", async () => {
    await staffCreate(O.owner.client, O.branch.id, { p_name: "Other Person", p_phone: phone() });
    const me = await publicRegister(O.branch.public_key, { p_name: "Me", p_phone: phone(), p_consent: true });
    const { data, error } = await service().rpc("guest_get_session", { p_nonce: me.nonce });
    expect(error).toBeNull();
    expect(Object.keys(data).sort()).toEqual(GUEST_KEYS);
    expect(data.customer_name).toBe("Me");
    expect(Object.keys(data.branch).sort()).toEqual(["name", "public_key"]);
    const text = JSON.stringify(data);
    expect(text).not.toContain("Other Person");
    expect(text).not.toMatch(/\+9665/); // not even their own phone number is sent back
    expect(data.position).toBe(data.ahead + 1);
    expect(data.ahead).toBeGreaterThanOrEqual(1);
  });

  it("unknown, revoked and expired links are refused", async () => {
    expect(code((await service().rpc("guest_get_session", { p_nonce: nonce() })).error)).toBe("not_found");
    const r = await publicRegister(O.branch.public_key);
    const s = await O.owner.client.rpc("staff_rotate_link", { p_session: r.data!.id, p_nonce: nonce() });
    expect(s.error).toBeNull();
    expect(code((await service().rpc("guest_get_session", { p_nonce: r.nonce })).error)).toBe("not_found");
    const e = await publicRegister(O.branch.public_key);
    await service().from("queue_sessions").update({ token_expires_at: new Date(Date.now() - 1000).toISOString() }).eq("id", e.data!.id);
    expect(code((await service().rpc("guest_respond", { p_nonce: e.nonce, p_action: "guest_cancel" })).error)).toBe("not_found");
  });

  it("acknowledgement is idempotent and visible to staff", async () => {
    const r = await publicRegister(O.branch.public_key);
    const early = await service().rpc("guest_respond", { p_nonce: r.nonce, p_action: "coming" });
    expect(code(early.error)).toBe("invalid_transition"); // cannot acknowledge before being called
    await O.owner.client.rpc("staff_transition", { p_session: r.data!.id, p_action: "ping", p_expected_version: 1 });
    const a = await service().rpc("guest_respond", { p_nonce: r.nonce, p_action: "coming" });
    const b = await service().rpc("guest_respond", { p_nonce: r.nonce, p_action: "coming" });
    expect(a.data.status).toBe("acknowledged");
    expect(b.error).toBeNull();
    expect(b.data.version).toBe(a.data.version);
    const { data } = await O.owner.client.from("queue_sessions").select("status, customer_response, acknowledged_at").eq("id", r.data!.id).single();
    expect(data!.status).toBe("acknowledged");
    expect(data!.customer_response).toBe("coming");
    expect(data!.acknowledged_at).not.toBeNull();
  });

  it("'I need more time' postpones; the guest can cancel", async () => {
    const r = await publicRegister(O.branch.public_key);
    await O.owner.client.rpc("staff_transition", { p_session: r.data!.id, p_action: "ping", p_expected_version: 1 });
    const m = await service().rpc("guest_respond", { p_nonce: r.nonce, p_action: "more_time" });
    expect(m.data.status).toBe("postponed");
    const c = await service().rpc("guest_respond", { p_nonce: r.nonce, p_action: "guest_cancel" });
    expect(c.data.status).toBe("cancelled");
    const { data } = await service().from("queue_sessions").select("token_expires_at").eq("id", r.data!.id).single();
    expect(new Date(data!.token_expires_at).getTime()).toBeLessThanOrEqual(Date.now() + 2 * 3600e3 + 5000);
  });

  it("unanswered pings are marked no-show after the response timeout", async () => {
    const T = await makeOrg();
    await service().from("branches").update({ response_timeout_seconds: 30, timeout_action: "no_show" }).eq("id", T.branch.id);
    const r = await publicRegister(T.branch.public_key);
    await T.owner.client.rpc("staff_transition", { p_session: r.data!.id, p_action: "ping", p_expected_version: 1 });
    await service().from("queue_sessions").update({ notified_at: new Date(Date.now() - 10 * 60e3).toISOString() }).eq("id", r.data!.id);
    const { error } = await service().rpc("process_response_timeouts");
    expect(error).toBeNull();
    const { data } = await service().from("queue_sessions").select("status").eq("id", r.data!.id).single();
    expect(data!.status).toBe("no_show");
  });

  it("personal data is purged after the retention period", async () => {
    const T = await makeOrg();
    await service().from("organizations").update({ data_retention_days: 1 }).eq("id", T.orgId);
    const r = await publicRegister(T.branch.public_key, { p_name: "Old", p_phone: phone(), p_consent: true });
    await T.owner.client.rpc("staff_transition", { p_session: r.data!.id, p_action: "cancel", p_expected_version: 1 });
    await service().from("queue_sessions").update({ created_at: new Date(Date.now() - 3 * 864e5).toISOString() }).eq("id", r.data!.id);
    await service().rpc("purge_expired_personal_data");
    const { data } = await service().from("queue_sessions").select("customer_name, customer_phone, pii_purged_at, status").eq("id", r.data!.id).single();
    expect(data!.customer_name).toBeNull();
    expect(data!.customer_phone).toBeNull();
    expect(data!.pii_purged_at).not.toBeNull();
    expect(data!.status).toBe("cancelled"); // statistics are kept
  });

  it("public registration rate limiting counts per bucket", async () => {
    const bucket = "test:" + nonce();
    const hits = [];
    for (let i = 0; i < 6; i++) hits.push((await service().rpc("rate_limit_hit", { p_bucket: bucket, p_limit: 5, p_window_seconds: 60 })).data);
    expect(hits.slice(0, 5).every((h) => h.allowed)).toBe(true);
    expect(hits[5].allowed).toBe(false);
  });
});
