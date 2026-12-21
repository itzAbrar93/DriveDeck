"use client";
import { useActionState, useState } from "react";
import { KeyRound, UserPlus } from "lucide-react";
import { addStaff, updateStaff, sendStaffReset } from "./actions";
import { useDict } from "@/lib/i18n/client";
import type { OrgRole } from "@/lib/types";
import { Card, CardBody, CardHeader, Badge } from "@/components/ui/card";
import { Field, Input, Select } from "@/components/ui/input";
import { Button } from "@/components/ui/button";
import { useToast } from "@/components/ui/toast";

export interface StaffRow { userId: string; name: string | null; email: string | null; role: OrgRole; active: boolean; branches: string[]; isSelf: boolean }

export function StaffManager({ rows, branches, atLimit }: { rows: StaffRow[]; branches: { id: string; name: string }[]; atLimit: boolean }) {
  const d = useDict();
  const toast = useToast();
  const [state, action, pending] = useActionState(addStaff, null);
  const err = (code?: string) => (code ? (d.errors as Record<string, string>)[code] ?? d.errors.generic : null);

  return (
    <>
      <Card>
        <ul className="divide-y divide-border">
          {rows.map((r) => <StaffItem key={r.userId} row={r} branches={branches} onError={(c) => toast(err(c)!, "error")} />)}
        </ul>
      </Card>

      <Card>
        <CardHeader title={d.staff.add} description={d.staff.existingUser} />
        <CardBody>
          {atLimit ? (
            <p className="text-sm text-muted">{d.errors.plan_limit_staff}</p>
          ) : (
            <form action={action} className="grid gap-4 sm:grid-cols-2">
              <Field label={d.auth.fullName} htmlFor="s-name"><Input id="s-name" name="fullName" required maxLength={120} /></Field>
              <Field label={d.common.email} htmlFor="s-email"><Input id="s-email" name="email" type="email" required dir="ltr" /></Field>
              <Field label={d.staff.role} htmlFor="s-role">
                <Select id="s-role" name="role" defaultValue="receptionist">
                  <option value="receptionist">{d.roles.receptionist}</option>
                  <option value="manager">{d.roles.manager}</option>
                </Select>
              </Field>
              <Field label={d.staff.tempPassword} hint={d.staff.tempPasswordHint} htmlFor="s-pass"><Input id="s-pass" name="password" type="text" minLength={8} required dir="ltr" autoComplete="off" /></Field>
              <fieldset className="sm:col-span-2">
                <legend className="mb-2 text-sm font-medium">{d.staff.access}</legend>
                <div className="flex flex-wrap gap-2">
                  {branches.map((b) => (
                    <label key={b.id} className="flex items-center gap-2 rounded-lg border border-border px-3 py-1.5 text-sm">
                      <input type="checkbox" name="branches" value={b.id} defaultChecked={branches.length === 1} className="h-4 w-4 accent-[var(--signal)]" />{b.name}
                    </label>
                  ))}
                </div>
              </fieldset>
              <div className="flex items-center gap-3 sm:col-span-2">
                <Button type="submit" disabled={pending}><UserPlus className="h-4 w-4" />{d.staff.add}</Button>
                {state?.error && <span role="alert" className="text-sm text-st-no-show">{err(state.error)}</span>}
                {state?.ok && <span role="status" className="text-sm text-st-arrived">{d.common.saved}</span>}
              </div>
            </form>
          )}
        </CardBody>
      </Card>
    </>
  );
}

function StaffItem({ row, branches, onError }: { row: StaffRow; branches: { id: string; name: string }[]; onError: (code?: string) => void }) {
  const d = useDict();
  const toast = useToast();
  const [role, setRole] = useState(row.role);
  const [sel, setSel] = useState<string[]>(row.branches);
  const [busy, setBusy] = useState(false);
  const editable = row.role !== "owner" && !row.isSelf;

  async function save(active: boolean) {
    if (role === "owner") return;
    setBusy(true);
    const r = await updateStaff(row.userId, role, sel, active);
    setBusy(false);
    if (r?.error) onError(r.error);
    else toast(d.common.saved, "success");
  }

  return (
    <li className="space-y-3 px-5 py-4">
      <div className="flex flex-wrap items-center gap-3">
        <div className="min-w-0 flex-1">
          <div className="font-semibold">{row.name || row.email} {row.isSelf && <span className="text-sm font-normal text-muted">({d.staff.you})</span>}</div>
          <div className="text-sm text-muted" dir="ltr">{row.email}</div>
        </div>
        {!row.active && <Badge className="bg-st-cancelled/12 text-st-cancelled">{d.common.inactive}</Badge>}
        {editable ? (
          <Select value={role} onChange={(e) => setRole(e.target.value as OrgRole)} className="w-44" aria-label={d.staff.role}>
            <option value="receptionist">{d.roles.receptionist}</option>
            <option value="manager">{d.roles.manager}</option>
          </Select>
        ) : (
          <Badge className="bg-surface-2">{d.roles[row.role]}</Badge>
        )}
      </div>
      {editable && (
        <div className="flex flex-wrap items-center gap-2">
          {branches.map((b) => (
            <label key={b.id} className="flex items-center gap-2 rounded-lg border border-border px-2.5 py-1 text-sm">
              <input type="checkbox" checked={sel.includes(b.id)} onChange={(e) => setSel((s) => (e.target.checked ? [...s, b.id] : s.filter((x) => x !== b.id)))} className="h-4 w-4 accent-[var(--signal)]" />{b.name}
            </label>
          ))}
          <div className="flex-1" />
          {row.email && <Button size="sm" variant="ghost" onClick={async () => { await sendStaffReset(row.email!); toast(d.staff.resetSent, "success"); }}><KeyRound className="h-4 w-4" />{d.staff.sendReset}</Button>}
          {row.active ? (
            <>
              <Button size="sm" variant="outline" onClick={() => save(false)} disabled={busy}>{d.staff.deactivate}</Button>
              <Button size="sm" onClick={() => save(true)} disabled={busy}>{d.common.save}</Button>
            </>
          ) : (
            <Button size="sm" onClick={() => save(true)} disabled={busy}>{d.staff.reactivate}</Button>
          )}
        </div>
      )}
      {row.role === "owner" && <p className="text-xs text-muted">{d.staff.accessAll}</p>}
    </li>
  );
}
