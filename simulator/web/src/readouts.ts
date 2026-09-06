/**
 * The nine figures shown at the top of the console.
 *
 * They are declared as data rather than written out in the HTML, so adding a
 * telemetry field means adding one line here.
 */

import type { Snapshot } from "./bench";

export interface Readout {
  readonly id: string;
  readonly label: string;
  readonly unit?: string;
  readonly read: (snapshot: Snapshot) => string;
}

const MISSING = "–";

const telemetry = (
  read: (telemetry: NonNullable<Snapshot["telemetry"]>) => number | string,
): ((snapshot: Snapshot) => string) => {
  return (snapshot) =>
    snapshot.telemetry === null ? MISSING : String(read(snapshot.telemetry));
};

export const READOUTS: readonly Readout[] = [
  { id: "state", label: "état", read: telemetry((t) => t.state) },
  { id: "speed", label: "vitesse", unit: "cm/s", read: telemetry((t) => t.speed_cms) },
  {
    id: "battery",
    label: "batterie",
    unit: "V",
    read: telemetry((t) => (t.battery_mv / 1000).toFixed(2)),
  },
  { id: "temp", label: "température", unit: "°C", read: telemetry((t) => t.temp_c) },
  { id: "rssi", label: "signal", unit: "dBm", read: telemetry((t) => t.rssi_dbm) },
  {
    id: "rejected",
    label: "paquets rejetés",
    read: telemetry((t) => t.rejected_packets),
  },
  {
    id: "control-pps",
    label: "commandes envoyées",
    unit: "/s",
    read: (snapshot) => String(snapshot.control_pps),
  },
  {
    id: "telemetry-pps",
    label: "télémétrie reçue",
    unit: "/s",
    read: (snapshot) => String(snapshot.telemetry_pps),
  },
  {
    id: "latency",
    label: "latence commande → écho",
    unit: "ms",
    read: (snapshot) =>
      snapshot.latency_ms === null ? MISSING : String(snapshot.latency_ms),
  },
];
