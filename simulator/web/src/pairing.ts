export interface Pairing {
  code: string;
  expiresAt: string;
  pairingUrl: string;
  attached: boolean;
}

const POLL_MS = 3000;
const DETACHED: Pairing = { code: "", expiresAt: "", pairingUrl: "", attached: false };

export function watchPairing(onScreen: (screen: Pairing) => void): void {
  const read = async () => {
    try {
      const answer = await fetch("/pairing", { cache: "no-store" });
      onScreen((await answer.json()) as Pairing);
    } catch {
      onScreen(DETACHED);
    }
  };
  void read();
  setInterval(() => void read(), POLL_MS);
}

export function secondsLeft(expiresAt: string, now: number = Date.now()): number {
  const deadline = Date.parse(expiresAt);
  if (Number.isNaN(deadline)) {
    return 0;
  }
  return Math.max(0, Math.round((deadline - now) / 1000));
}
