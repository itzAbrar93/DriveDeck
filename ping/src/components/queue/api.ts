"use client";

export class ApiError extends Error {
  constructor(public code: string, public status: number, public hint?: string) {
    super(code);
  }
}

export async function api<T = unknown>(url: string, init?: { method?: string; body?: unknown }): Promise<T> {
  let res: Response;
  try {
    res = await fetch(url, {
      method: init?.method ?? (init?.body ? "POST" : "GET"),
      headers: init?.body ? { "Content-Type": "application/json" } : undefined,
      body: init?.body ? JSON.stringify(init.body) : undefined,
      cache: "no-store",
    });
  } catch {
    throw new ApiError("network", 0);
  }
  const json = await res.json().catch(() => ({}));
  if (!res.ok) throw new ApiError(json.error ?? "generic", res.status, json.hint);
  return json as T;
}

export function errorText(errors: Record<string, string>, e: unknown): string {
  if (e instanceof ApiError) {
    if (e.hint === "invalid_phone") return errors.invalid_phone;
    return errors[e.code] ?? errors.generic;
  }
  return errors.generic;
}
