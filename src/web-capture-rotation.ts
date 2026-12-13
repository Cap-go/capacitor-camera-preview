import type { CaptureRotationDegrees } from './definitions';

export const INVALID_CAPTURE_ROTATION_MESSAGE = 'Invalid rotation: expected 0, 90, -90, or 180';

export function parseCaptureRotation(
  rotation: CaptureRotationDegrees | number | undefined,
): CaptureRotationDegrees | undefined {
  if (rotation === undefined) {
    return undefined;
  }
  if (rotation === 0 || rotation === 90 || rotation === -90 || rotation === 180) {
    return rotation;
  }
  throw new Error(INVALID_CAPTURE_ROTATION_MESSAGE);
}

export function outputSizeForCaptureRotation(
  width: number,
  height: number,
  rotation: CaptureRotationDegrees | undefined,
): { width: number; height: number } {
  if (rotation === 90 || rotation === -90) {
    return { width: height, height: width };
  }
  return { width, height };
}

export function radiansForCaptureRotation(rotation: CaptureRotationDegrees): number {
  return (rotation * Math.PI) / 180;
}
