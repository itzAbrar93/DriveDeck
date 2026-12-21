"use client";
import { cn } from "@/lib/utils";

/** Accessible switch that also submits with forms via a hidden input. */
export function Switch({ name, checked, defaultChecked, onChange, label, disabled, id }: {
  name?: string; checked?: boolean; defaultChecked?: boolean; onChange?: (v: boolean) => void; label?: React.ReactNode; disabled?: boolean; id?: string;
}) {
  const controlled = checked !== undefined;
  return (
    <label className={cn("flex items-center justify-between gap-4 py-1.5", disabled && "opacity-60")}>
      {label && <span className="text-sm">{label}</span>}
      <span className="relative inline-flex shrink-0">
        <input
          id={id}
          type="checkbox"
          role="switch"
          name={name}
          value="on"
          className="peer sr-only"
          disabled={disabled}
          {...(controlled ? { checked } : { defaultChecked })}
          onChange={(e) => onChange?.(e.target.checked)}
        />
        <span className="h-6 w-11 rounded-full bg-border transition-colors peer-checked:bg-signal peer-focus-visible:outline-2 peer-focus-visible:outline-ring peer-focus-visible:outline-offset-2" />
        <span className="pointer-events-none absolute top-0.5 start-0.5 h-5 w-5 rounded-full bg-white shadow transition-transform peer-checked:translate-x-5 rtl:peer-checked:-translate-x-5" />
      </span>
    </label>
  );
}
