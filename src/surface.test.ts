import { afterEach, beforeEach, describe, expect, test } from 'bun:test';
import { Window } from 'happy-dom';

const bootstrapWindow = new Window();
globalThis.window = bootstrapWindow as unknown as Window & typeof globalThis.window;
globalThis.document = bootstrapWindow.document;
globalThis.HTMLElement = bootstrapWindow.HTMLElement as unknown as typeof globalThis.HTMLElement;

const { CameraPreviewSurface } = await import('./surface');

describe('CameraPreviewSurface (web fallback)', () => {
  let domWindow: Window;
  let originalNavigator: typeof globalThis.navigator;
  let originalRaf: typeof globalThis.requestAnimationFrame;
  let originalCancelRaf: typeof globalThis.cancelAnimationFrame;

  beforeEach(() => {
    domWindow = new Window();
    globalThis.window = domWindow as unknown as Window & typeof globalThis.window;
    globalThis.document = domWindow.document;
    originalNavigator = globalThis.navigator;
    originalRaf = globalThis.requestAnimationFrame;
    originalCancelRaf = globalThis.cancelAnimationFrame;

    globalThis.requestAnimationFrame = () => 1;
    globalThis.cancelAnimationFrame = () => undefined;
  });

  afterEach(() => {
    globalThis.navigator = originalNavigator;
    globalThis.requestAnimationFrame = originalRaf;
    globalThis.cancelAnimationFrame = originalCancelRaf;
  });

  test('starts with getUserMedia, updates position/zoom/flash, and stops tracks cleanly', async () => {
    const requestedConstraints: MediaStreamConstraints[] = [];
    const appliedConstraints: unknown[] = [];
    let stoppedCount = 0;

    const makeStream = () => {
      const track = {
        stop: () => {
          stoppedCount += 1;
        },
        applyConstraints: async (constraints: unknown) => {
          appliedConstraints.push(constraints);
        },
      };
      const stream = new domWindow.MediaStream();
      Object.defineProperty(stream, 'getTracks', { value: () => [track] });
      Object.defineProperty(stream, 'getVideoTracks', { value: () => [track] });
      return stream as unknown as MediaStream;
    };

    Object.defineProperty(globalThis, 'navigator', {
      configurable: true,
      value: {
        mediaDevices: {
          getUserMedia: async (constraints: MediaStreamConstraints) => {
            requestedConstraints.push(constraints);
            return makeStream();
          },
        },
      },
    });

    const canvas = document.createElement('canvas');
    const surface = new CameraPreviewSurface(canvas, {
      position: 'rear',
      fps: 30,
      width: 640,
      height: 480,
    });

    expect(surface.isRunning).toBe(false);
    expect(surface.position).toBe('rear');
    expect(surface.flashMode).toBe('off');
    expect(surface.zoom).toBe(1);

    await surface.start();
    expect(surface.isRunning).toBe(true);
    expect(requestedConstraints.length).toBe(1);
    expect((requestedConstraints[0].video as MediaTrackConstraints).facingMode).toBe('environment');

    const zoomed = await surface.setZoom(2.5);
    expect(zoomed).toBe(2.5);
    expect(surface.zoom).toBe(2.5);

    const flash = await surface.setFlash('torch');
    expect(flash).toBe('torch');
    expect(surface.flashMode).toBe('torch');
    expect(appliedConstraints.length).toBe(2);

    const flipped = await surface.flip();
    expect(flipped).toBe('front');
    expect(surface.position).toBe('front');
    expect(surface.zoom).toBe(1);
    expect(requestedConstraints.length).toBe(2);
    expect((requestedConstraints[1].video as MediaTrackConstraints).facingMode).toBe('user');
    expect(stoppedCount).toBe(1);

    await surface.stop();
    expect(surface.isRunning).toBe(false);
    expect(stoppedCount).toBe(2);
  });

  test('clamps zoom bounds and surfaces error when getUserMedia is unavailable', async () => {
    const errors: Error[] = [];
    Object.defineProperty(globalThis, 'navigator', {
      configurable: true,
      value: {},
    });

    const canvas = document.createElement('canvas');
    const surface = new CameraPreviewSurface(canvas, {
      onError: (err) => errors.push(err),
    });

    expect(await surface.setZoom(0.2)).toBe(1);
    expect(await surface.setZoom(99)).toBe(10);

    await expect(surface.start()).rejects.toThrow('getUserMedia');
    expect(errors.length).toBe(1);
    expect(surface.isRunning).toBe(false);
  });
});
