import { Capacitor } from '@capacitor/core';
import { NativeSurfaceClient } from '@capgo/capacitor-native-surface';
import type { SurfaceTelemetry } from '@capgo/capacitor-native-surface';

export type CameraPreviewSurfacePosition = 'rear' | 'front';

export type CameraPreviewSurfaceFlashMode = 'off' | 'on' | 'auto' | 'torch';

export interface CameraPreviewSurfaceOptions {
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
   * Run WebSocket + WebCodecs + WebGL2 decoding inside an OffscreenCanvas worker when supported.
   *
   * @default true
   */
  useWorker?: boolean;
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
  public readonly surfaceId: string;

  private readonly canvas: HTMLCanvasElement;
  private readonly options: CameraPreviewSurfaceOptions;

  private client: NativeSurfaceClient | null = null;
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

  public async start(): Promise<void> {
    if (this._running) {
      return;
    }
    this._running = true;

    if (Capacitor.isNativePlatform()) {
      try {
        const client = new NativeSurfaceClient(this.canvas, {
          surfaceId: this.surfaceId,
          producer: 'camera-preview',
          width: this.options.width,
          height: this.options.height,
          fps: this.options.fps ?? 60,
          bitrate: this.options.bitrate ?? 12_000_000,
          alpha: false,
          useWorker: this.options.useWorker ?? true,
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
      } catch (error) {
        this._running = false;
        this.client = null;
        throw error;
      }
      return;
    }

    try {
      await this.startWebCamera();
    } catch (error) {
      this._running = false;
      const err = error instanceof Error ? error : new Error(String(error));
      this.options.onError?.(err);
      throw err;
    }
  }

  public async stop(): Promise<void> {
    if (!this._running && !this.client && !this.webStream) {
      return;
    }
    this._running = false;

    if (this.client) {
      const activeClient = this.client;
      this.client = null;
      await activeClient.stop();
    }

    this.stopWebCamera();
  }

  /**
   * Flip between `'rear'` and `'front'` cameras, or switch to a specific position.
   */
  public async flip(position?: CameraPreviewSurfacePosition): Promise<CameraPreviewSurfacePosition> {
    const nextPosition: CameraPreviewSurfacePosition = position ?? (this._position === 'front' ? 'rear' : 'front');
    this._position = nextPosition;
    this._zoom = 1;

    if (this.client) {
      const res = await this.client.sendCommand('flip', { position: nextPosition });
      const returned = res.result?.position;
      if (returned === 'front' || returned === 'rear') {
        this._position = returned;
      }
      return this._position;
    }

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

    if (!this._running) {
      stream.getTracks().forEach((track) => track.stop());
      return;
    }

    const video = document.createElement('video');
    video.muted = true;
    video.playsInline = true;
    video.autoplay = true;
    video.srcObject = stream;

    this.webStream = stream;
    this.webVideo = video;

    try {
      await video.play();
    } catch {
      // Some environments require user gesture or resolve synchronously once metadata loads
    }

    if (this._flashMode === 'on' || this._flashMode === 'torch') {
      await this.applyWebTrackConstraint({ torch: true });
    }
    if (this._zoom > 1) {
      await this.applyWebTrackConstraint({ zoom: this._zoom });
    }

    this.webFrameCount = 0;
    this.webFrameSeq = 0;
    this.webLastStatsTime = performance.now();
    this.scheduleWebFrame();
  }

  private scheduleWebFrame(): void {
    const draw = () => {
      if (!this._running || !this.webVideo) {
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
          const zoom = Math.max(1, this._zoom);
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

      this.webRaf = requestAnimationFrame(draw);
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
      await track.applyConstraints({ advanced: [constraint as MediaTrackConstraintSet] });
    } catch {
      // Unsupported constraint on desktop browser — ignore cleanly
    }
  }

  private stopWebCamera(): void {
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
