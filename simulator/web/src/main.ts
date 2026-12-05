/**
 * The console of the test bench.
 *
 * It shows everything the phone shows and drives the car from the keyboard,
 * so that during development the phone stays in the drawer and a fault is
 * seen on screen instead of guessed. See docs/DT-005.
 */

import { watch, type Snapshot } from "./bench";
import { listen } from "./keyboard";
import { secondsLeft, watchPairing, type Pairing } from "./pairing";
import { READOUTS } from "./readouts";
import { mountTrack } from "./track";
import { showLatestApp } from "./release";
import "./console.css";

/** Past this, the link is shown as broken rather than merely quiet. */
const STALE_MS = 500;

function element<T extends HTMLElement>(id: string): T {
  const found = document.getElementById(id);
  if (found === null) {
    throw new Error(`the page is missing #${id}`);
  }
  return found as T;
}

function buildReadouts(): Map<string, HTMLElement> {
  const values = new Map<string, HTMLElement>();
  const grid = element("readouts");
  for (const readout of READOUTS) {
    const card = document.createElement("article");
    card.className = "card";
    card.innerHTML =
      `<span class="label">${readout.label}</span>` +
      `<span class="value"><span id="${readout.id}">–</span>` +
      (readout.unit ? `<span class="unit">${readout.unit}</span>` : "") +
      `</span>`;
    grid.append(card);
    values.set(readout.id, element(readout.id));
  }
  return values;
}

function describeLink(snapshot: Snapshot): string {
  if (snapshot.telemetry_age_ms === null) {
    return "aucune télémétrie reçue — la voiture est-elle démarrée ?";
  }
  return `voiture ${snapshot.car} · dernière télémétrie il y a ${snapshot.telemetry_age_ms} ms`;
}

function paintStick(name: string, value: number): void {
  element(`${name}-value`).textContent = String(value);
  const fill = element(`${name}-fill`);
  // The track is centred: a negative value grows to the left of the middle.
  fill.style.left = `${value < 0 ? 50 + value / 2 : 50}%`;
  fill.style.width = `${Math.abs(value) / 2}%`;
}

const PHONE = "(max-width: 699px), (max-height: 499px)";

function start(): void {
  void showLatestApp(element<HTMLAnchorElement>("app-download"), element("app-version"));
  if (matchMedia(PHONE).matches) {
    return;
  }

  const values = buildReadouts();
  const link = element("link");
  const state = element("state");
  listen();
  element<HTMLImageElement>("camera").src = "/stream";
  mountTrack(element<HTMLCanvasElement>("track"), {
    pose: element("track-pose"),
    speed: element("track-speed"),
    distance: element("track-distance"),
  });

  const qr = element<HTMLImageElement>("pairing-qr");
  const code = element("pairing-code");
  const expiry = element("pairing-expiry");
  let screen: Pairing = { code: "", expiresAt: "", pairingUrl: "", attached: false };

  watchPairing((next) => {
    screen = next;
    qr.hidden = !next.attached;
    if (next.attached) {
      qr.src = `/pairing.svg?at=${Date.now()}`;
    }
    code.textContent = next.attached ? next.code : "- - - - - -";
  });

  setInterval(() => {
    expiry.textContent = screen.attached
      ? `expire dans ${secondsLeft(screen.expiresAt)} s`
      : "voiture détachée du serveur";
  }, 500);

  watch((snapshot) => {
    for (const readout of READOUTS) {
      const target = values.get(readout.id);
      if (target !== undefined) {
        target.textContent = readout.read(snapshot);
      }
    }
    state.className = snapshot.telemetry === null ? "" : `state-${snapshot.telemetry.state}`;

    link.textContent = describeLink(snapshot);
    const stale =
      snapshot.telemetry_age_ms === null || snapshot.telemetry_age_ms > STALE_MS;
    link.classList.toggle("broken", stale);

    paintStick("steering", snapshot.steering);
    paintStick("throttle", snapshot.throttle);

    element("flag-headlights").classList.toggle("on", snapshot.flags.headlights);
    element("flag-horn").classList.toggle("on", snapshot.flags.horn);
    element("flag-estop").classList.toggle("on", snapshot.flags.estop);
  });
}

start();
