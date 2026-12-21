import "server-only";
import { createHmac, randomBytes, timingSafeEqual } from "node:crypto";
import { serverEnv } from "@/lib/env";

/**
 * Guest waiting-link tokens.
 *
 * token = nonce "." mac, where nonce = 18 random bytes (base64url) and
 * mac = first 18 bytes of HMAC-SHA256(GUEST_TOKEN_SECRET, "ping.guest.v1:" + nonce).
 *
 * Only the nonce is stored in the database. Possessing database rows is not enough to build a link,
 * and every request verifies the MAC in constant time before touching the database.
 */
const VERSION = "ping.guest.v1:";

export function newNonce(): string {
  return randomBytes(18).toString("base64url");
}

function mac(nonce: string): string {
  return createHmac("sha256", serverEnv.guestTokenSecret).update(VERSION + nonce).digest().subarray(0, 18).toString("base64url");
}

export function tokenForNonce(nonce: string): string {
  return `${nonce}.${mac(nonce)}`;
}

/** Returns the nonce if the token is authentic, otherwise null. */
export function verifyToken(token: string | null | undefined): string | null {
  if (!token || token.length > 80) return null;
  const m = /^([A-Za-z0-9_-]{22,64})\.([A-Za-z0-9_-]{20,32})$/.exec(token);
  if (!m) return null;
  const expected = Buffer.from(mac(m[1]));
  const given = Buffer.from(m[2]);
  if (expected.length !== given.length || !timingSafeEqual(expected, given)) return null;
  return m[1];
}

export function waitingUrl(nonce: string): string {
  return `${serverEnv.appUrl}/s/${tokenForNonce(nonce)}`;
}
