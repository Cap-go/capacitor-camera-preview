import { Capacitor } from '@capacitor/core';
import type { NativeSurfaceClient, SurfaceTelemetry } from '@capgo/capacitor-native-surface';

import type { CameraPreviewSurfaceRenderingOptions } from './definitions';
import { CameraPreview } from './plugin';

export type CameraPreviewSurfacePosition = 'rear' | 'front';

export type CameraPreviewSurfaceFlashMode = 'off' | 'on' | 'auto' | 'torch';

export interface CameraPreviewSurfaceOptions extends CameraPreviewSurfaceRenderingOptions {
  /**
   * Camera facing direction.
   *
   * @default 'rear'
   */
  position?: CameraPreviewSurfacePosition;
  /**
   * Requested output width in physical pixels (even-aligned by the native encoder).
   */
  width?: number;
  /**
   * Requested output height in physical pixels (even-aligned by the native encoder).
   */
  height?: number;
  /**
   * Target frames per second (up to 60/120 depending on device).
   *
   * @default 60
   */
  fps?: number;
  /**
   * Target hardware H.264 bitrate in bits per second.
   *
   * @default 12000000
   */
  bitrate?: number;
  /**
   * Initial flash/torch mode.
   *
   * @default 'off'
   */
  flashMode?: CameraPreviewSurfaceFlashMode;
  /**
   * Initial optical/digital zoom factor (`>= 1`).
   *
   * @default 1
   */
  zoom?: number;
  /**
   * Optional custom surface identifier.
   */
  surfaceId?: string;
  /**
   * Forward pointer/pinch events on the canvas to the native camera producer (tap-to-focus & pinch-to-zoom).
   *
   * @default true
   */
  forwardInput?: boolean;
  /**
   * Automatically send resize packets on canvas CSS resize. Defaults to `false` so native camera
   * buffer dimensions stay stable unless orientation changes.
   *
   * @default false
   */
  autoResize?: boolean;
  /**
   * Extra producer options forwarded to native `CameraPreviewSurfaceProducer`.
   */
  options?: Record<string, string>;
  /**
   * Called ~2x/sec with live encode/decode FPS, bitrate, and latency telemetry.
   */
  onTelemetry?: (stats: SurfaceTelemetry) => void;
  /**
   * Called on transport, decoder, or web camera error.
   */
  onError?: (error: Error) => void;
}

/**
 * GPU-to-Canvas camera preview powered by `@capgo/capacitor-native-surface` (Mode A).
 *
 * Streams live hardware-encoded camera frames directly into a standard DOM `<canvas>`,
 * eliminating transparent-WebView hacks and supporting full CSS `border-radius`, clipping,
 * scrolling containers, and HTML overlays/modals on top. Falls back cleanly to
 * `navigator.mediaDevices.getUserMedia` on the web.
 */
export class CameraPreviewSurface {
  private static readonly workerCanvases = new WeakSet<HTMLCanvasElement>();
  public readonly surfaceId: string;

  private readonly canvas: HTMLCanvasElement;
  private readonly options: CameraPreviewSurfaceOptions;

  private client: NativeSurfaceClient | null = null;
  private nativeLifecycle = Promise.resolve();
  private webGeneration = 0;
  private webConstraints: Record<string, unknown> = {};
  private webStream: MediaStream | null = null;
  private webVideo: HTMLVideoElement | null = null;
  private webRaf: number | null = null;

  private _position: CameraPreviewSurfacePosition;
  private _flashMode: CameraPreviewSurfaceFlashMode;
  private _zoom: number;
  private _running = false;
  private _lastTelemetry: SurfaceTelemetry | null = null;

  // Web telemetry counters
  private webFrameCount = 0;
  private webFrameSeq = 0;
  private webLastStatsTime = 0;

  constructor(canvas: HTMLCanvasElement, options: CameraPreviewSurfaceOptions = {}) {
    this.canvas = canvas;
    this.options = options;
    this.surfaceId = options.surfaceId ?? `camera_preview_${Math.random().toString(36).slice(2, 10)}`;
    this._position = options.position ?? 'rear';
    this._flashMode = options.flashMode ?? 'off';
    this._zoom = typeof options.zoom === 'number' && Number.isFinite(options.zoom) ? Math.max(1, options.zoom) : 1;
  }

  public get position(): CameraPreviewSurfacePosition {
    return this._position;
  }

  public get flashMode(): CameraPreviewSurfaceFlashMode {
    return this._flashMode;
  }

  public get zoom(): number {
    return this._zoom;
  }

  public get isRunning(): boolean {
    return this._running;
  }

  public get lastTelemetry(): SurfaceTelemetry | null {
    return this._lastTelemetry;
  }

  private queueNative<T>(operation: () => Promise<T>): Promise<T> {
    const pending = this.nativeLifecycle.then(operation);
    this.nativeLifecycle = pending.then(
      () => undefined,
      () => undefined,
    );
    return pending;
  }

  public async start(): Promise<void> {
    if (!Capacitor.isNativePlatform()) {
      if (!this._running) await this.startWebCamera();
      return;
    }
    return this.queueNative(async () => {
      if (this._running) return;
      try {
        const platform = Capacitor.getPlatform();
        if (platform === 'android' || platform === 'ios') {
          const status = await CameraPreview.requestPermissions({ disableAudio: true });
          if (status.camera !== 'granted') throw new Error('Grant camera permission before starting the preview');
        }
        if (CameraPreviewSurface.workerCanvases.has(this.canvas)) {
          throw new Error('Worker rendering requires a fresh canvas');
        }
        const { capacitorNativeSurface } = globalThis as typeof globalThis & {
          capacitorNativeSurface?: { NativeSurfaceClient: typeof NativeSurfaceClient };
        };
        const Client =
          capacitorNativeSurface?.NativeSurfaceClient ??
          (await import('@capgo/capacitor-native-surface')).NativeSurfaceClient;
        const client = new Client(this.canvas, {
          surfaceId: this.surfaceId,
          producer: 'camera-preview',
          width: this.options.width,
          height: this.options.height,
          fps: this.options.fps ?? 60,
          bitrate: this.options.bitrate ?? 12_000_000,
          alpha: false,
          useWorker: this.options.useWorker ?? false,
          forwardInput: this.options.forwardInput ?? true,
          autoResize: this.options.autoResize ?? false,
          options: {
            ...this.options.options,
            position: this._position,
            flashMode: this._flashMode,
            zoom: String(this._zoom),
          },
          onTelemetry: (stats) => {
            this._lastTelemetry = stats;
            this.options.onTelemetry?.(stats);
          },
          onError: (err) => {
            this.options.onError?.(err);
          },
        });
        this.client = client;
        await client.start();
        if (this.options.useWorker) CameraPreviewSurface.workerCanvases.add(this.canvas);
        this._running = true;
      } catch (error) {
        await this.client?.stop().catch(() => undefined);
        this.client = null;
        throw error;
      }
    });
  }

  public async stop(): Promise<void> {
    if (Capacitor.isNativePlatform()) {
      return this.queueNative(async () => {
        this._running = false;
        await this.client?.stop();
        this.client = null;
      });
    }
    this._running = false;
    this.stopWebCamera();
  }

  /**
   * Flip between `'rear'` and `'front'` cameras, or switch to a specific position.
   */
  public async flip(position?: CameraPreviewSurfacePosition): Promise<CameraPreviewSurfacePosition> {
    if (Capacitor.isNativePlatform()) {
      return this.queueNative(async () => {
        let next = position ?? (this._position === 'front' ? 'rear' : 'front');
        if (this.client) {
          const { result } = await this.client.sendCommand('flip', { position: next });
          if (typeof result?.error === 'string') {
            if (result.recoverable !== true) {
              this._running = false;
              await this.client.stop().catch(() => undefined);
              this.client = null;
            }
            throw new Error(result.error);
          }
          if (result?.position === 'front' || result?.position === 'rear') next = result.position;
        }
        this._position = next;
        this._zoom = 1;
        return next;
      });
    }

    this._position = position ?? (this._position === 'front' ? 'rear' : 'front');
    this._zoom = 1;
    if (this._running) {
      this.stopWebCamera();
      await this.startWebCamera();
    }

    return this._position;
  }

  /**
   * Set camera zoom factor (`>= 1`).
   */
  public async setZoom(level: number): Promise<number> {
    const safeLevel = Number.isFinite(level) ? Math.max(1, Math.min(level, 10)) : 1;
    this._zoom = safeLevel;

    if (this.client) {
      const res = await this.client.sendCommand('setZoom', { level: String(safeLevel) });
      const returned = res.result?.zoom;
      if (typeof returned === 'number' && Number.isFinite(returned)) {
        this._zoom = returned;
      }
      return this._zoom;
    }

    await this.applyWebTrackConstraint({ zoom: safeLevel });
    return this._zoom;
  }

  /**
   * Set camera flash/torch mode (`'off'`, `'on'`, `'auto'`, `'torch'`).
   */
  public async setFlash(mode: CameraPreviewSurfaceFlashMode): Promise<CameraPreviewSurfaceFlashMode> {
    this._flashMode = mode;

    if (this.client) {
      await this.client.sendCommand('setFlash', { mode });
      return this._flashMode;
    }

    await this.applyWebTrackConstraint({ torch: mode === 'on' || mode === 'torch' });
    return this._flashMode;
  }

  /**
   * Trigger focus and exposure metering at normalized canvas coordinates (`0..1`).
   */
  public async setFocus(x: number, y: number): Promise<void> {
    const clampedX = Number.isFinite(x) ? Math.min(1, Math.max(0, x)) : 0.5;
    const clampedY = Number.isFinite(y) ? Math.min(1, Math.max(0, y)) : 0.5;

    if (this.client) {
      await this.client.sendCommand('setFocus', {
        x: String(clampedX),
        y: String(clampedY),
      });
    }
  }

  /**
   * Request an immediate H.264 keyframe from the native encoder.
   */
  public requestKeyFrame(): void {
    this.client?.requestKeyFrame();
  }

  private async startWebCamera(): Promise<void> {
    const generation = ++this.webGeneration;
    this._running = true;
    try {
      await this.acquireWebCamera(generation);
    } catch (error) {
      if (generation !== this.webGeneration) return;
      this._running = false;
      this.stopWebCamera();
      const err = error instanceof Error ? error : new Error(String(error));
      this.options.onError?.(err);
      throw err;
    }
  }

  private async acquireWebCamera(generation: number): Promise<void> {
    if (typeof navigator === 'undefined' || !navigator.mediaDevices?.getUserMedia) {
      throw new Error('navigator.mediaDevices.getUserMedia is not available in this browser');
    }

    const videoConstraints: MediaTrackConstraints = {
      facingMode: this._position === 'front' ? 'user' : 'environment',
    };
    if (this.options.width) {
      videoConstraints.width = { ideal: this.options.width };
    }
    if (this.options.height) {
      videoConstraints.height = { ideal: this.options.height };
    }
    if (this.options.fps) {
      videoConstraints.frameRate = { ideal: this.options.fps };
    }

    const stream = await navigator.mediaDevices.getUserMedia({
      video: videoConstraints,
      audio: false,
    });

    if (generation !== this.webGeneration) {
      stream.getTracks().forEach((track) => track.stop());
      return;
    }

    this.webStream = stream;
    const video = document.createElement('video');
    video.muted = true;
    video.playsInline = true;
    video.autoplay = true;
    video.srcObject = stream;

    this.webVideo = video;

    await video.play();
    if (generation !== this.webGeneration) return;
    if (this._flashMode === 'on' || this._flashMode === 'torch') {
      await this.applyWebTrackConstraint({ torch: true });
      if (generation !== this.webGeneration) return;
    }
    if (this._zoom > 1) {
      await this.applyWebTrackConstraint({ zoom: this._zoom });
      if (generation !== this.webGeneration) return;
    }

    this.webFrameCount = 0;
    this.webFrameSeq = 0;
    this.webLastStatsTime = performance.now();
    this.scheduleWebFrame(generation);
  }

  private scheduleWebFrame(generation: number): void {
    const draw = () => {
      if (generation !== this.webGeneration || !this.webVideo) {
        return;
      }

      const video = this.webVideo;
      const srcWidth = video.videoWidth || this.options.width || 640;
      const srcHeight = video.videoHeight || this.options.height || 480;

      if (srcWidth > 0 && srcHeight > 0) {
        if (this.canvas.width !== srcWidth || this.canvas.height !== srcHeight) {
          this.canvas.width = srcWidth;
          this.canvas.height = srcHeight;
        }
        const ctx = this.canvas.getContext('2d');
        if (ctx && video.readyState >= 2) {
          const track = this.webStream?.getVideoTracks()[0];
          const settings = track?.getSettings?.() as (MediaTrackSettings & { zoom?: number }) | undefined;
          const zoom = Math.max(1, this._zoom / (settings?.zoom || 1));
          const cropW = srcWidth / zoom;
          const cropH = srcHeight / zoom;
          const cropX = (srcWidth - cropW) * 0.5;
          const cropY = (srcHeight - cropH) * 0.5;

          ctx.save();
          if (this._position === 'front') {
            ctx.translate(srcWidth, 0);
            ctx.scale(-1, 1);
          }
          ctx.drawImage(video, cropX, cropY, cropW, cropH, 0, 0, srcWidth, srcHeight);
          ctx.restore();

          this.recordWebTelemetry(srcWidth, srcHeight);
        }
      }

      if (generation === this.webGeneration) this.webRaf = requestAnimationFrame(draw);
    };

    this.webRaf = requestAnimationFrame(draw);
  }

  private recordWebTelemetry(width: number, height: number): void {
    this.webFrameCount += 1;
    this.webFrameSeq += 1;
    const now = performance.now();
    const dt = now - this.webLastStatsTime;
    if (dt >= 500) {
      const stats: SurfaceTelemetry = {
        fps: Math.round((this.webFrameCount / (dt / 1000)) * 10) / 10,
        nativeEncodeMs: 0,
        webDecodeMs: 0,
        bitrateMbps: 0,
        frameSeq: this.webFrameSeq,
        droppedFrames: 0,
        width,
        height,
        stackedAlpha: false,
        rendererMode: 'web-fallback',
        codec: 'web-getusermedia',
      };
      this._lastTelemetry = stats;
      this.options.onTelemetry?.(stats);
      this.webFrameCount = 0;
      this.webLastStatsTime = now;
    }
  }

  private async applyWebTrackConstraint(constraint: Record<string, unknown>): Promise<void> {
    const track = this.webStream?.getVideoTracks()[0];
    if (!track?.applyConstraints) {
      return;
    }
    try {
      this.webConstraints = { ...this.webConstraints, ...constraint };
      const advanced = Object.entries(this.webConstraints).map(([key, value]) => ({ [key]: value }));
      await track.applyConstraints({ advanced });
    } catch {
      // Unsupported constraint on desktop browser — ignore cleanly
    }
  }

  private stopWebCamera(): void {
    this.webGeneration++;
    this.webConstraints = {};
    if (this.webRaf !== null) {
      cancelAnimationFrame(this.webRaf);
      this.webRaf = null;
    }
    if (this.webStream) {
      this.webStream.getTracks().forEach((track) => track.stop());
      this.webStream = null;
    }
    if (this.webVideo) {
      this.webVideo.pause();
      this.webVideo.srcObject = null;
      this.webVideo = null;
    }
  }
}
