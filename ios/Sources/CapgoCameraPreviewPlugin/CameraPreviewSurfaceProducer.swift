import AVFoundation
import CoreVideo
import Foundation
import QuartzCore
import UIKit
#if canImport(CapgoNativeSurfaceCore)
import CapgoNativeSurfaceCore
#elseif canImport(CapgoCapacitorNativeSurface)
import CapgoCapacitorNativeSurface
#endif

#if canImport(CapgoNativeSurfaceCore) || canImport(CapgoCapacitorNativeSurface)

/// Zero-copy `AVCaptureSession` producer (`camera-preview`) for `@capgo/capacitor-native-surface`.
/// Streams NV12 `CVPixelBuffer` frames straight into VideoToolbox H.264 -> WebCodecs `<canvas>`.
/// Falls back cleanly to a live synthetic color-bar stream on Simulators without cameras.
public final class CameraPreviewSurfaceProducer:
    NSObject,
    NativeSurfaceProducer,
    AVCaptureVideoDataOutputSampleBufferDelegate {
    public let producerType = "camera-preview"
    public var allowsDynamicBufferSize: Bool { true }

    let sessionQueue = DispatchQueue(
        label: "app.capgo.camerapreview.nativesurface",
        qos: .userInteractive
    )
    let stateLock = NSLock()
    let fallback = CameraPreviewSurfaceFallback()

    weak var sink: NativeSurfaceSink?
    weak var videoConnection: AVCaptureConnection?
    var captureSession: AVCaptureSession?
    var currentDevice: AVCaptureDevice?
    var config: NativeSurfaceConfig?
    var orientationObserver: NSObjectProtocol?

    var currentPosition: AVCaptureDevice.Position = .back
    var currentFlashMode: String = "off"
    var currentZoomFactor: CGFloat = 1.0
    var pinchBaseZoomFactor: CGFloat = 1.0
    var gesture = SurfaceGesture()
    var isStopped: Bool = false

    deinit {
        if let observer = orientationObserver {
            NotificationCenter.default.removeObserver(observer)
        }
    }

    static func canStartCamera(status: AVAuthorizationStatus, hasCamera: @autoclosure () -> Bool) -> Bool {
        status == .authorized || (status == .notDetermined && !hasCamera())
    }

    public func start(config: NativeSurfaceConfig, sink: NativeSurfaceSink) throws {
        guard Self.canStartCamera(
            status: AVCaptureDevice.authorizationStatus(for: .video),
            hasCamera: AVCaptureDevice.default(for: .video) != nil
        ) else {
            throw NSError(domain: "CameraPreview", code: 1, userInfo: [
                NSLocalizedDescriptionKey: "Grant camera permission before starting the preview"
            ])
        }

        stateLock.lock()
        self.config = config
        self.sink = sink
        self.isStopped = false
        self.currentPosition = parsePosition(config.options["position"])
        self.currentFlashMode = (config.options["flashMode"] ?? "off").lowercased()
        self.currentZoomFactor = parseInitialZoom(config.options["zoom"])
        stateLock.unlock()

        do {
            try sessionQueue.sync {
                gesture = SurfaceGesture()
                try configureAndStartCamera(config: config)
            }
            observeOrientationChanges()
        } catch {
            stop()
            throw error
        }
    }

    public func stop() {
        removeOrientationObserver()
        stateLock.lock()
        isStopped = true
        stateLock.unlock()

        sessionQueue.async {
            self.fallback.stop()
            self.disableTorchIfNeeded()
            self.captureSession?.stopRunning()
            self.captureSession = nil
            self.currentDevice = nil
            self.videoConnection = nil
            self.sink = nil
        }
    }

    public func resize(width: Int, height: Int) {
        refreshOrientation()
    }

    public func handleInput(_ event: SurfaceInputEvent) {
        let pointerId = event.pointerId
        switch event.type {
        case .pointerDown:
            sessionQueue.async { [weak self] in
                self?.gesture.down(pointerId)
            }
        case .pointerUp, .pointerCancel:
            let cancelled = event.type == .pointerCancel
            let pointX = CGFloat(min(max(event.x, 0), 1))
            let pointY = CGFloat(min(max(event.y, 0), 1))
            sessionQueue.async { [weak self] in
                guard let self = self, self.gesture.end(pointerId, cancelled: cancelled) else { return }
                self.focusAt(pointX: pointX, pointY: pointY)
            }
        case .pinch:
            let scale = CGFloat(event.param1)
            guard scale.isFinite, scale > 0 else { return }
            sessionQueue.async { [weak self] in
                self?.handlePinchZoom(scale: scale)
            }
        default:
            break
        }
    }

    public func handleCommand(_ command: String, payload: [String: String]) -> [String: Any]? {
        switch command {
        case "flip", "switchCamera":
            return handleFlipCommand(payload: payload)
        case "setFlash", "setFlashMode":
            return handleFlashCommand(payload: payload)
        case "setZoom":
            return handleZoomCommand(payload: payload)
        case "focus", "setFocus":
            return handleFocusCommand(payload: payload)
        default:
            return nil
        }
    }

    public func captureOutput(
        _ output: AVCaptureOutput,
        didOutput sampleBuffer: CMSampleBuffer,
        from connection: AVCaptureConnection
    ) {
        guard !isSessionStopped(),
              let pixelBuffer = CMSampleBufferGetImageBuffer(sampleBuffer),
              let activeSink = sink else {
            return
        }
        activeSink.pushPixelBuffer(pixelBuffer, presentationTimeMs: CACurrentMediaTime() * 1000.0)
    }

    func handleFlipCommand(payload: [String: String]) -> [String: Any] {
        do {
            return try sessionQueue.sync {
                stateLock.lock()
                let current = currentPosition
                stateLock.unlock()
                let requested = payload["position"] ?? ""
                let next: AVCaptureDevice.Position = requested.isEmpty
                    ? (current == .front ? .back : .front)
                    : parsePosition(requested)
                guard let device = Self.camera(for: next) else {
                    return ["error": "Requested camera is unavailable", "recoverable": true]
                }

                stateLock.lock()
                currentZoomFactor = 1.0
                stateLock.unlock()
                let name = device.position == .front ? "front" : "rear"
                try restartForPosition(name, device: device)
                return ["position": name]
            }
        } catch {
            stop()
            return ["error": error.localizedDescription]
        }
    }

    func handleFlashCommand(payload: [String: String]) -> [String: Any] {
        let mode = (payload["mode"] ?? payload["flashMode"] ?? "off").lowercased()
        stateLock.lock()
        currentFlashMode = mode
        stateLock.unlock()

        sessionQueue.async { [weak self] in
            self?.applyFlashMode(mode)
        }
        return ["flashMode": mode]
    }

    func handleZoomCommand(payload: [String: String]) -> [String: Any] {
        let rawValue = payload["level"] ?? payload["zoom"] ?? "1"
        let requested = Double(rawValue) ?? 1.0
        let safeZoom = requested.isFinite ? max(1.0, min(requested, 10.0)) : 1.0
        return sessionQueue.sync {
            applyZoomFactor(CGFloat(safeZoom))
            stateLock.lock()
            defer { stateLock.unlock() }
            return ["zoom": Double(currentZoomFactor)]
        }
    }

    func handleFocusCommand(payload: [String: String]) -> [String: Any] {
        let rawX = Double(payload["x"] ?? "0.5") ?? 0.5
        let rawY = Double(payload["y"] ?? "0.5") ?? 0.5
        let pointX = CGFloat(min(max(rawX.isFinite ? rawX : 0.5, 0), 1))
        let pointY = CGFloat(min(max(rawY.isFinite ? rawY : 0.5, 0), 1))
        sessionQueue.async { [weak self] in
            self?.focusAt(pointX: pointX, pointY: pointY)
        }
        return ["x": Double(pointX), "y": Double(pointY)]
    }

    func parsePosition(_ raw: String?) -> AVCaptureDevice.Position {
        guard let value = raw?.lowercased() else { return .back }
        return value == "front" ? .front : .back
    }

    func parseInitialZoom(_ raw: String?) -> CGFloat {
        guard let rawValue = raw, let zoomVal = Double(rawValue), zoomVal.isFinite else {
            return 1.0
        }
        return max(1.0, min(CGFloat(zoomVal), 10.0))
    }

    func isSessionStopped() -> Bool {
        stateLock.lock()
        defer { stateLock.unlock() }
        return isStopped
    }
}

#endif
