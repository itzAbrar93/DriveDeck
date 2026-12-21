import { beforeAll, describe, expect, it } from "vitest";

beforeAll(() => {
  process.env.GUEST_TOKEN_SECRET = "unit-test-secret-unit-test-secret-0123456789";
  process.env.NEXT_PUBLIC_APP_URL = "https://ping.example";
});

describe("guest tokens", async () => {
  const { newNonce, tokenForNonce, verifyToken, waitingUrl } = await import("@/lib/tokens");

  it("creates unique, URL-safe nonces with ~144 bits of entropy", () => {
    const set = new Set(Array.from({ length: 2000 }, newNonce));
    expect(set.size).toBe(2000);
    for (const n of set) expect(n).toMatch(/^[A-Za-z0-9_-]{24}$/);
  });

  it("verifies its own tokens and returns the nonce", () => {
    const n = newNonce();
    expect(verifyToken(tokenForNonce(n))).toBe(n);
  });

  it("rejects tampered, truncated, foreign and malformed tokens", () => {
    const n = newNonce();
    const t = tokenForNonce(n);
    const [nonce, mac] = t.split(".");
    const flip = (s: string) => (s[0] === "A" ? "B" : "A") + s.slice(1);
    expect(verifyToken(`${flip(nonce)}.${mac}`)).toBeNull();
    expect(verifyToken(`${nonce}.${flip(mac)}`)).toBeNull();
    expect(verifyToken(`${nonce}.${mac.slice(0, -1)}`)).toBeNull();
    expect(verifyToken(`${newNonce()}.${mac}`)).toBeNull();
    for (const bad of [null, undefined, "", "abc", nonce, `${nonce}.`, `${t}.x`, "../../etc/passwd", "a".repeat(200), `${nonce}.${mac}%00`]) {
      expect(verifyToken(bad as string)).toBeNull();
    }
  });

  it("depends on the server secret", () => {
    const n = newNonce();
    const t = tokenForNonce(n);
    process.env.GUEST_TOKEN_SECRET = "another-secret-another-secret-0123456789abc";
    expect(verifyToken(t)).toBeNull();
    process.env.GUEST_TOKEN_SECRET = "unit-test-secret-unit-test-secret-0123456789";
    expect(verifyToken(t)).toBe(n);
  });

  it("refuses a short secret", () => {
    process.env.GUEST_TOKEN_SECRET = "short";
    expect(() => tokenForNonce(newNonce())).toThrow(/at least 32/);
    process.env.GUEST_TOKEN_SECRET = "unit-test-secret-unit-test-secret-0123456789";
  });

  it("builds waiting URLs on the app origin", () => {
    const n = newNonce();
    expect(waitingUrl(n)).toBe(`https://ping.example/s/${tokenForNonce(n)}`);
  });
});
