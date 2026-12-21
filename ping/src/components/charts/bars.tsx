/**
 * Single-series bar chart in plain HTML: thin bars with 4px rounded data-ends anchored to the
 * baseline, 2px gaps, recessive axis, hover tooltip per bar, and an accessible table fallback.
 */
export function BarChart({ data, label, valueLabel, height = 160 }: {
  data: { key: string; label: string; value: number }[];
  label: string;
  valueLabel: string;
  height?: number;
}) {
  const max = Math.max(1, ...data.map((d) => d.value));
  return (
    <figure className="space-y-2">
      <div role="img" aria-label={label} className="relative flex items-end gap-[2px] border-b border-border" style={{ height }} dir="ltr">
        {data.map((d) => (
          <div key={d.key} className="group relative flex h-full flex-1 items-end justify-center">
            <div className="w-full max-w-7 rounded-t-[4px] bg-signal transition-opacity group-hover:opacity-80" style={{ height: `${(d.value / max) * 100}%`, minHeight: d.value ? 2 : 0 }} />
            <div className="pointer-events-none absolute bottom-full mb-1 hidden whitespace-nowrap rounded-lg bg-fg px-2 py-1 text-xs text-bg group-hover:block">
              {d.label}: <span className="font-semibold tabular">{d.value}</span>
            </div>
          </div>
        ))}
      </div>
      <div className="flex justify-between text-[11px] text-muted tabular" dir="ltr">
        <span>{data[0]?.label}</span>
        <span>{data[data.length - 1]?.label}</span>
      </div>
      <details className="text-xs text-muted">
        <summary className="cursor-pointer">{valueLabel}</summary>
        <table className="mt-2 w-full tabular"><tbody>{data.map((d) => <tr key={d.key}><td className="py-0.5">{d.label}</td><td className="text-end">{d.value}</td></tr>)}</tbody></table>
      </details>
    </figure>
  );
}
