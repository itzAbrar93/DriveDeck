import type { SVGProps } from "react";

/**
 * PING brand symbol: a signal dot emitting two arcs inside a rounded tile.
 * The dot is the customer; the arcs are the "ping" travelling to them.
 */
export function PingSymbol({ title = "PING", tile = true, ...props }: SVGProps<SVGSVGElement> & { title?: string; tile?: boolean }) {
  return (
    <svg viewBox="0 0 64 64" role="img" aria-label={title} {...props}>
      {tile && <rect width="64" height="64" rx="16" fill="#0E1116" />}
      <circle cx="21" cy="43" r="7" fill="#FF5A1F" />
      <path d="M21 27a16 16 0 0 1 16 16" fill="none" stroke="#FF5A1F" strokeWidth="6" strokeLinecap="round" />
      <path d="M21 15a28 28 0 0 1 28 28" fill="none" stroke="#FF5A1F" strokeWidth="6" strokeLinecap="round" opacity="0.55" />
    </svg>
  );
}

/** Original geometric "ping" wordmark; the tittle of the i is the signal dot. Inherits text colour. */
export function PingWordmark({ title = "PING", ...props }: SVGProps<SVGSVGElement> & { title?: string }) {
  return (
    <svg viewBox="0 0 150 70" role="img" aria-label={title} {...props}>
      <g fill="none" stroke="currentColor" strokeWidth="9" strokeLinecap="round" strokeLinejoin="round">
        <path d="M9 24v40" />
        <circle cx="24" cy="38" r="14" />
        <path d="M53 26v24" />
        <path d="M71 50V38a14 14 0 0 1 28 0v12" />
        <circle cx="126" cy="38" r="14" />
        <path d="M140 24v28a14 14 0 0 1-14 14h-6" />
      </g>
      <circle cx="53" cy="10" r="7" fill="#FF5A1F" />
    </svg>
  );
}

export function PingLogo({ className = "", size = 28 }: { className?: string; size?: number }) {
  return (
    <span className={`inline-flex items-center gap-2 ${className}`} dir="ltr">
      <PingSymbol width={size} height={size} />
      <PingWordmark height={size * 0.82} width={size * 1.76} aria-hidden title="" />
    </span>
  );
}
