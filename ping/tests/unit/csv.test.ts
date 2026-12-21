import { describe, expect, it } from "vitest";
import { csvCell, csvRow } from "@/lib/csv";

describe("csv", () => {
  it("quotes and escapes", () => {
    expect(csvCell('a "b", c')).toBe('"a ""b"", c"');
    expect(csvCell(null)).toBe('""');
    expect(csvCell(3)).toBe('"3"');
  });
  it("neutralizes formula injection", () => {
    for (const s of ["=HYPERLINK(\"x\")", "+1", "-2+3", "@SUM(A1)", "\t=1", "\r=1"]) expect(csvCell(s).startsWith(`"'`)).toBe(true);
    expect(csvCell("Olaya")).toBe('"Olaya"');
  });
  it("joins rows", () => expect(csvRow(["a", 1, null])).toBe('"a","1",""'));
});
