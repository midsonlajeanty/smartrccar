/**
 * What the bench publishes and what it accepts.
 *
 * These shapes mirror `Bench.snapshot()` in simulator/bench.py. They are the
 * one place to change when the telemetry grows a field, which is the rule
 * DT-005 asks for: a channel nobody can watch is a channel nobody can debug.
 */

export const CAR_STATES = [
  "UNSPECIFIED",
  "READY",
  "DRIVING",
  "FAILSAFE",
  "LOW_BATTERY",
  "ERROR",
] as const;

export type CarState = (typeof CAR_STATES)[number];

export interface Telemetry {
  readonly seq: number;
  readonly t_ms: number;
  readonly speed_cms: number;
  readonly battery_mv: number;
  readonly rssi_dbm: number;
  readonly temp_c: number;
  readonly state: CarState;
  readonly rejected_packets: number;
}

export interface Snapshot {
  readonly car: string;
  readonly telemetry: Telemetry | null;
  /** Null until the very first telemetry packet arrives. */
  readonly telemetry_age_ms: number | null;
  readonly control_pps: number;
  readonly telemetry_pps: number;
  /** Measured on a state change we asked for; null until one happens. */
  readonly latency_ms: number | null;
  readonly steering: number;
  readonly throttle: number;
  readonly flags: {
    readonly headlights: boolean;
    readonly horn: boolean;
    readonly estop: boolean;
  };
}

export type Direction = "up" | "down" | "left" | "right";
export type Press = "estop" | "neutral" | "headlights" | "horn";

async function send(body: unknown): Promise<void> {
  try {
    await fetch("/input", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(body),
    });
  } catch {
    // The bench went away. The next snapshot will say so; dropping a key
    // press is better than a wall of errors in the console.
  }
}

export const hold = (directions: Iterable<Direction>): Promise<void> =>
  send({ held: [...directions] });

export const press = (action: Press): Promise<void> => send({ press: action });

/** Subscribes to the bench, and keeps subscribing if it restarts. */
export function watch(onSnapshot: (snapshot: Snapshot) => void): void {
  const source = new EventSource("/events");
  source.onmessage = (event) => onSnapshot(JSON.parse(event.data) as Snapshot);
}
