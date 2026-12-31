import { afterEach, beforeEach, describe, expect, spyOn, test } from 'bun:test';
import { Window } from 'happy-dom';

const bootstrapWindow = new Window();
globalThis.window = bootstrapWindow as unknown as Window & typeof globalThis.window;
globalThis.document = bootstrapWindow.document;
globalThis.HTMLElement = bootstrapWindow.HTMLElement as unknown as typeof globalThis.HTMLElement;

const { CameraPreviewSurface } = await import('./surface');

describe('CameraPreviewSurface', () => {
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
    const stopped: number[] = [];

    const makeStream = () => {
      const index = stopped.push(0) - 1;
      const track = {
        stop: () => {
          stopped[index] += 1;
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
    expect(appliedConstraints).toEqual([{ advanced: [{ zoom: 2.5 }] }, { advanced: [{ zoom: 2.5 }, { torch: true }] }]);

    const flipped = await surface.flip();
    expect(flipped).toBe('front');
    expect(surface.position).toBe('front');
    expect(surface.zoom).toBe(1);
    expect(requestedConstraints.length).toBe(2);
    expect((requestedConstraints[1].video as MediaTrackConstraints).facingMode).toBe('user');
    expect(stopped).toEqual([1, 0]);
    expect(appliedConstraints[2]).toEqual({ advanced: [{ torch: true }] });

    await surface.setZoom(10);
    await surface.setFlash('off');
    expect(appliedConstraints.at(-1)).toEqual({ advanced: [{ torch: false }, { zoom: 10 }] });

    await surface.stop();
    expect(surface.isRunning).toBe(false);
    expect(stopped).toEqual([1, 1]);
  });

  test('only crops the part of zoom the camera did not apply', async () => {
    let hardwareZoom = 1;
    const track = { getSettings: () => ({ zoom: hardwareZoom }), stop: () => undefined };
    const stream = new domWindow.MediaStream();
    Object.defineProperty(stream, 'getTracks', { value: () => [track] });
    Object.defineProperty(stream, 'getVideoTracks', { value: () => [track] });
    Object.defineProperty(globalThis, 'navigator', {
      configurable: true,
      value: { mediaDevices: { getUserMedia: async () => stream } },
    });
    let draw!: FrameRequestCallback;
    globalThis.requestAnimationFrame = (callback) => {
      draw = callback;
      return 1;
    };
    const widths: number[] = [];
    const canvas = document.createElement('canvas');
    const context = {
      save: () => undefined,
      restore: () => undefined,
      drawImage: (_video: unknown, _left: number, _top: number, width: number) => widths.push(width),
    };
    Object.defineProperty(canvas, 'getContext', { value: () => context });
    const surface = new CameraPreviewSurface(canvas, { width: 640, zoom: 2 });
    const ready = spyOn(domWindow.HTMLVideoElement.prototype, 'play').mockImplementation(async function (
      this: HTMLVideoElement,
    ) {
      Object.defineProperty(this, 'readyState', { value: 2 });
    });
    try {
      await surface.start();
      draw(0);
      hardwareZoom = 2;
      draw(1);
      expect(widths).toEqual([320, 640]);
    } finally {
      ready.mockRestore();
      await surface.stop();
    }
  });

  test('discards late acquisitions and allows retry after a failed flip', async () => {
    let finish!: (stream: MediaStream) => void;
    const pending = new Promise<MediaStream>((resolve) => {
      finish = resolve;
    });
    const stopped = [0, 0, 0];
    const makeStream = (index: number) => {
      const stream = new domWindow.MediaStream();
      Object.defineProperty(stream, 'getTracks', { value: () => [{ stop: () => stopped[index]++ }] });
      return stream as unknown as MediaStream;
    };
    const requests = [
      () => pending,
      () => Promise.resolve(makeStream(1)),
      () => Promise.reject(new Error('busy')),
      () => Promise.resolve(makeStream(2)),
    ];
    Object.defineProperty(globalThis, 'navigator', {
      configurable: true,
      value: { mediaDevices: { getUserMedia: () => requests.shift()!() } },
    });
    const errors: Error[] = [];
    const surface = new CameraPreviewSurface(document.createElement('canvas'), {
      onError: (error) => errors.push(error),
    });
    const first = surface.start();
    await surface.stop();
    await surface.start();
    finish(makeStream(0));
    await first;
    expect(stopped).toEqual([1, 0, 0]);
    await expect(surface.flip()).rejects.toThrow('busy');
    expect(surface.isRunning).toBe(false);
    expect(errors.map((error) => error.message)).toEqual(['busy']);
    await surface.start();
    await surface.stop();
    expect(stopped).toEqual([1, 1, 1]);
  });

  test('uses the script-tag native surface client when available', async () => {
    const { Capacitor } = await import('@capacitor/core');
    const native = spyOn(Capacitor, 'isNativePlatform').mockReturnValue(true);
    const previous = Object.getOwnPropertyDescriptor(globalThis, 'capacitorNativeSurface');
    const calls: string[] = [];
    class ScriptClient {
      async start() {
        calls.push('start');
      }
      async stop() {
        calls.push('stop');
      }
    }
    Object.defineProperty(globalThis, 'capacitorNativeSurface', {
      configurable: true,
      value: { NativeSurfaceClient: ScriptClient },
    });
    try {
      const surface = new CameraPreviewSurface(document.createElement('canvas'));
      await surface.start();
      await surface.stop();
      expect(calls).toEqual(['start', 'stop']);
    } finally {
      native.mockRestore();
      if (previous) Object.defineProperty(globalThis, 'capacitorNativeSurface', previous);
      else Reflect.deleteProperty(globalThis, 'capacitorNativeSurface');
    }
  });

  test('rejects iOS camera denial before starting a native stream and allows retry', async () => {
    const { Capacitor } = await import('@capacitor/core');
    const { NativeSurfaceClient } = await import('@capgo/capacitor-native-surface');
    const { CameraPreviewWeb } = await import('./web');
    const native = spyOn(Capacitor, 'isNativePlatform').mockReturnValue(true);
    const platform = spyOn(Capacitor, 'getPlatform').mockReturnValue('ios');
    const permissions = spyOn(CameraPreviewWeb.prototype, 'requestPermissions')
      .mockResolvedValueOnce({ camera: 'denied' })
      .mockResolvedValueOnce({ camera: 'granted' });
    const start = spyOn(NativeSurfaceClient.prototype, 'start').mockResolvedValue(undefined);
    const stop = spyOn(NativeSurfaceClient.prototype, 'stop').mockResolvedValue(undefined);
    try {
      const surface = new CameraPreviewSurface(document.createElement('canvas'));
      await expect(surface.start()).rejects.toThrow('Grant camera permission');
      expect(permissions).toHaveBeenCalledWith({ disableAudio: true });
      expect(start).not.toHaveBeenCalled();
      expect(surface.isRunning).toBe(false);
      await surface.start();
      expect(start).toHaveBeenCalledTimes(1);
      await surface.stop();
    } finally {
      native.mockRestore();
      platform.mockRestore();
      permissions.mockRestore();
      start.mockRestore();
      stop.mockRestore();
    }
  });

  test('keeps the native preview running when the requested camera is unavailable', async () => {
    const { Capacitor } = await import('@capacitor/core');
    const { NativeSurfaceClient } = await import('@capgo/capacitor-native-surface');
    const native = spyOn(Capacitor, 'isNativePlatform').mockReturnValue(true);
    const start = spyOn(NativeSurfaceClient.prototype, 'start').mockResolvedValue(undefined);
    const stop = spyOn(NativeSurfaceClient.prototype, 'stop').mockResolvedValue(undefined);
    const command = spyOn(NativeSurfaceClient.prototype, 'sendCommand')
      .mockResolvedValueOnce({ result: { error: 'Requested camera is unavailable', recoverable: true } })
      .mockResolvedValueOnce({ result: { position: 'front' } });
    try {
      const surface = new CameraPreviewSurface(document.createElement('canvas'), { position: 'rear' });
      await surface.start();
      await expect(surface.flip()).rejects.toThrow('Requested camera is unavailable');
      expect(surface.isRunning).toBe(true);
      expect(surface.position).toBe('rear');
      expect(stop).not.toHaveBeenCalled();
      expect(await surface.flip()).toBe('front');
      expect(command).toHaveBeenCalledTimes(2);
      await surface.stop();
    } finally {
      native.mockRestore();
      start.mockRestore();
      stop.mockRestore();
      command.mockRestore();
    }
  });

  test('rejects camera input failures on startup and flip and permits immediate retry', async () => {
    const { Capacitor } = await import('@capacitor/core');
    const { NativeSurfaceClient } = await import('@capgo/capacitor-native-surface');
    const native = spyOn(Capacitor, 'isNativePlatform').mockReturnValue(true);
    const start = spyOn(NativeSurfaceClient.prototype, 'start')
      .mockRejectedValueOnce(new Error('Camera input unavailable'))
      .mockResolvedValue(undefined);
    const stop = spyOn(NativeSurfaceClient.prototype, 'stop').mockResolvedValue(undefined);
    const command = spyOn(NativeSurfaceClient.prototype, 'sendCommand').mockResolvedValue({
      result: { error: 'Camera input configuration failed' },
    });
    try {
      const surface = new CameraPreviewSurface(document.createElement('canvas'), { position: 'rear' });
      await expect(surface.start()).rejects.toThrow('Camera input unavailable');
      expect(surface.isRunning).toBe(false);
      await surface.start();
      await expect(surface.flip()).rejects.toThrow('Camera input configuration failed');
      expect(surface.position).toBe('rear');
      expect(surface.isRunning).toBe(false);
      expect(stop).toHaveBeenCalledTimes(2);
      await surface.start();
      expect(surface.isRunning).toBe(true);
      await surface.stop();
    } finally {
      native.mockRestore();
      start.mockRestore();
      stop.mockRestore();
      command.mockRestore();
    }
  });

  test('a rejected native start before worker transfer leaves the canvas reusable', async () => {
    const { Capacitor } = await import('@capacitor/core');
    const { NativeSurfaceClient } = await import('@capgo/capacitor-native-surface');
    const native = spyOn(Capacitor, 'isNativePlatform').mockReturnValue(true);
    const start = spyOn(NativeSurfaceClient.prototype, 'start')
      .mockRejectedValueOnce(new Error('Camera input unavailable'))
      .mockResolvedValue(undefined);
    const stop = spyOn(NativeSurfaceClient.prototype, 'stop').mockResolvedValue(undefined);
    try {
      const surface = new CameraPreviewSurface(document.createElement('canvas'), { useWorker: true });
      await expect(surface.start()).rejects.toThrow('Camera input unavailable');
      await surface.start();
      expect(surface.isRunning).toBe(true);
      await surface.stop();
      await expect(surface.start()).rejects.toThrow('fresh canvas');
    } finally {
      native.mockRestore();
      start.mockRestore();
      stop.mockRestore();
    }
  });

  test('serializes native stop with startup and cleans up rejected starts', async () => {
    const { Capacitor } = await import('@capacitor/core');
    const { NativeSurfaceClient } = await import('@capgo/capacitor-native-surface');
    const platform = spyOn(Capacitor, 'isNativePlatform').mockReturnValue(true);
    let finish!: () => void;
    const pending = new Promise<void>((resolve) => {
      finish = resolve;
    });
    let signalStart!: () => void;
    const started = new Promise<void>((resolve) => {
      signalStart = resolve;
    });
    const start = spyOn(NativeSurfaceClient.prototype, 'start')
      .mockImplementationOnce(() => {
        signalStart();
        return pending;
      })
      .mockRejectedValueOnce(new Error('renderer failed'))
      .mockResolvedValue(undefined);
    const stop = spyOn(NativeSurfaceClient.prototype, 'stop').mockResolvedValue(undefined);
    try {
      const surface = new CameraPreviewSurface(document.createElement('canvas'));
      const starting = surface.start();
      const stopping = surface.stop();
      await started;
      expect(start).toHaveBeenCalledTimes(1);
      expect(stop).toHaveBeenCalledTimes(0);
      finish();
      await Promise.all([starting, stopping]);
      expect(stop).toHaveBeenCalledTimes(1);
      await expect(surface.start()).rejects.toThrow('renderer failed');
      expect(stop).toHaveBeenCalledTimes(2);
      await surface.start();
      await surface.stop();
      expect(stop).toHaveBeenCalledTimes(3);
    } finally {
      platform.mockRestore();
      start.mockRestore();
      stop.mockRestore();
    }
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

test('imports the public entry point without DOM globals', () => {
  // Isolate from happy-dom globals and modules cached by the web tests.
  const result = Bun.spawnSync([
    process.execPath,
    '-e',
    `if (typeof HTMLElement !== 'undefined') throw new Error('Expected no DOM');
     const { CameraPreview, CameraPreviewSurface } = await import('./src/index.ts');
     if (!CameraPreview || !CameraPreviewSurface) throw new Error('Missing exports');`,
  ]);
  expect(result.stderr.toString()).toBe('');
  expect(result.exitCode).toBe(0);
});
