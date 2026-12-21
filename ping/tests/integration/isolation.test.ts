import { beforeAll, describe, expect, it } from "vitest";
import { addStaff, anon, code, enabled, makeOrg, makeUser, nonce, publicRegister, service, setPlan, staffCreate } from "./helpers";

describe.skipIf(!enabled)("tenant isolation (RLS + RPC authorization)", () => {
  let A: Awaited<ReturnType<typeof makeOrg>>;
  let B: Awaited<ReturnType<typeof makeOrg>>;
  let sessionB: { id: string; version: number };

  beforeAll(async () => {
    [A, B] = await Promise.all([makeOrg(), makeOrg()]);
    sessionB = await staffCreate(B.owner.client, B.branch.id, { p_name: "Secret Customer", p_phone: "+966500000001" });
  });

  it("an owner sees only their own organization, branches and sessions", async () => {
    const c = A.owner.client;
    const [{ data: orgs }, { data: branches }, { data: sessions }, { data: events }] = await Promise.all([
      c.from("organizations").select("id"),
      c.from("branches").select("id"),
      c.from("queue_sessions").select("id"),
      c.from("queue_events").select("id, organization_id"),
    ]);
    expect(orgs!.map((o) => o.id)).toEqual([A.orgId]);
    expect(branches!.map((b) => b.id)).toEqual([A.branch.id]);
    expect(sessions).toEqual([]);
    expect(events!.every((e) => e.organization_id === A.orgId)).toBe(true);
    const { data: direct } = await c.from("queue_sessions").select("customer_name").eq("id", sessionB.id);
    expect(direct).toEqual([]);
  });

  it("cannot create, change, move or ping another tenant's sessions", async () => {
    const c = A.owner.client;
    const create = await c.rpc("staff_create_session", { p_branch: B.branch.id, p_name: "x", p_phone: null, p_party: null, p_notes: null, p_nonce: nonce() });
    expect(code(create.error)).toBe("forbidden");
    for (const action of ["ping", "cancel", "complete"]) {
      const r = await c.rpc("staff_transition", { p_session: sessionB.id, p_action: action, p_expected_version: sessionB.version });
      expect(code(r.error)).toBe("not_found");
    }
    const edit = await c.rpc("staff_update_session", { p_session: sessionB.id, p_name: "pwned", p_phone: null, p_party: null, p_notes: null, p_expected_version: sessionB.version });
    expect(edit.error).not.toBeNull();
    const move = await c.rpc("staff_move_session", { p_session: sessionB.id, p_direction: "top", p_expected_version: sessionB.version });
    expect(code(move.error)).toBe("not_found");
    const erase = await c.rpc("erase_session_personal_data", { p_session: sessionB.id });
    expect(erase.error).not.toBeNull();
    const { data } = await service().from("queue_sessions").select("status, customer_name").eq("id", sessionB.id).single();
    expect(data).toEqual({ status: "waiting", customer_name: "Secret Customer" });
  });

  it("direct table writes across tenants are refused or affect nothing", async () => {
    const c = A.owner.client;
    const upd = await c.from("branches").update({ name: "pwned" }).eq("id", B.branch.id).select();
    expect(upd.data ?? []).toEqual([]);
    const ins = await c.from("queue_sessions").insert({ organization_id: B.orgId, branch_id: B.branch.id, service_date: "2026-01-01", ticket_number: 999, ticket_code: "X", guest_nonce: nonce(), token_expires_at: new Date().toISOString() });
    expect(ins.error).not.toBeNull();
    const del = await c.from("organizations").delete().eq("id", B.orgId).select();
    expect(del.data ?? []).toEqual([]);
    const { data } = await service().from("branches").select("name").eq("id", B.branch.id).single();
    expect(data!.name).toBe("Main");
  });

  it("anonymous clients read no tenant data and cannot call staff or guest functions", async () => {
    const a = anon();
    for (const t of ["organizations", "branches", "queue_sessions", "queue_events", "notifications", "audit_logs", "subscriptions"]) {
      const { data } = await a.from(t).select("*").limit(5);
      expect(data ?? [], t).toEqual([]);
    }
    expect((await a.rpc("staff_create_session", { p_branch: B.branch.id, p_name: null, p_phone: null, p_party: null, p_notes: null, p_nonce: nonce() })).error).not.toBeNull();
    // Guest and public functions are service-role only: the server verifies the HMAC token first.
    expect((await a.rpc("public_register", { p_branch_key: B.branch.public_key, p_name: null, p_phone: null, p_party: null, p_consent: false, p_nonce: nonce(), p_source: "qr" })).error).not.toBeNull();
    expect((await a.rpc("guest_get_session", { p_nonce: "x".repeat(24) })).error).not.toBeNull();
  });

  it("guest_nonce is not readable by staff (column privileges)", async () => {
    const { error } = await B.owner.client.from("queue_sessions").select("guest_nonce").eq("id", sessionB.id);
    expect(error).not.toBeNull();
  });

  it("normal users cannot use platform administration", async () => {
    const c = A.owner.client;
    expect(code((await c.rpc("admin_set_org_status", { p_org: B.orgId, p_status: "suspended", p_reason: "x" })).error)).toBe("forbidden");
    expect((await c.rpc("admin_platform_stats")).error).not.toBeNull();
    expect((await c.rpc("admin_set_setting", { p_key: "self_signup_enabled", p_value: false })).error).not.toBeNull();
    expect((await c.from("platform_admins").insert({ user_id: A.owner.id })).error).not.toBeNull();
    const { data } = await c.from("subscriptions").update({ status: "active" }).eq("organization_id", A.orgId).select();
    expect(data ?? []).toEqual([]);
  });

  it("an owner cannot add themselves to another tenant", async () => {
    const r = await A.owner.client.rpc("upsert_staff_member", { p_org: B.orgId, p_user: A.owner.id, p_role: "manager", p_branch_ids: [], p_active: true });
    expect(code(r.error)).toBe("forbidden");
    const m = await A.owner.client.from("organization_memberships").insert({ organization_id: B.orgId, user_id: A.owner.id, role: "owner" });
    expect(m.error).not.toBeNull();
  });

  it("a user with no membership sees nothing", async () => {
    const u = await makeUser("stranger");
    const { data } = await u.client.from("queue_sessions").select("id");
    expect(data).toEqual([]);
  });

  it("a second organization per owner is refused", async () => {
    const r = await A.owner.client.rpc("create_organization", { p_name: "Second", p_slug: "t2-" + Date.now(), p_branch_name: "x", p_locale: "en" });
    expect(code(r.error)).toBe("already_has_organization");
  });

  describe("branch-level access", () => {
    let O: Awaited<ReturnType<typeof makeOrg>>;
    let branch2: string;
    let rec: Awaited<ReturnType<typeof addStaff>>;
    let mgr: Awaited<ReturnType<typeof addStaff>>;

    beforeAll(async () => {
      O = await makeOrg("business");
      const { data, error } = await O.owner.client.rpc("create_branch", { p_org: O.orgId, p_name: "Second" });
      if (error) throw error;
      branch2 = data;
      rec = await addStaff(O.owner.client, O.orgId, "receptionist", [O.branch.id]);
      mgr = await addStaff(O.owner.client, O.orgId, "manager", [branch2]);
      await staffCreate(O.owner.client, O.branch.id);
      await staffCreate(O.owner.client, branch2);
    });

    it("a receptionist sees and operates only assigned branches", async () => {
      const { data: b } = await rec.client.from("branches").select("id");
      expect(b!.map((x) => x.id)).toEqual([O.branch.id]);
      const { data: s } = await rec.client.from("queue_sessions").select("branch_id");
      expect(s!.length).toBeGreaterThan(0);
      expect(s!.every((x) => x.branch_id === O.branch.id)).toBe(true);
      const r = await rec.client.rpc("staff_create_session", { p_branch: branch2, p_name: null, p_phone: null, p_party: null, p_notes: null, p_nonce: nonce() });
      expect(code(r.error)).toBe("forbidden");
    });

    it("a receptionist cannot change branch settings or staff", async () => {
      const upd = await rec.client.from("branches").update({ max_queue_size: 1 }).eq("id", O.branch.id).select();
      expect(upd.data ?? []).toEqual([]);
      const r = await rec.client.rpc("upsert_staff_member", { p_org: O.orgId, p_user: mgr.id, p_role: "receptionist", p_branch_ids: [], p_active: false });
      expect(code(r.error)).toBe("forbidden");
    });

    it("a branch manager manages only their branch", async () => {
      const own = await mgr.client.from("branches").update({ max_queue_size: 150 }).eq("id", branch2).select("id");
      expect(own.data?.length).toBe(1);
      const other = await mgr.client.from("branches").update({ max_queue_size: 1 }).eq("id", O.branch.id).select("id");
      expect(other.data ?? []).toEqual([]);
    });

    it("deactivated staff lose access immediately", async () => {
      const extra = await addStaff(O.owner.client, O.orgId, "receptionist", [O.branch.id]);
      expect((await extra.client.from("queue_sessions").select("id")).data!.length).toBeGreaterThan(0);
      await O.owner.client.rpc("upsert_staff_member", { p_org: O.orgId, p_user: extra.id, p_role: "receptionist", p_branch_ids: [O.branch.id], p_active: false });
      expect((await extra.client.from("queue_sessions").select("id")).data).toEqual([]);
      const r = await extra.client.rpc("staff_create_session", { p_branch: O.branch.id, p_name: null, p_phone: null, p_party: null, p_notes: null, p_nonce: nonce() });
      expect(code(r.error)).toBe("forbidden");
    });
  });

  describe("plan limits and account status", () => {
    it("trial plan allows one branch", async () => {
      const T = await makeOrg();
      const r = await T.owner.client.rpc("create_branch", { p_org: T.orgId, p_name: "Two" });
      expect(code(r.error)).toBe("plan_limit_branches");
    });

    it("staff accounts are limited by plan", async () => {
      const T = await makeOrg();
      const { data: plan } = await service().from("subscription_plans").select("max_staff").eq("code", "trial").single();
      // The owner counts as one seat.
      for (let i = 1; i < plan!.max_staff; i++) await addStaff(T.owner.client, T.orgId, "receptionist", [T.branch.id]);
      await expect(addStaff(T.owner.client, T.orgId, "receptionist", [T.branch.id])).rejects.toMatchObject({ message: "plan_limit_staff" });
    });

    it("suspended and expired accounts cannot operate queues", async () => {
      const T = await makeOrg();
      const s = await staffCreate(T.owner.client, T.branch.id);
      await service().from("organizations").update({ status: "suspended" }).eq("id", T.orgId);
      expect(code((await T.owner.client.rpc("staff_transition", { p_session: s.id, p_action: "ping", p_expected_version: s.version })).error)).toBe("org_suspended");
      expect(code((await publicRegister(T.branch.public_key)).error)).toBe("org_suspended");
      await service().from("organizations").update({ status: "active" }).eq("id", T.orgId);
      await setPlan(T.orgId, "starter");
      await service().from("subscriptions").update({ status: "active", current_period_end: new Date(Date.now() - 60 * 864e5).toISOString(), grace_period_ends_at: new Date(Date.now() - 864e5).toISOString() }).eq("organization_id", T.orgId);
      expect(code((await T.owner.client.rpc("staff_transition", { p_session: s.id, p_action: "ping", p_expected_version: s.version })).error)).toBe("subscription_inactive");
    });
  });
});
