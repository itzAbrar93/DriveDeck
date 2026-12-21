import { beforeAll, describe, expect, it } from "vitest";
import pg from "pg";
import { addStaff, code, enabled, makeOrg, phone, publicRegister, service, staffCreate } from "./helpers";
import { ALLOWED_FROM, TARGET, type StaffAction } from "@/lib/queue/lifecycle";

const DB_URL = process.env.PING_TEST_DB_URL ?? "postgresql://postgres:postgres@127.0.0.1:54322/postgres";

describe.skipIf(!enabled)("queue operations", () => {
  let O: Awaited<ReturnType<typeof makeOrg>>;
  let rec: Awaited<ReturnType<typeof addStaff>>;

  beforeAll(async () => {
    O = await makeOrg("business");
    rec = await addStaff(O.owner.client, O.orgId, "receptionist", [O.branch.id]);
    // Short cooldown so tests can ping again.
    await service().from("branches").update({ ping_cooldown_seconds: 5, max_queue_size: 500 }).eq("id", O.branch.id);
  });

  it("simultaneous registrations get unique, gap-free ticket numbers", async () => {
    const N = 40;
    const results = await Promise.all(
      Array.from({ length: N }, (_, i) =>
        i % 2 ? publicRegister(O.branch.public_key) : staffCreate(i % 4 ? O.owner.client : rec.client, O.branch.id).then((data) => ({ data, error: null })),
      ),
    );
    for (const r of results) expect(r.error).toBeNull();
    const nums = results.map((r) => r.data!.ticket_number).sort((a, b) => a - b);
    expect(new Set(nums).size).toBe(N);
    expect(nums[N - 1] - nums[0]).toBe(N - 1);
  });

  it("the same phone cannot hold two active places in one branch", async () => {
    const p = phone();
    const first = await publicRegister(O.branch.public_key, { p_phone: p, p_consent: true });
    expect(first.error).toBeNull();
    const again = await publicRegister(O.branch.public_key, { p_phone: p, p_consent: true });
    expect(code(again.error)).toBe("already_in_queue");
  });

  it("personal details require consent on self-registration", async () => {
    const r = await publicRegister(O.branch.public_key, { p_name: "Sara", p_consent: false });
    expect(code(r.error)).toBe("consent_required");
  });

  it("the queue size limit holds under concurrency", async () => {
    const T = await makeOrg();
    await service().from("branches").update({ max_queue_size: 5 }).eq("id", T.branch.id);
    const results = await Promise.all(Array.from({ length: 12 }, () => publicRegister(T.branch.public_key)));
    expect(results.filter((r) => !r.error).length).toBe(5);
    expect(results.filter((r) => code(r.error) === "queue_full").length).toBe(7);
  });

  it("two staff pinging the same customer at once produce exactly one ping", async () => {
    const s = await staffCreate(O.owner.client, O.branch.id);
    const [a, b] = await Promise.all([
      O.owner.client.rpc("staff_transition", { p_session: s.id, p_action: "ping", p_expected_version: s.version }),
      rec.client.rpc("staff_transition", { p_session: s.id, p_action: "ping", p_expected_version: s.version }),
    ]);
    const ok = [a, b].filter((r) => !r.error);
    expect(ok.length).toBe(1);
    expect(code([a, b].find((r) => r.error)!.error)).toBe("conflict");
    const { data } = await service().from("queue_sessions").select("ping_count, status").eq("id", s.id).single();
    expect(data).toEqual({ ping_count: 1, status: "notified" });
    const { count } = await service().from("queue_events").select("id", { count: "exact", head: true }).eq("session_id", s.id).eq("event_type", "ping");
    expect(count).toBe(1);
  });

  it("ping again is blocked during the cooldown, then allowed", { timeout: 20_000 }, async () => {
    const s = await staffCreate(O.owner.client, O.branch.id);
    const p1 = await O.owner.client.rpc("staff_transition", { p_session: s.id, p_action: "ping", p_expected_version: s.version });
    expect(p1.error).toBeNull();
    const p2 = await O.owner.client.rpc("staff_transition", { p_session: s.id, p_action: "ping", p_expected_version: p1.data.version });
    expect(code(p2.error)).toBe("ping_cooldown");
    await new Promise((r) => setTimeout(r, 5200));
    const p3 = await O.owner.client.rpc("staff_transition", { p_session: s.id, p_action: "ping", p_expected_version: p1.data.version });
    expect(p3.error).toBeNull();
    expect(p3.data.ping_count).toBe(2);
  });

  it("stale versions are rejected (conflicting edits)", async () => {
    const s = await staffCreate(O.owner.client, O.branch.id);
    const e1 = await O.owner.client.rpc("staff_update_session", { p_session: s.id, p_expected_version: s.version, p_name: "A", p_phone: null, p_party: null, p_notes: null });
    expect(e1.error).toBeNull();
    const e2 = await rec.client.rpc("staff_update_session", { p_session: s.id, p_expected_version: s.version, p_name: "B", p_phone: null, p_party: null, p_notes: null });
    expect(code(e2.error)).toBe("conflict");
  });

  it("invalid transitions are refused", async () => {
    const s = await staffCreate(O.owner.client, O.branch.id);
    const r = await O.owner.client.rpc("staff_transition", { p_session: s.id, p_action: "complete", p_expected_version: s.version });
    expect(code(r.error)).toBe("invalid_transition");
    const c = await O.owner.client.rpc("staff_transition", { p_session: s.id, p_action: "cancel", p_expected_version: s.version });
    expect(c.error).toBeNull();
    const again = await O.owner.client.rpc("staff_transition", { p_session: s.id, p_action: "ping", p_expected_version: c.data.version });
    expect(code(again.error)).toBe("invalid_transition");
  });

  it("the UI state machine mirrors the database one", async () => {
    const client = new pg.Client({ connectionString: DB_URL });
    await client.connect();
    try {
      for (const action of Object.keys(ALLOWED_FROM) as StaffAction[]) {
        const { rows } = await client.query("select private.allowed_from($1)::text[] as f, private.target_status($1)::text as t", [action]);
        expect([...rows[0].f].sort(), action).toEqual([...ALLOWED_FROM[action]].sort());
        expect(rows[0].t).toBe(TARGET[action]);
      }
    } finally {
      await client.end();
    }
  });

  it("full lifecycle records timestamps, actor and events", async () => {
    const s = await staffCreate(rec.client, O.branch.id, { p_name: "Life" });
    let v = s.version;
    for (const action of ["ping", "arrive", "complete"]) {
      const r = await rec.client.rpc("staff_transition", { p_session: s.id, p_action: action, p_expected_version: v });
      expect(r.error).toBeNull();
      v = r.data.version;
    }
    const { data } = await service().from("queue_sessions").select("*").eq("id", s.id).single();
    expect(data.status).toBe("completed");
    for (const k of ["created_at", "notified_at", "arrived_at", "completed_at"]) expect(data[k], k).not.toBeNull();
    expect(data.created_by).toBe(rec.id);
    expect(data.last_pinged_by).toBe(rec.id);
    const { data: ev } = await service().from("queue_events").select("event_type, actor_user_id").eq("session_id", s.id).order("created_at");
    expect(ev!.map((e) => e.event_type)).toEqual(["created", "ping", "arrive", "complete"]);
    expect(ev!.slice(1).every((e) => e.actor_user_id === rec.id)).toBe(true);
  });

  it("postpone, no-show and requeue", async () => {
    const s = await staffCreate(O.owner.client, O.branch.id);
    const p = await O.owner.client.rpc("staff_transition", { p_session: s.id, p_action: "postpone", p_expected_version: s.version });
    expect(p.data.status).toBe("postponed");
    const n = await O.owner.client.rpc("staff_transition", { p_session: s.id, p_action: "no_show", p_expected_version: p.data.version });
    expect(n.data.status).toBe("no_show");
    const q = await O.owner.client.rpc("staff_transition", { p_session: s.id, p_action: "requeue", p_expected_version: n.data.version });
    expect(q.data.status).toBe("waiting");
  });

  it("moving a customer to the top changes the order for everyone", async () => {
    const T = await makeOrg();
    const a = await staffCreate(T.owner.client, T.branch.id);
    await staffCreate(T.owner.client, T.branch.id);
    const c = await staffCreate(T.owner.client, T.branch.id);
    const m = await T.owner.client.rpc("staff_move_session", { p_session: c.id, p_direction: "top", p_expected_version: c.version });
    expect(m.error).toBeNull();
    const { data } = await T.owner.client.from("queue_sessions").select("id").eq("branch_id", T.branch.id).eq("status", "waiting").order("sort_key");
    expect(data![0].id).toBe(c.id);
    expect(data![1].id).toBe(a.id);
  });

  it("high-volume activity: 150 registrations and 150 transitions stay consistent", async () => {
    const T = await makeOrg("business");
    await service().from("branches").update({ max_queue_size: 1000, ping_cooldown_seconds: 5 }).eq("id", T.branch.id);
    const regs = await Promise.all(Array.from({ length: 150 }, () => publicRegister(T.branch.public_key)));
    expect(regs.every((r) => !r.error)).toBe(true);
    const ids = regs.map((r) => r.data!.id);
    const pings = await Promise.all(ids.map((id) => T.owner.client.rpc("staff_transition", { p_session: id, p_action: "ping", p_expected_version: 1 })));
    expect(pings.every((r) => !r.error)).toBe(true);
    const { count } = await service().from("queue_sessions").select("id", { count: "exact", head: true }).eq("branch_id", T.branch.id).eq("status", "notified");
    expect(count).toBe(150);
  });
});
