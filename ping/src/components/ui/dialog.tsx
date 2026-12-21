"use client";
import { useEffect, useRef } from "react";
import { X } from "lucide-react";
import { cn } from "@/lib/utils";

/** Modal built on the native <dialog> element (focus trapping and Esc handling for free). */
export function Dialog({ open, onClose, title, children, className, wide }: {
  open: boolean; onClose: () => void; title: React.ReactNode; children: React.ReactNode; className?: string; wide?: boolean;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const d = ref.current;
    if (!d) return;
    if (open && !d.open) d.showModal();
    if (!open && d.open) d.close();
  }, [open]);
  return (
    <dialog
      ref={ref}
      onClose={onClose}
      onClick={(e) => { if (e.target === ref.current) onClose(); }}
      className={cn(
        "m-auto w-[calc(100%-2rem)] rounded-2xl border border-border bg-surface p-0 text-fg shadow-2xl backdrop:bg-black/50",
        wide ? "max-w-2xl" : "max-w-md",
        className,
      )}
    >
      {open && (
        <div>
          <div className="flex items-center justify-between border-b border-border px-5 py-3.5">
            <h2 className="text-lg font-semibold">{title}</h2>
            <button type="button" onClick={onClose} className="rounded-lg p-1.5 hover:bg-surface-2" aria-label="Close">
              <X className="h-5 w-5" />
            </button>
          </div>
          <div className="p-5">{children}</div>
        </div>
      )}
    </dialog>
  );
}
