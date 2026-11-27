// Built integration artifact is explicitly opt-in and loopback-only.
// A normal production build always requires the platform host contract.
export function permitsLocalIntegration(dev: boolean, mode: string, hostname: string): boolean {
  return dev || (mode === 'local-integration' && ['localhost', '127.0.0.1', '[::1]'].includes(hostname));
}
export const localIntegration = permitsLocalIntegration(
  import.meta.env?.DEV ?? false, import.meta.env?.MODE ?? '', typeof location === 'undefined' ? '' : location.hostname,
);
