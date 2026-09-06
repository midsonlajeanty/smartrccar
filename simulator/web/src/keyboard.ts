/**
 * Turns key events into bench input.
 *
 * Arrows and WASD are held: the bench moves the sticks while a key stays
 * down, and lets them recentre on release, the way a real stick does. The
 * other keys are one-shot presses.
 */

import { hold, press, type Direction, type Press } from "./bench";

const HELD_KEYS: Readonly<Record<string, Direction>> = {
  ArrowUp: "up",
  ArrowDown: "down",
  ArrowLeft: "left",
  ArrowRight: "right",
  w: "up",
  s: "down",
  a: "left",
  d: "right",
};

const PRESSED_KEYS: Readonly<Record<string, Press>> = {
  " ": "estop",
  n: "neutral",
  h: "headlights",
  k: "horn",
};

export function listen(): void {
  const held = new Set<Direction>();

  addEventListener("keydown", (event) => {
    const direction = HELD_KEYS[event.key] ?? HELD_KEYS[event.key.toLowerCase()];
    if (direction !== undefined) {
      event.preventDefault();
      if (!held.has(direction)) {
        held.add(direction);
        void hold(held);
      }
      return;
    }
    const action = PRESSED_KEYS[event.key.toLowerCase()];
    if (action !== undefined) {
      event.preventDefault();
      void press(action);
    }
  });

  addEventListener("keyup", (event) => {
    const direction = HELD_KEYS[event.key] ?? HELD_KEYS[event.key.toLowerCase()];
    if (direction !== undefined) {
      event.preventDefault();
      held.delete(direction);
      void hold(held);
    }
  });

  // Losing focus with a key down would leave the car accelerating on its own.
  addEventListener("blur", () => {
    held.clear();
    void hold(held);
  });
}
