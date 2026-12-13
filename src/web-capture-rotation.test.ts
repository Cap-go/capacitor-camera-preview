import { describe, expect, it } from 'bun:test';

import {
  INVALID_CAPTURE_ROTATION_MESSAGE,
  outputSizeForCaptureRotation,
  parseCaptureRotation,
  radiansForCaptureRotation,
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
