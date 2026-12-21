import { describe, expect, it } from "vitest";
import { normalizePhone, waDigits } from "@/lib/phone";

describe("normalizePhone", () => {
  it.each([
    ["0501234567", "+966501234567"],
    ["501234567", "+966501234567"],
    ["050 123 4567", "+966501234567"],
    ["+966 50-123-4567", "+966501234567"],
    ["00966501234567", "+966501234567"],
    ["٠٥٠١٢٣٤٥٦٧", "+966501234567"],
    ["۰۵۰۱۲۳۴۵۶۷", "+966501234567"],
    ["+971501234567", "+971501234567"],
    ["+1 (415) 555-0100", "+14155550100"],
  ])("%s -> %s", (input, out) => expect(normalizePhone(input)).toBe(out));

  it("returns null for empty input", () => {
    expect(normalizePhone("")).toBeNull();
    expect(normalizePhone("   ")).toBeNull();
    expect(normalizePhone(null)).toBeNull();
  });

  it("returns undefined for invalid input", () => {
    for (const bad of ["abc", "12", "+0123456789", "05012345678901234", "<script>", "+966 50 abc"]) expect(normalizePhone(bad)).toBeUndefined();
  });

  it("formats digits for wa.me", () => expect(waDigits("+966501234567")).toBe("966501234567"));
});
