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

/**
 * Maps output max width/height to scratch-canvas limits before a quarter turn is applied.
 */
export function scratchMaxDimensionsForRotation(
  maxWidth: number | undefined,
  maxHeight: number | undefined,
  rotation: CaptureRotationDegrees | undefined,
): { maxWidth?: number; maxHeight?: number } {
  if (rotation === 90 || rotation === -90) {
    return { maxWidth: maxHeight, maxHeight: maxWidth };
  }
  return { maxWidth, maxHeight };
}

export function fitCaptureWithinMaxDimensions(
  sourceWidth: number,
  sourceHeight: number,
  maxWidth?: number,
  maxHeight?: number,
): { width: number; height: number } {
  let width = sourceWidth;
  let height = sourceHeight;
  if (maxWidth === undefined && maxHeight === undefined) {
    return { width, height };
  }

  const originalAspectRatio = sourceWidth / sourceHeight;
  const targetWidth = maxWidth ?? sourceWidth;
  const targetHeight = maxHeight ?? sourceHeight;

  if (maxWidth !== undefined && maxHeight !== undefined) {
    const maxAspectRatio = targetWidth / targetHeight;
    if (originalAspectRatio > maxAspectRatio) {
      width = targetWidth;
      height = targetWidth / originalAspectRatio;
    } else {
      width = targetHeight * originalAspectRatio;
      height = targetHeight;
    }
  } else if (maxWidth !== undefined) {
    width = targetWidth;
    height = targetWidth / originalAspectRatio;
  } else if (maxHeight !== undefined) {
    width = targetHeight * originalAspectRatio;
    height = targetHeight;
  }

  return { width, height };
}

export function radiansForCaptureRotation(rotation: CaptureRotationDegrees): number {
  return (rotation * Math.PI) / 180;
}
