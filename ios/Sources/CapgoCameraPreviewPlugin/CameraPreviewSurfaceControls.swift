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

extension CameraPreviewSurfaceProducer {
    public func refreshOrientation() {
        DispatchQueue.main.async { [weak self] in
            guard let scene = UIApplication.shared.connectedScenes
                .compactMap({ $0 as? UIWindowScene })
                .first(where: { $0.activationState == .foregroundActive }) else {
                return
            }
            let interfaceOrientation = scene.interfaceOrientation
            self?.sessionQueue.async { [weak self] in
                self?.applyOrientation(interfaceOrientation)
            }
        }
    }

    func observeOrientationChanges() {
        removeOrientationObserver()
        orientationObserver = NotificationCenter.default.addObserver(
            forName: UIDevice.orientationDidChangeNotification,
            object: nil,
            queue: .main
        ) { [weak self] _ in
            self?.refreshOrientation()
        }
    }

    func removeOrientationObserver() {
        if let observer = orientationObserver {
            NotificationCenter.default.removeObserver(observer)
            orientationObserver = nil
        }
    }

    func restartForPosition(_ positionName: String) {
        guard !isSessionStopped(), let currentConfig = config else { return }
        var nextOptions = currentConfig.options
        nextOptions["position"] = positionName
        let updatedConfig = NativeSurfaceConfig(
            surfaceId: currentConfig.surfaceId,
            width: currentConfig.width,
            height: currentConfig.height,
            fps: currentConfig.fps,
            bitrate: currentConfig.bitrate,
            stackedAlpha: currentConfig.stackedAlpha,
            options: nextOptions
        )
        config = updatedConfig
        disableTorchIfNeeded()
        captureSession?.stopRunning()
        captureSession = nil
        currentDevice = nil
        videoConnection = nil
        configureAndStartCamera(config: updatedConfig)
    }

    func configureAndStartCamera(config: NativeSurfaceConfig) {
        guard !isSessionStopped() else { return }

        stateLock.lock()
        let position = currentPosition
        stateLock.unlock()

        let discovery = AVCaptureDevice.DiscoverySession(
            deviceTypes: [
                .builtInTripleCamera,
                .builtInDualWideCamera,
                .builtInDualCamera,
                .builtInWideAngleCamera
            ],
            mediaType: .video,
            position: position
        )

        guard let device = discovery.devices.first ?? AVCaptureDevice.default(for: .video) else {
            startFallbackStream(config: config)
            return
        }

        let authStatus = AVCaptureDevice.authorizationStatus(for: .video)
        if authStatus == .denied || authStatus == .restricted {
            startFallbackStream(config: config)
            return
        }
        if authStatus == .notDetermined {
            AVCaptureDevice.requestAccess(for: .video) { [weak self] granted in
                self?.sessionQueue.async {
                    guard let self = self, !self.isSessionStopped() else { return }
                    if granted {
                        self.startCaptureSession(device: device, config: config)
                    } else {
                        self.startFallbackStream(config: config)
                    }
                }
            }
            return
        }

        startCaptureSession(device: device, config: config)
    }

    func startCaptureSession(device: AVCaptureDevice, config: NativeSurfaceConfig) {
        guard !isSessionStopped() else { return }
        fallback.stop()

        let session = AVCaptureSession()
        session.beginConfiguration()
        applySessionPreset(session, maxDim: max(config.width, config.height))

        do {
            let input = try AVCaptureDeviceInput(device: device)
            if session.canAddInput(input) {
                session.addInput(input)
            }
        } catch {
            session.commitConfiguration()
            startFallbackStream(config: config)
            return
        }

        let output = makeVideoOutput()
        if session.canAddOutput(output) {
            session.addOutput(output)
        }
        if let connection = output.connection(with: .video) {
            configureConnection(connection, position: device.position)
        }

        configureFrameRate(device, config: config)
        session.commitConfiguration()
        currentDevice = device
        captureSession = session
        session.startRunning()
        applyInitialDeviceSettings()
    }

    func handlePinchZoom(scale: CGFloat) {
        if !isPinching {
            stateLock.lock()
            pinchBaseZoomFactor = currentZoomFactor
            stateLock.unlock()
            isPinching = true
        }
        applyZoomFactor(pinchBaseZoomFactor * scale)
    }

    func applyZoomFactor(_ zoomFactor: CGFloat) {
        guard let device = currentDevice else {
            stateLock.lock()
            currentZoomFactor = max(1.0, min(zoomFactor, 10.0))
            stateLock.unlock()
            return
        }
        let maxZoom = min(device.maxAvailableVideoZoomFactor, 10.0)
        let clamped = max(device.minAvailableVideoZoomFactor, max(1, min(zoomFactor, maxZoom)))
        do {
            try device.lockForConfiguration()
            device.videoZoomFactor = clamped
            device.unlockForConfiguration()
            stateLock.lock()
            currentZoomFactor = device.videoZoomFactor
            stateLock.unlock()
        } catch {
            return
        }
    }

    func applyFlashMode(_ mode: String) {
        guard let device = currentDevice, device.hasTorch else { return }
        let torchMode: AVCaptureDevice.TorchMode
        switch mode {
        case "on", "torch": torchMode = .on
        case "auto": torchMode = .auto
        default: torchMode = .off
        }
        guard device.isTorchModeSupported(torchMode) else { return }
        do {
            try device.lockForConfiguration()
            device.torchMode = torchMode
            device.unlockForConfiguration()
        } catch {
            return
        }
    }

    func disableTorchIfNeeded() {
        guard let device = currentDevice, device.hasTorch, device.torchMode != .off else { return }
        do {
            try device.lockForConfiguration()
            device.torchMode = .off
            device.unlockForConfiguration()
        } catch {
            return
        }
    }

    private var outputRotation: Int {
        guard let connection = videoConnection else { return 0 }
        if #available(iOS 17.0, *) {
            return Int(connection.videoRotationAngle.rounded()) % 360
        }
        switch connection.videoOrientation {
        case .portrait: return 90
        case .portraitUpsideDown: return 270
        case .landscapeLeft: return 180
        default: return 0
        }
    }

    static func devicePoint(pointX: CGFloat, pointY: CGFloat, clockwise: Int, mirrored: Bool) -> CGPoint {
        let horizontal = mirrored ? 1 - pointX : pointX
        switch clockwise {
        case 90: return CGPoint(x: pointY, y: 1 - horizontal)
        case 180: return CGPoint(x: 1 - horizontal, y: 1 - pointY)
        case 270: return CGPoint(x: 1 - pointY, y: horizontal)
        default: return CGPoint(x: horizontal, y: pointY)
        }
    }

    func focusAt(pointX: CGFloat, pointY: CGFloat) {
        guard let device = currentDevice else { return }
        let focusPoint = Self.devicePoint(
            pointX: pointX, pointY: pointY, clockwise: outputRotation,
            mirrored: videoConnection?.isVideoMirrored == true
        )
        do {
            try device.lockForConfiguration()
            if device.isFocusPointOfInterestSupported {
                device.focusPointOfInterest = focusPoint
                if device.isFocusModeSupported(.autoFocus) {
                    device.focusMode = .autoFocus
                }
            }
            if device.isExposurePointOfInterestSupported {
                device.exposurePointOfInterest = focusPoint
                if device.isExposureModeSupported(.autoExpose) {
                    device.exposureMode = .autoExpose
                }
            }
            device.unlockForConfiguration()
        } catch {
            return
        }
    }

    private func applyOrientation(_ interfaceOrientation: UIInterfaceOrientation) {
        guard let connection = videoConnection else { return }
        if #available(iOS 17.0, *) {
            guard let angle = rotationAngle(for: interfaceOrientation),
                  connection.isVideoRotationAngleSupported(angle),
                  connection.videoRotationAngle != angle else {
                return
            }
            connection.videoRotationAngle = angle
            sink?.requestKeyFrame()
        } else {
            guard let videoOrientation = videoOrientation(for: interfaceOrientation),
                  connection.isVideoOrientationSupported,
                  connection.videoOrientation != videoOrientation else {
                return
            }
            connection.videoOrientation = videoOrientation
            sink?.requestKeyFrame()
        }
    }

    private func rotationAngle(for orientation: UIInterfaceOrientation) -> CGFloat? {
        switch orientation {
        case .portrait: return 90
        case .portraitUpsideDown: return 270
        case .landscapeLeft: return 180
        case .landscapeRight: return 0
        default: return nil
        }
    }

    private func videoOrientation(for orientation: UIInterfaceOrientation) -> AVCaptureVideoOrientation? {
        switch orientation {
        case .portrait: return .portrait
        case .portraitUpsideDown: return .portraitUpsideDown
        case .landscapeLeft: return .landscapeLeft
        case .landscapeRight: return .landscapeRight
        default: return nil
        }
    }

    private func applySessionPreset(_ session: AVCaptureSession, maxDim: Int) {
        if maxDim >= 1920 && session.canSetSessionPreset(.hd1920x1080) {
            session.sessionPreset = .hd1920x1080
        } else if maxDim >= 1280 && session.canSetSessionPreset(.hd1280x720) {
            session.sessionPreset = .hd1280x720
        } else if session.canSetSessionPreset(.vga640x480) {
            session.sessionPreset = .vga640x480
        }
    }

    private func configureFrameRate(_ device: AVCaptureDevice, config: NativeSurfaceConfig) {
        let requested = Double(config.fps)
        let width = max(config.width, config.height)
        let height = min(config.width, config.height)
        func distance(_ format: AVCaptureDevice.Format) -> Int {
            let size = CMVideoFormatDescriptionGetDimensions(format.formatDescription)
            return abs(Int(size.width) - width) + abs(Int(size.height) - height)
        }
        let compatible = device.formats.filter { format in
            format.videoSupportedFrameRateRanges.contains { range in
                range.minFrameRate <= requested && requested <= range.maxFrameRate
            }
        }
        // Keep the preset's default rate when no camera format supports the requested FPS.
        guard let format = compatible.min(by: { distance($0) < distance($1) }) else { return }
        do {
            try device.lockForConfiguration()
            defer { device.unlockForConfiguration() }
            device.activeFormat = format
            let duration = CMTime(value: 1, timescale: CMTimeScale(config.fps))
            device.activeVideoMinFrameDuration = duration
            device.activeVideoMaxFrameDuration = duration
        } catch {
            return
        }
    }

    private func makeVideoOutput() -> AVCaptureVideoDataOutput {
        let output = AVCaptureVideoDataOutput()
        output.videoSettings = [
            kCVPixelBufferPixelFormatTypeKey as String: kCVPixelFormatType_420YpCbCr8BiPlanarFullRange
        ]
        output.alwaysDiscardsLateVideoFrames = true
        output.setSampleBufferDelegate(self, queue: sessionQueue)
        return output
    }

    private func configureConnection(_ connection: AVCaptureConnection, position: AVCaptureDevice.Position) {
        videoConnection = connection
        if connection.isVideoMirroringSupported {
            connection.automaticallyAdjustsVideoMirroring = false
            connection.isVideoMirrored = (position == .front)
        }
        if #available(iOS 17.0, *) {
            if connection.isVideoRotationAngleSupported(90) {
                connection.videoRotationAngle = 90
            }
        } else if connection.isVideoOrientationSupported {
            connection.videoOrientation = .portrait
        }
    }

    private func applyInitialDeviceSettings() {
        stateLock.lock()
        let initialZoom = currentZoomFactor
        let initialFlash = currentFlashMode
        stateLock.unlock()

        applyZoomFactor(initialZoom)
        if initialFlash != "off" {
            applyFlashMode(initialFlash)
        }
        refreshOrientation()
    }

    private func startFallbackStream(config: NativeSurfaceConfig) {
        fallback.start(
            config: config,
            queue: sessionQueue,
            stateProvider: { [weak self] in
                guard let self = self else { return (false, false) }
                self.stateLock.lock()
                defer { self.stateLock.unlock() }
                let reversed = self.currentPosition == .front
                let brightened = self.currentFlashMode == "on" || self.currentFlashMode == "torch"
                return (reversed, brightened)
            },
            onFrame: { [weak self] pixelBuffer in
                guard let self = self, !self.isSessionStopped(), let activeSink = self.sink else { return }
                activeSink.pushPixelBuffer(pixelBuffer, presentationTimeMs: CACurrentMediaTime() * 1000.0)
            }
        )
    }
}

#endif
