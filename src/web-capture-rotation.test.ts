import { describe, expect, it } from 'bun:test';

import {
  fitCaptureWithinMaxDimensions,
  INVALID_CAPTURE_ROTATION_MESSAGE,
  outputSizeForCaptureRotation,
  parseCaptureRotation,
  radiansForCaptureRotation,
  scratchMaxDimensionsForRotation,
} from './web-capture-rotation';

describe('parseCaptureRotation', () => {
  it('returns undefined when omitted', () => {
    expect(parseCaptureRotation(undefined)).toBeUndefined();
  });

  it('accepts valid values', () => {
    expect(parseCaptureRotation(0)).toBe(0);
    expect(parseCaptureRotation(90)).toBe(90);
    expect(parseCaptureRotation(-90)).toBe(-90);
    expect(parseCaptureRotation(180)).toBe(180);
  });

  it('rejects invalid values', () => {
    expect(() => parseCaptureRotation(45)).toThrow(INVALID_CAPTURE_ROTATION_MESSAGE);
  });
});

describe('outputSizeForCaptureRotation', () => {
  it('swaps dimensions for quarter turns', () => {
    expect(outputSizeForCaptureRotation(640, 480, 90)).toEqual({ width: 480, height: 640 });
    expect(outputSizeForCaptureRotation(640, 480, -90)).toEqual({ width: 480, height: 640 });
  });

  it('keeps dimensions for 0 and 180', () => {
    expect(outputSizeForCaptureRotation(640, 480, 0)).toEqual({ width: 640, height: 480 });
    expect(outputSizeForCaptureRotation(640, 480, 180)).toEqual({ width: 640, height: 480 });
  });
});

describe('radiansForCaptureRotation', () => {
  it('converts degrees to radians', () => {
    expect(radiansForCaptureRotation(90)).toBeCloseTo(Math.PI / 2);
    expect(radiansForCaptureRotation(-90)).toBeCloseTo(-Math.PI / 2);
  });
});

describe('scratchMaxDimensionsForRotation', () => {
  it('swaps max limits for quarter turns', () => {
    expect(scratchMaxDimensionsForRotation(640, 360, 90)).toEqual({ maxWidth: 360, maxHeight: 640 });
  });
});

describe('fitCaptureWithinMaxDimensions with rotation limits', () => {
  it('keeps rotated output within requested max height', () => {
    const limits = scratchMaxDimensionsForRotation(640, 360, 90);
    const scratch = fitCaptureWithinMaxDimensions(1920, 1080, limits.maxWidth, limits.maxHeight);
    const output = outputSizeForCaptureRotation(scratch.width, scratch.height, 90);
    expect(output.height).toBeLessThanOrEqual(360);
    expect(output.width).toBeLessThanOrEqual(640);
  });
});
