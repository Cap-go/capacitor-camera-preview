import { describe, expect, it } from 'bun:test';

import {
  canvasSizeFor,
  captureOutputMatrix,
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

describe('fitCaptureWithinMaxDimensions with zero limits', () => {
  it('ignores zero limits like an omitted limit', () => {
    expect(fitCaptureWithinMaxDimensions(1920, 1080, 0, undefined)).toEqual({ width: 1920, height: 1080 });
    expect(fitCaptureWithinMaxDimensions(1920, 1080, 0, 0)).toEqual({ width: 1920, height: 1080 });
  });

  it('still applies the non-zero limit', () => {
    expect(fitCaptureWithinMaxDimensions(1920, 1080, 0, 540)).toEqual({ width: 960, height: 540 });
  });
});

describe('canvasSizeFor', () => {
  it('truncates fractional sizes to the allocated bitmap size', () => {
    const fitted = fitCaptureWithinMaxDimensions(1920, 1080, 641, undefined);
    expect(fitted.height).toBeCloseTo(360.5625);
    expect(canvasSizeFor(fitted)).toEqual({ width: 641, height: 360 });
  });

  it('never returns an empty canvas', () => {
    expect(canvasSizeFor({ width: 0.4, height: 0.2 })).toEqual({ width: 1, height: 1 });
  });
});

function apply(matrix: ReturnType<typeof captureOutputMatrix>, x: number, y: number): [number, number] {
  return [matrix[0] * x + matrix[2] * y + matrix[4], matrix[1] * x + matrix[3] * y + matrix[5]];
}

function expectPoint(actual: [number, number], expected: [number, number]) {
  expect(actual[0]).toBeCloseTo(expected[0]);
  expect(actual[1]).toBeCloseTo(expected[1]);
}

describe('captureOutputMatrix', () => {
  it('is the identity without rotation or mirror', () => {
    expectPoint(apply(captureOutputMatrix(100, 50, undefined, false), 10, 20), [10, 20]);
  });

  it('draws the scratch bitmap inside the output canvas at 180 degrees with fractional-free sizes', () => {
    const matrix = captureOutputMatrix(641, 360, 180, false);
    expectPoint(apply(matrix, 0, 0), [641, 360]);
    expectPoint(apply(matrix, 641, 360), [0, 0]);
  });

  it('rotates a quarter turn clockwise', () => {
    const matrix = captureOutputMatrix(100, 50, 90, false);
    expectPoint(apply(matrix, 0, 0), [50, 0]);
    expectPoint(apply(matrix, 100, 50), [0, 100]);
  });

  it('rotates a quarter turn counterclockwise', () => {
    const matrix = captureOutputMatrix(100, 50, -90, false);
    expectPoint(apply(matrix, 0, 0), [0, 100]);
  });

  it('mirrors horizontally after rotation, so a quarter turn stays a left-right flip of the output', () => {
    const plain = captureOutputMatrix(100, 50, 90, false);
    const mirrored = captureOutputMatrix(100, 50, 90, true);
    for (const [x, y] of [
      [0, 0],
      [100, 0],
      [30, 40],
    ]) {
      const [px, py] = apply(plain, x, y);
      expectPoint(apply(mirrored, x, y), [50 - px, py]);
    }
  });

  it('mirrors a plain capture horizontally', () => {
    expectPoint(apply(captureOutputMatrix(100, 50, undefined, true), 0, 10), [100, 10]);
  });
});
