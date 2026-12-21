"use client";

/**
 * PING alert sounds, synthesized with the Web Audio API (no audio files to load or cache).
 * Browsers only allow audio after a user gesture: call unlockAudio() from a tap handler.
 */
export type AlertSound = "ping" | "chime" | "pulse" | "bell";

let ctx: AudioContext | null = null;

function getCtx(): AudioContext | null {
  if (typeof window === "undefined") return null;
  if (!ctx) {
    const AC = window.AudioContext || (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
    if (!AC) return null;
    ctx = new AC();
  }
  return ctx;
}

export async function unlockAudio(): Promise<boolean> {
  const c = getCtx();
  if (!c) return false;
  if (c.state !== "running") {
    try {
      await c.resume();
    } catch {
      return false;
    }
  }
  // A silent buffer completes the unlock on older iOS versions.
  const b = c.createBuffer(1, 1, 22050);
  const s = c.createBufferSource();
  s.buffer = b;
  s.connect(c.destination);
  s.start(0);
  return c.state === "running";
}

export function audioReady(): boolean {
  return !!ctx && ctx.state === "running";
}

function tone(c: AudioContext, at: number, freq: number, dur: number, type: OscillatorType, peak = 0.5) {
  const osc = c.createOscillator();
  const gain = c.createGain();
  osc.type = type;
  osc.frequency.setValueAtTime(freq, at);
  gain.gain.setValueAtTime(0.0001, at);
  gain.gain.exponentialRampToValueAtTime(peak, at + 0.012);
  gain.gain.exponentialRampToValueAtTime(0.0001, at + dur);
  osc.connect(gain).connect(c.destination);
  osc.start(at);
  osc.stop(at + dur + 0.05);
}

/** Plays one phrase of the selected sound. Returns its length in seconds. */
export function playSound(sound: AlertSound, volume = 1): number {
  const c = getCtx();
  if (!c || c.state !== "running") return 0;
  const t = c.currentTime + 0.02;
  const v = Math.max(0.05, Math.min(1, volume));
  switch (sound) {
    case "chime":
      tone(c, t, 880, 0.35, "sine", 0.5 * v);
      tone(c, t + 0.18, 1318.5, 0.6, "sine", 0.5 * v);
      return 0.85;
    case "pulse":
      for (let i = 0; i < 3; i++) tone(c, t + i * 0.18, 1046.5, 0.12, "square", 0.18 * v);
      return 0.6;
    case "bell":
      tone(c, t, 659.3, 1.2, "triangle", 0.55 * v);
      tone(c, t, 1318.5, 0.8, "sine", 0.18 * v);
      tone(c, t, 1977, 0.5, "sine", 0.08 * v);
      return 1.2;
    case "ping":
    default:
      tone(c, t, 1567.98, 0.22, "sine", 0.55 * v);
      tone(c, t + 0.11, 2093, 0.45, "sine", 0.4 * v);
      return 0.6;
  }
}

let loop: ReturnType<typeof setInterval> | null = null;

/** Repeats the alert until stopAlert() or maxSeconds. */
export function startAlert(sound: AlertSound, maxSeconds = 45) {
  stopAlert();
  const started = Date.now();
  playSound(sound);
  vibrate();
  loop = setInterval(() => {
    if (Date.now() - started > maxSeconds * 1000) return stopAlert();
    playSound(sound);
    vibrate();
  }, 1800);
}

export function stopAlert() {
  if (loop) clearInterval(loop);
  loop = null;
  if (typeof navigator !== "undefined" && "vibrate" in navigator) navigator.vibrate(0);
}

export function vibrate() {
  // Not supported on iOS Safari; silently ignored there.
  if (typeof navigator !== "undefined" && "vibrate" in navigator) navigator.vibrate([300, 120, 300, 120, 600]);
}
