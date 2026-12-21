import type { QueueStatus } from "@/lib/types";

/**
 * Mirror of the database state machine (private.allowed_from) used to decide which buttons to show.
 * The database remains the authority: it re-validates every transition under a row lock.
 */
export type StaffAction = "ping" | "arrive" | "complete" | "no_show" | "postpone" | "requeue" | "cancel";

export const ALLOWED_FROM: Record<StaffAction, QueueStatus[]> = {
  ping: ["waiting", "notified", "acknowledged", "postponed"],
  arrive: ["waiting", "notified", "acknowledged", "postponed"],
  complete: ["notified", "acknowledged", "arrived"],
  no_show: ["waiting", "notified", "acknowledged", "postponed"],
  postpone: ["waiting", "notified", "acknowledged"],
  requeue: ["postponed", "no_show"],
  cancel: ["waiting", "notified", "acknowledged", "postponed", "arrived"],
};

export const TARGET: Record<StaffAction, QueueStatus> = {
  ping: "notified",
  arrive: "arrived",
  complete: "completed",
  no_show: "no_show",
  postpone: "postponed",
  requeue: "waiting",
  cancel: "cancelled",
};

export function canDo(action: StaffAction, status: QueueStatus): boolean {
  return ALLOWED_FROM[action].includes(status);
}

export const ACTIVE_STATUSES: QueueStatus[] = ["waiting", "notified", "acknowledged", "postponed", "arrived"];
export const TERMINAL_STATUSES: QueueStatus[] = ["completed", "cancelled", "no_show"];

export const STATUS_COLOR: Record<QueueStatus, string> = {
  waiting: "bg-st-waiting/12 text-st-waiting",
  notified: "bg-st-notified/12 text-st-notified",
  acknowledged: "bg-st-acknowledged/12 text-st-acknowledged",
  arrived: "bg-st-arrived/12 text-st-arrived",
  completed: "bg-st-completed/12 text-st-completed",
  postponed: "bg-st-postponed/12 text-st-postponed",
  no_show: "bg-st-no-show/12 text-st-no-show",
  cancelled: "bg-st-cancelled/12 text-st-cancelled",
};
