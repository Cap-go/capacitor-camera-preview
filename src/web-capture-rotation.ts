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
  // A zero (or otherwise falsy) limit means "no limit", as it did before rotation support.
  maxWidth = maxWidth || undefined;
  maxHeight = maxHeight || undefined;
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

/**
 * Canvas sizes are integers; assigning a fractional size truncates it. Use this so draw
 * geometry matches the bitmap that actually gets allocated.
 */
export function canvasSizeFor(size: { width: number; height: number }): { width: number; height: number } {
  return {
    width: Math.max(1, Math.trunc(size.width)),
    height: Math.max(1, Math.trunc(size.height)),
  };
}

export type CanvasMatrix = [number, number, number, number, number, number];

function multiplyMatrix(m: CanvasMatrix, n: CanvasMatrix): CanvasMatrix {
  return [
    m[0] * n[0] + m[2] * n[1],
    m[1] * n[0] + m[3] * n[1],
    m[0] * n[2] + m[2] * n[3],
    m[1] * n[2] + m[3] * n[3],
    m[0] * n[4] + m[2] * n[5] + m[4],
    m[1] * n[4] + m[3] * n[5] + m[5],
  ];
}

function rotationMatrix(rotation: CaptureRotationDegrees | undefined): CanvasMatrix {
  switch (rotation) {
    case 90:
      return [0, 1, -1, 0, 0, 0];
    case -90:
      return [0, -1, 1, 0, 0, 0];
    case 180:
      return [-1, 0, 0, -1, 0, 0];
    default:
      return [1, 0, 0, 1, 0, 0];
  }
}

/**
 * Transform that draws a scratch bitmap (origin at 0,0) onto the output canvas: rotate about the
 * center first, then apply the optional horizontal mirror to the rotated output.
 */
export function captureOutputMatrix(
  scratchWidth: number,
  scratchHeight: number,
  rotation: CaptureRotationDegrees | undefined,
  mirrorHorizontally: boolean,
): CanvasMatrix {
  const output = outputSizeForCaptureRotation(scratchWidth, scratchHeight, rotation);
  const mirror: CanvasMatrix = mirrorHorizontally ? [-1, 0, 0, 1, output.width, 0] : [1, 0, 0, 1, 0, 0];
  const toCenter: CanvasMatrix = [1, 0, 0, 1, output.width / 2, output.height / 2];
  const fromScratchCenter: CanvasMatrix = [1, 0, 0, 1, -scratchWidth / 2, -scratchHeight / 2];
  return multiplyMatrix(mirror, multiplyMatrix(toCenter, multiplyMatrix(rotationMatrix(rotation), fromScratchCenter)));
}
