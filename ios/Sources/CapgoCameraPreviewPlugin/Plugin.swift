// swiftlint:disable file_length type_body_length cyclomatic_complexity function_body_length
import Foundation
import AVFoundation
import Photos
import Capacitor
import CoreImage
import CoreLocation
import MobileCoreServices
import UIKit
#if canImport(CapgoNativeSurfaceCore)
import CapgoNativeSurfaceCore
#elseif canImport(CapgoCapacitorNativeSurface)
import CapgoCapacitorNativeSurface
#endif
#if canImport(CapacitorNativeSurfacePlugin)
import CapacitorNativeSurfacePlugin
#endif

extension UIWindow {
    static var isLandscape: Bool {
        // iOS 14+ only: derive from the active window scene's interface orientation
        let scene = UIApplication.shared
            .connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .first { $0.activationState == .foregroundActive }

        return scene?.interfaceOrientation.isLandscape ?? false
    }
    static var isPortrait: Bool {
        // iOS 14+ only: derive from the active window scene's interface orientation
        let scene = UIApplication.shared
            .connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .first { $0.activationState == .foregroundActive }

        return scene?.interfaceOrientation.isPortrait ?? false
    }
}

/**
 * Please read the Capacitor iOS Plugin Development Guide
 * here: https://capacitor.ionicframework.com/docs/plugins/ios
 */
@objc(CameraPreview)
public class CameraPreview: CAPPlugin, CAPBridgedPlugin, CLLocationManagerDelegate {
    private let pluginVersion: String = "9.1.0"
    public let identifier = "CameraPreviewPlugin"
    public let jsName = "CameraPreview"
    public let pluginMethods: [CAPPluginMethod] = [
        CAPPluginMethod(name: "start", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "flip", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "stop", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "capture", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "captureSample", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "startBarcodeScanner", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "stopBarcodeScanner", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getSupportedFlashModes", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getHorizontalFov", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setFlashMode", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "startRecordVideo", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "stopRecordVideo", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getSupportedVideoCodecs", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getVideoCodec", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setVideoCodec", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "isVideoStabilizationSupported", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getSupportedVideoStabilizationModes", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getVideoStabilizationMode", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setVideoStabilizationMode", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getSupportedVideoQualities", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getVideoQuality", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setVideoQuality", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getTempFilePath", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getSupportedPictureSizes", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "isRunning", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getAvailableDevices", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getZoom", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getZoomButtonValues", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setZoom", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getFlashMode", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setDeviceId", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getDeviceId", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setAspectRatio", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getAspectRatio", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setGridMode", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getGridMode", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getPreviewSize", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setPreviewSize", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setFocus", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "deleteFile", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getOrientation", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getSafeAreaInsets", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "checkPermissions", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "requestPermissions", returnType: CAPPluginReturnPromise),
        // Exposure control methods
        CAPPluginMethod(name: "getExposureModes", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getExposureMode", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setExposureMode", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getExposureCompensationRange", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getExposureCompensation", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setExposureCompensation", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getWhiteBalanceModes", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getWhiteBalanceMode", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setWhiteBalanceMode", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getSupportedVideoFrameRates", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getVideoFrameRate", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "setVideoFrameRate", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "getPluginVersion", returnType: CAPPluginReturnPromise)
    ]
    // Camera state tracking
    private var isInitializing: Bool = false
    private var isInitialized: Bool = false
    private var backgroundSession: AVCaptureSession?
    private var isGeneratingDeviceOrientationNotifications: Bool = false

    var previewView: UIView!
    /// Follows the web view's size so the preview relayouts on fold, unfold, split view or
    /// Stage Manager resizes, which send no orientation notification.
    private var webViewSizeObserver: WebViewSizeObserverView?
    /// Orientation class and web view size the preview was last laid out for, which the resize
    /// observer compares against to tell a 90 degree rotation from a fold or Split View resize.
    private let resizeBookkeeping = PreviewResizeBookkeeping()
    var cameraPosition = String()
    let cameraController = CameraController()
    var posX: CGFloat?
    var posY: CGFloat?
    var width: CGFloat?
    var height: CGFloat?
    /// Whether `width` / `height` came from the caller rather than from defaults or aspect ratio sizing.
    var widthIsExplicit = false
    var heightIsExplicit = false
    var paddingBottom: CGFloat?
    var rotateWhenOrientationChanged: Bool?
    var toBack: Bool?
    var storeToFile: Bool?
    var disableAudio: Bool = false
    var disableFocusIndicator: Bool = false
    var locationManager: CLLocationManager?
    var currentLocation: CLLocation?
    var currentHeading: CLHeading?
    private var aspectRatio: String?
    private var aspectMode: String = "contain"
    private var gridMode: String = "none"
    private var positioning: String = "center"
    private var permissionCallID: String?
    private var waitingForLocation: Bool = false
    private var isPresentingPermissionAlert: Bool = false
    private var pendingStartBarcodeScannerOptions: (formats: [String], detectionInterval: Int)?
    private var hasResolvedStartCall: Bool = false
    private var startGeneration: UInt = 0
    private var firstFrameTimeoutWorkItem: DispatchWorkItem?
    private var pendingStartCall: CAPPluginCall?

    // Store original webview colors to restore them when stopping
    private var originalWebViewBackgroundColor: UIColor?
    private var originalWebViewSubviewColors: [UIView: UIColor] = [:]

    override public func load() {
        super.load()
        #if canImport(CapgoNativeSurfaceCore) || canImport(CapgoCapacitorNativeSurface)
        NativeSurfaceRegistry.shared.registerProducer(type: "camera-preview") {
            CameraPreviewSurfaceProducer()
        }
        #endif
        #if canImport(CapacitorNativeSurfacePlugin) || canImport(CapgoCapacitorNativeSurface)
        // Apps turn this on with plugins.CameraPreview.nativeSurface; they never register NativeSurface themselves.
        // Same as CapacitorNativeSurfacePlugin.ensureRegistered(on:) (Native Surface 9.1.0+), written out so it
        // also compiles when an app still links an older 9.0.x Native Surface.
        if let bridge, bridge.plugin(withName: "NativeSurface") == nil {
            bridge.registerPluginInstance(CapacitorNativeSurfacePlugin())
        }
        #endif
    }

    // MARK: - Transparency Methods

    private func makeWebViewTransparent() {
        guard let webView = self.webView else { return }

        // IMPORTANT: Save colors synchronously FIRST to prevent race condition
        // If we don't have saved colors yet, save them now (before going async)
        if self.originalWebViewBackgroundColor == nil {
            self.originalWebViewBackgroundColor = webView.backgroundColor
            self.originalWebViewSubviewColors.removeAll()

            // Define a recursive function to traverse and save colors
            func saveSubviewColors(_ view: UIView) {
                // Save the original background color before changing it
                if let bgColor = view.backgroundColor, bgColor != .clear {
                    self.originalWebViewSubviewColors[view] = bgColor
                }

                // Recurse for all subviews
                for subview in view.subviews {
                    saveSubviewColors(subview)
                }
            }

            // Save all subview colors synchronously
            saveSubviewColors(webView)
        }

        // Now make the changes asynchronously on main thread
        DispatchQueue.main.async {
            // A stop() that ran after this was queued restored the opaque web view and removed the
            // preview: do not make the web view transparent again.
            guard self.previewView != nil else { return }
            _ = CFAbsoluteTimeGetCurrent()

            // Define a recursive function to traverse the view hierarchy
            func makeSubviewsTransparent(_ view: UIView) {
                // Set the background color to clear
                view.backgroundColor = .clear

                // Recurse for all subviews
                for subview in view.subviews {
                    makeSubviewsTransparent(subview)
                }
            }

            // Set the main webView to be transparent
            webView.isOpaque = false
            webView.backgroundColor = .clear
            // Recursively make all subviews transparent
            makeSubviewsTransparent(webView)

            // Also ensure the webview's container is transparent
            webView.superview?.backgroundColor = .clear

            // Force a layout pass to apply changes
            webView.setNeedsLayout()
            webView.layoutIfNeeded()
        }
    }

    private func restoreWebViewBackground(_ webView: UIView) {
        // Restore the saved background colors
        func restoreSubviewsBackground(_ view: UIView) {
            // Restore the saved background color for this view
            if let savedColor = self.originalWebViewSubviewColors[view] {
                view.backgroundColor = savedColor
            } else {
                // Fallback: If no saved color, intelligently restore based on view type
                let className = String(describing: type(of: view))
                if className.contains("WKScrollView") || className.contains("WKContentView") {
                    // Only restore if it's currently clear (meaning we likely made it transparent)
                    if view.backgroundColor == .clear || view.backgroundColor == nil {
                        view.backgroundColor = .white
                    }
                }
            }

            // Recurse for all subviews
            for subview in view.subviews {
                restoreSubviewsBackground(subview)
            }
        }

        // Restore the main webview background color
        if let originalColor = self.originalWebViewBackgroundColor {
            webView.backgroundColor = originalColor
        } else {
            // Fallback: If no saved color and webview is clear, restore to white
            if webView.backgroundColor == .clear || webView.backgroundColor == nil {
                webView.backgroundColor = .white
            }
        }

        // Restore all subviews
        restoreSubviewsBackground(webView)

        // Clear the saved colors dictionary
        self.originalWebViewSubviewColors.removeAll()
        self.originalWebViewBackgroundColor = nil

        // Force a layout pass to apply changes
        webView.setNeedsLayout()
        webView.layoutIfNeeded()
    }

    private func presentCameraPermissionAlert(title: String,
                                              message: String,
                                              openSettingsText: String,
                                              cancelText: String,
                                              completion: (() -> Void)? = nil) {
        DispatchQueue.main.async {
            guard let viewController = self.bridge?.viewController else {
                completion?()
                return
            }

            if self.isPresentingPermissionAlert {
                completion?()
                return
            }

            let alert = UIAlertController(title: title,
                                          message: message,
                                          preferredStyle: .alert)

            let cancelAction = UIAlertAction(title: cancelText, style: .cancel) { _ in
                self.isPresentingPermissionAlert = false
            }
            alert.addAction(cancelAction)

            let openSettingsAction = UIAlertAction(title: openSettingsText, style: .default) { _ in
                self.isPresentingPermissionAlert = false
                guard let settingsURL = URL(string: UIApplication.openSettingsURLString) else { return }
                UIApplication.shared.open(settingsURL, options: [:], completionHandler: nil)
            }
            alert.addAction(openSettingsAction)

            self.isPresentingPermissionAlert = true
            viewController.present(alert, animated: true) {
                completion?()
            }
        }
    }

    private func mapAuthorizationStatus(_ status: AVAuthorizationStatus) -> String {
        switch status {
        case .authorized:
            return "granted"
        case .denied, .restricted:
            return "denied"
        case .notDetermined:
            fallthrough
        @unknown default:
            return "prompt"
        }
    }

    private func mapAudioPermission(_ permission: AVAudioSession.RecordPermission) -> String {
        switch permission {
        case .granted:
            return "granted"
        case .denied:
            return "denied"
        case .undetermined:
            fallthrough
        @unknown default:
            return "prompt"
        }
    }

    @objc func getZoomButtonValues(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }

        // Determine current device based on active position
        var currentDevice: AVCaptureDevice?
        switch self.cameraController.currentCameraPosition {
        case .front:
            currentDevice = self.cameraController.frontCamera
        case .rear:
            currentDevice = self.cameraController.rearCamera
        default:
            currentDevice = nil
        }

        guard let device = currentDevice else {
            call.reject("No active camera device")
            return
        }

        var hasUltraWide = false
        var hasWide = false
        var hasTele = false

        let lenses = device.isVirtualDevice ? device.constituentDevices : [device]
        for lens in lenses {
            switch lens.deviceType {
            case .builtInUltraWideCamera:
                hasUltraWide = true
            case .builtInWideAngleCamera:
                hasWide = true
            case .builtInTelephotoCamera:
                hasTele = true
            default:
                break
            }
        }

        var values: [Float] = []
        if hasUltraWide {
            values.append(0.5)
        }
        if hasWide {
            values.append(1.0)
            if self.isProModelSupportingOptical2x() {
                values.append(2.0)
            }
        }
        if hasTele {
            // Use the virtual device's switch-over zoom factors when available
            let displayMultiplier = self.cameraController.getDisplayZoomMultiplier()
            var teleStep: Float

            let switchFactors = device.virtualDeviceSwitchOverVideoZoomFactors
            if !switchFactors.isEmpty {
                // Choose the highest switch-over factor (typically the wide->tele threshold)
                let maxSwitch = switchFactors.map { $0.floatValue }.max() ?? Float(device.maxAvailableVideoZoomFactor)
                teleStep = maxSwitch * displayMultiplier
            } else {
                teleStep = Float(device.maxAvailableVideoZoomFactor) * displayMultiplier
            }
            values.append(teleStep)
        }

        // Deduplicate and sort
        let uniqueSorted = Array(Set(values)).sorted()
        call.resolve(["values": uniqueSorted])
    }

    private func isProModelSupportingOptical2x() -> Bool {
        // Detects iPhone 14 Pro/Pro Max, 15 Pro/Pro Max, and 16 Pro/Pro Max
        var systemInfo = utsname()
        uname(&systemInfo)
        let mirror = Mirror(reflecting: systemInfo.machine)
        let identifier = mirror.children.reduce("") { partialResult, element in
            guard let value = element.value as? Int8, value != 0 else { return partialResult }
            return partialResult + String(UnicodeScalar(UInt8(value)))
        }

        // Known identifiers: 14 Pro (iPhone15,2), 14 Pro Max (iPhone15,3),
        // 15 Pro (iPhone16,1), 15 Pro Max (iPhone16,2),
        // 16 Pro (iPhone17,1), 16 Pro Max (iPhone17,2),
        // 17 Pro (iPhone18,1), 17 Pro Max (iPhone18,2)
        let supportedIdentifiers: Set<String> = [
            "iPhone15,2", "iPhone15,3", // 14 Pro / 14 Pro Max
            "iPhone16,1", "iPhone16,2", // 15 Pro / 15 Pro Max
            "iPhone17,1", "iPhone17,2" // 16 Pro / 16 Pro Max
        ]
        return supportedIdentifiers.contains(identifier)
    }

    @objc func rotated() {
        guard let previewView = self.previewView else {
            return
        }

        // Handle auto-centering during rotation
        // Always use the factorized method for consistent positioning
        self.updateCameraFrame()

        // Centralize orientation update to use interface orientation consistently
        cameraController.updateVideoOrientation()

        // Update grid overlay frame if it exists - no animation
        if let gridOverlay = self.cameraController.gridOverlayView {
            CATransaction.begin()
            CATransaction.setDisableActions(true)
            gridOverlay.frame = self.cameraController.gridOverlayFrame(in: previewView.bounds)
            CATransaction.commit()
        }

        // Ensure webview remains transparent after rotation
        if self.isInitialized {
            self.makeWebViewTransparent()
        }
        // Only the orientation class: rotated() keeps the previous preview dimensions, so it has
        // not fit the preview to the web view's live size. Recording that size here would hide a
        // narrowing the observer has not laid out yet, and nothing else would refit the preview.
        self.resizeBookkeeping.recordLayout(in: self.currentOrientationString())
    }

    @objc func setAspectRatio(_ call: CAPPluginCall) {
        guard self.isInitialized else {
            call.reject("camera not started")
            return
        }

        guard let newAspectRatio = call.getString("aspectRatio") else {
            call.reject("aspectRatio parameter is required")
            return
        }

        self.aspectRatio = newAspectRatio

        // Propagate to camera controller so capture output and preview align
        self.cameraController.updateAspectRatio(newAspectRatio)

        DispatchQueue.main.async {
            call.resolve(self.rawSetAspectRatio())
        }
    }

    func rawSetAspectRatio() -> JSObject {
        // When aspect ratio changes, always auto-center the view
        // This ensures consistent behavior where changing aspect ratio recenters the view
        self.posX = -1
        self.posY = -1

        // Calculate maximum size based on aspect ratio
        let webViewWidth = self.webView?.frame.width ?? UIScreen.main.bounds.width
        let webViewHeight = self.webView?.frame.height ?? UIScreen.main.bounds.height
        let paddingBottom = self.paddingBottom ?? 0
        let isPortrait = self.isPortrait()

        // Calculate available space
        let availableWidth: CGFloat
        let availableHeight: CGFloat

        if self.posX == -1 || self.posY == -1 {
            // Auto-centering mode - use full dimensions
            availableWidth = webViewWidth
            availableHeight = webViewHeight - paddingBottom
        } else {
            // Manual positioning - calculate remaining space
            availableWidth = webViewWidth - (self.posX ?? 0)
            availableHeight = webViewHeight - (self.posY ?? 0) - paddingBottom
        }

        // Parse aspect ratio - convert to portrait orientation for camera use
        // Use the centralized calculation method
        if let aspectRatio = self.aspectRatio {
            let dimensions = AspectRatioLayout.dimensionsForAspectRatio(
                aspectRatio,
                availableWidth: availableWidth,
                availableHeight: availableHeight,
                isPortrait: isPortrait
            )
            self.width = dimensions.width
            self.height = dimensions.height
            self.widthIsExplicit = false
            self.heightIsExplicit = false
        }

        self.updateCameraFrame()
        // The dimensions above were computed for this web view size.
        self.resizeBookkeeping.recordFittedLayout(
            in: self.currentOrientationString(),
            webViewSize: CGSize(width: webViewWidth, height: webViewHeight)
        )

        return self.visiblePreviewSizeJSObject()
    }

    private func installWebViewSizeObserver() {
        guard let webView = self.webView else {
            return
        }
        self.removeWebViewSizeObserver()
        let observer = WebViewSizeObserverView(frame: webView.bounds)
        observer.onSizeChange = { [weak self] _ in
            self?.webViewDidResize()
        }
        webView.addSubview(observer)
        webView.sendSubviewToBack(observer)
        self.webViewSizeObserver = observer
        self.resizeBookkeeping.begin(observer: observer, orientation: self.currentOrientationString())
    }

    private func removeWebViewSizeObserver() {
        self.webViewSizeObserver?.onSizeChange = nil
        self.webViewSizeObserver?.removeFromSuperview()
        self.webViewSizeObserver = nil
        self.resizeBookkeeping.end()
    }

    /// Recomputes the preview frame after the web view's width changed without a rotation: a fold
    /// or unfold, Split View or Stage Manager. Without this the preview kept the frame computed for
    /// the screen it started on (e.g. the 466 pt wide iPhone Duo cover screen after unfolding to
    /// the 951 pt inner screen), because only orientation notifications relaid it out.
    ///
    /// When the resize comes with a 90 degree rotation, the rotation path owns the relayout, the
    /// video orientation and the single `screenResize` / `orientationChange` events: it runs now
    /// (the device orientation notification may not fire, e.g. a fold that flips the interface
    /// orientation) and records the orientation, so the notification that follows emits nothing.
    /// With `rotateWhenOrientationChanged: false` a rotation still relayouts nothing, as before.
    private func webViewDidResize() {
        guard self.isInitialized, self.previewView != nil, self.posX != nil, self.posY != nil else {
            return
        }

        let orientation = self.currentOrientationString()
        let action = PreviewResizeLayout.action(
            lastLayoutIsPortrait: self.resizeBookkeeping.layoutIsPortrait,
            orientation: orientation,
            rotateWhenOrientationChanged: self.rotateWhenOrientationChanged == true
        )
        // Record the orientation class for every reported size, including one deferred to a
        // queued rotation relayout below, so the next fold or window resize is classified against
        // the orientation this size belongs to.
        self.resizeBookkeeping.recordLayout(in: orientation)
        if self.orientationRelayoutPending {
            return
        }
        switch action {
        case .ignoreRotation:
            return
        case .rotate:
            let previousFrame = self.previewView.frame
            // `rotated()` updates the video connections, frame and grid like the notification.
            self.rotated()
            if orientation != "portrait-upside-down" && orientation != self.lastOrientation {
                // Aspect-ratio relayout plus the single screenResize / orientationChange events.
                self.handleOrientationChange()
            } else if self.previewView.frame != previousFrame {
                // handleOrientationChange() ignores this orientation (upside-down) or already ran
                // for it: still report the new frame, without an orientationChange event.
                self.notifyListeners("screenResize", data: self.visiblePreviewSizeJSObject())
            }
            return
        case .resize:
            break
        }
        let dimensions = PreviewResizeLayout.dimensions(
            width: self.width,
            height: self.height,
            widthIsExplicit: self.widthIsExplicit,
            heightIsExplicit: self.heightIsExplicit,
            screenSize: UIScreen.main.bounds.size
        )
        self.width = dimensions.width
        self.height = dimensions.height

        let previousFrame = self.previewView.frame
        // Same interface orientation: only the frame changes, the video orientation does not.
        self.updateCameraFrame()
        self.makeWebViewTransparent()
        guard self.previewView.frame != previousFrame else {
            return
        }
        self.notifyListeners("screenResize", data: self.visiblePreviewSizeJSObject())
    }

    private func visiblePreviewSizeJSObject() -> JSObject {
        let rect = self.cameraController.visiblePreviewRect(in: self.previewView)
        var result = JSObject()
        result["x"] = Double(rect.origin.x)
        result["y"] = Double(rect.origin.y)
        result["width"] = Double(rect.width)
        result["height"] = Double(rect.height)
        return result
    }

    @objc func getAspectRatio(_ call: CAPPluginCall) {
        guard self.isInitialized else {
            call.reject("camera not started")
            return
        }
        call.resolve(["aspectRatio": self.aspectRatio ?? "4:3"])
    }

    @objc func setGridMode(_ call: CAPPluginCall) {
        guard self.isInitialized else {
            call.reject("camera not started")
            return
        }

        guard let gridMode = call.getString("gridMode") else {
            call.reject("gridMode parameter is required")
            return
        }

        self.gridMode = gridMode

        // Update grid overlay
        DispatchQueue.main.async {
            if gridMode == "none" {
                self.cameraController.removeGridOverlay()
            } else {
                self.cameraController.addGridOverlay(to: self.previewView, gridMode: gridMode)
            }
        }

        call.resolve()
    }

    @objc func getGridMode(_ call: CAPPluginCall) {
        guard self.isInitialized else {
            call.reject("camera not started")
            return
        }
        call.resolve(["gridMode": self.gridMode])
    }

    @objc func appDidBecomeActive() {
        if self.isInitialized {
            DispatchQueue.main.async {
                self.makeWebViewTransparent()
            }
        }
    }

    @objc func appWillEnterForeground() {
        if self.isInitialized {
            DispatchQueue.main.async {
                self.makeWebViewTransparent()
            }
        }
    }

    struct CameraInfo {
        let deviceID: String
        let position: String
        let pictureSizes: [CGSize]
    }

    func getSupportedPictureSizes() -> [CameraInfo] {
        var cameraInfos = [CameraInfo]()

        // Discover all available cameras
        let deviceTypes: [AVCaptureDevice.DeviceType] = [
            .builtInWideAngleCamera,
            .builtInUltraWideCamera,
            .builtInTelephotoCamera,
            .builtInDualCamera,
            .builtInDualWideCamera,
            .builtInTripleCamera,
            .builtInTrueDepthCamera
        ]

        let session = AVCaptureDevice.DiscoverySession(
            deviceTypes: deviceTypes,
            mediaType: .video,
            position: .unspecified
        )

        let devices = session.devices

        for device in devices {
            // Determine the position of the camera
            var position = "Unknown"
            switch device.position {
            case .front:
                position = "Front"
            case .back:
                position = "Back"
            case .unspecified:
                position = "Unspecified"
            @unknown default:
                position = "Unknown"
            }

            var pictureSizes = [CGSize]()

            // Get supported formats
            for format in device.formats {
                let description = format.formatDescription
                let dimensions = CMVideoFormatDescriptionGetDimensions(description)
                let size = CGSize(width: CGFloat(dimensions.width), height: CGFloat(dimensions.height))
                if !pictureSizes.contains(size) {
                    pictureSizes.append(size)
                }
            }

            // Sort sizes in descending order (largest to smallest)
            pictureSizes.sort { $0.width * $0.height > $1.width * $1.height }

            let cameraInfo = CameraInfo(deviceID: device.uniqueID, position: position, pictureSizes: pictureSizes)
            cameraInfos.append(cameraInfo)
        }

        return cameraInfos
    }

    @objc func getSupportedPictureSizes(_ call: CAPPluginCall) {
        let cameraInfos = getSupportedPictureSizes()
        call.resolve([
            "supportedPictureSizes": cameraInfos.map {
                return [
                    "facing": $0.position,
                    "supportedPictureSizes": $0.pictureSizes.map { size in
                        return [
                            "width": String(describing: size.width),
                            "height": String(describing: size.height)
                        ]
                    }
                ]
            }
        ])
    }

    @objc func start(_ call: CAPPluginCall) {
        print("[CameraPreview] 🚀 START CALLED at \(Date())")

        // Log all received settings
        print("[CameraPreview] 📋 Settings received:")
        print("  - position: \(call.getString("position") ?? "rear")")
        print("  - deviceId: \(call.getString("deviceId") ?? "nil")")
        print("  - enableVideoMode: \(call.getBool("enableVideoMode") ?? call.getBool("cameraMode") ?? false)")
        print("  - width: \(call.getInt("width") ?? 0)")
        print("  - height: \(call.getInt("height") ?? 0)")
        print("  - x: \(call.getInt("x") ?? -1)")
        print("  - y: \(call.getInt("y") ?? -1)")
        print("  - paddingBottom: \(call.getInt("paddingBottom") ?? 0)")
        print("  - rotateWhenOrientationChanged: \(call.getBool("rotateWhenOrientationChanged") ?? true)")
        print("  - toBack: \(call.getBool("toBack") ?? true)")
        print("  - storeToFile: \(call.getBool("storeToFile") ?? false)")
        print("  - disableAudio: \(call.getBool("disableAudio") ?? true)")
        print("  - aspectRatio: \(call.getString("aspectRatio") ?? "4:3")")
        print("  - gridMode: \(call.getString("gridMode") ?? "none")")
        print("  - positioning: \(call.getString("positioning") ?? "top")")
        print("  - initialZoomLevel: \(call.getFloat("initialZoomLevel") ?? 1.0)")
        print("  - disableFocusIndicator: \(call.getBool("disableFocusIndicator") ?? false)")
        print("  - force: \(call.getBool("force") ?? false)")
        print("  - videoQuality: \(call.getString("videoQuality") ?? "high")")
        print("  - videoStabilizationMode: \(call.getString("videoStabilizationMode") ?? "off")")
        print("  - allowHapticsAndSystemSoundsDuringRecording: \(call.getBool("allowHapticsAndSystemSoundsDuringRecording") ?? false)")

        let force = call.getBool("force") ?? false

        // If force is true, kill everything and restart no matter what
        if force {
            if let pendingStartCall = self.pendingStartCall, !self.hasResolvedStartCall {
                self.failPendingStart(pendingStartCall, message: "Camera start cancelled")
            }
            let captureLifecycleBusy = DispatchQueue.main.sync {
                self.cameraController.isCapturingPhoto || self.cameraController.stopRequestedAfterCapture
            }
            if self.isInitializing || self.isInitialized || captureLifecycleBusy {
                self.startGeneration += 1
                self.cancelFirstFrameTimeout()
                // Force stop everything synchronously
                DispatchQueue.main.sync {
                    self.cameraController.removeGridOverlay()
                    if let previewView = self.previewView {
                        previewView.removeFromSuperview()
                        self.previewView = nil
                    }
                    self.removeWebViewSizeObserver()

                    // Restore webView to opaque state with original background
                    if let webView = self.webView {
                        webView.isOpaque = true
                        // Restore the original background colors that were saved
                        self.restoreWebViewBackground(webView)
                    }

                    // Force stop the camera controller regardless of state
                    self.cameraController.stopRequestedAfterCapture = false
                    self.cameraController.cleanup()
                    NotificationCenter.default.removeObserver(self, name: UIDevice.orientationDidChangeNotification, object: nil)
                    if self.isGeneratingDeviceOrientationNotifications {
                        UIDevice.current.endGeneratingDeviceOrientationNotifications()
                        self.isGeneratingDeviceOrientationNotifications = false
                    }
                    self.isInitialized = false
                    self.isInitializing = false
                }
            }
        } else {
            // Normal checks only when force is false
            if self.isInitializing {
                call.reject("camera initialization in progress")
                return
            }
            if self.isInitialized {
                call.reject("camera already started")
                return
            }
            // Guard against starting while a deferred stop is pending due to in-flight capture
            let captureLifecycleBusy = DispatchQueue.main.sync {
                self.cameraController.isCapturingPhoto || self.cameraController.stopRequestedAfterCapture
            }
            if captureLifecycleBusy {
                call.reject("camera is stopping or busy, please retry shortly")
                return
            }
        }

        let hasAspectRatio = call.getString("aspectRatio") != nil
        let hasWidth = call.getInt("width") != nil
        let hasHeight = call.getInt("height") != nil
        if hasAspectRatio && (hasWidth || hasHeight) {
            call.reject("Cannot set both aspectRatio and size (width/height). Use setPreviewSize after start.")
            return
        }

        let captureResolutionParseResult = CaptureResolutionSupport.parseStartCaptureResolution(call.getObject("captureResolution"))
        if captureResolutionParseResult.isError {
            call.reject(captureResolutionParseResult.errorMessage ?? "Invalid captureResolution")
            return
        }
        if captureResolutionParseResult.width != nil, captureResolutionParseResult.height != nil {
            if #unavailable(iOS 16.0) {
                call.reject("captureResolution requires iOS 16 or later")
                return
            }
        }

        self.isInitializing = true
        self.hasResolvedStartCall = false
        self.pendingStartCall = call
        self.startGeneration += 1
        let startToken = self.startGeneration

        self.cameraController.setConfiguredCaptureResolution(
            width: captureResolutionParseResult.width,
            height: captureResolutionParseResult.height
        )

        self.cameraPosition = call.getString("position") ?? "rear"
        let deviceId = call.getString("deviceId")
        let cameraMode = call.getBool("enableVideoMode") ?? call.getBool("cameraMode") ?? false

        // Set width - use screen width if not provided or if 0
        if let width = call.getInt("width"), width > 0 {
            self.width = CGFloat(width)
            self.widthIsExplicit = true
        } else {
            self.width = UIScreen.main.bounds.size.width
            self.widthIsExplicit = false
        }

        // Set height - use screen height if not provided or if 0
        if let height = call.getInt("height"), height > 0 {
            self.height = CGFloat(height)
            self.heightIsExplicit = true
        } else {
            self.height = UIScreen.main.bounds.size.height
            self.heightIsExplicit = false
        }

        // Set x position - use exact CSS pixel value from web view, or mark for centering
        if let xPosition = call.getInt("x") {
            self.posX = CGFloat(xPosition)
        } else {
            self.posX = -1 // Use -1 to indicate auto-centering
        }

        // Set y position - use exact CSS pixel value from web view, or mark for centering
        if let yPosition = call.getInt("y") {
            self.posY = CGFloat(yPosition)
        } else {
            self.posY = -1 // Use -1 to indicate auto-centering
        }
        if let paddingBottomValue = call.getInt("paddingBottom") {
            self.paddingBottom = CGFloat(paddingBottomValue)
        }

        self.rotateWhenOrientationChanged = call.getBool("rotateWhenOrientationChanged") ?? true
        self.toBack = call.getBool("toBack") ?? true
        self.storeToFile = call.getBool("storeToFile") ?? false
        self.disableAudio = call.getBool("disableAudio") ?? true
        // Default to 4:3 aspect ratio if not provided
        self.aspectRatio = call.getString("aspectRatio") ?? "4:3"
        // Default to 'contain' aspect mode if not provided
        self.aspectMode = call.getString("aspectMode") ?? "contain"
        self.gridMode = call.getString("gridMode") ?? "none"
        self.positioning = call.getString("positioning") ?? "top"
        self.disableFocusIndicator = call.getBool("disableFocusIndicator") ?? false

        // Default to high if not provided
        let videoQuality = call.getString("videoQuality") ?? "high"
        self.cameraController.setPreviewVideoBitrate(
            VideoRecordingOptions.parseVideoBitrate(from: call.options["videoBitrate"])
        )
        let videoStabilizationMode = call.getString("videoStabilizationMode")
        self.pendingStartBarcodeScannerOptions = self.barcodeScannerStartOptions(from: call)

        let initialZoomLevel = call.getFloat("initialZoomLevel")
        let allowHapticsAndSystemSoundsDuringRecording = call.getBool("allowHapticsAndSystemSoundsDuringRecording") ?? false

        let beginStart: () -> Void = {
            if (self.cameraController.captureSession?.isRunning ?? false) && !force {
                DispatchQueue.main.async {
                    self.isInitializing = false
                    call.reject("camera already started")
                }
                return
            }

            if let videoStabilizationMode = videoStabilizationMode {
                do {
                    try self.cameraController.setVideoStabilizationMode(videoStabilizationMode)
                } catch {
                    DispatchQueue.main.async {
                        self.isInitializing = false
                        self.pendingStartBarcodeScannerOptions = nil
                        call.reject("Failed to set video stabilization mode: \(error.localizedDescription)")
                    }
                    return
                }
            }

            self.cameraController.onCameraInterrupted = { [weak self] reason, audioDropped in
                self?.notifyListeners("cameraInterrupted", data: [
                    "reason": reason,
                    "audioDropped": audioDropped
                ])
            }
            self.cameraController.onCameraInterruptionEnded = { [weak self] in
                self?.notifyListeners("cameraInterruptionEnded", data: [:])
            }
            self.cameraController.onStartFailure = { [weak self] error in
                guard let self = self, startToken == self.startGeneration, !self.hasResolvedStartCall else { return }
                DispatchQueue.main.async {
                    self.failPendingStart(call, message: error.localizedDescription)
                }
            }

            self.cameraController.prepare(cameraPosition: self.cameraPosition, deviceId: deviceId, disableAudio: self.disableAudio, cameraMode: cameraMode, aspectRatio: self.aspectRatio, aspectMode: self.aspectMode, initialZoomLevel: initialZoomLevel, disableFocusIndicator: self.disableFocusIndicator, videoQuality: videoQuality, allowHapticsAndSystemSoundsDuringRecording: allowHapticsAndSystemSoundsDuringRecording, startToken: startToken) { error in
                if let error = error {
                    print(error)
                    DispatchQueue.main.async {
                        guard startToken == self.startGeneration else { return }
                        self.failPendingStart(call, message: error.localizedDescription)
                    }
                    return
                }

                DispatchQueue.main.async {
                    guard startToken == self.startGeneration, !self.hasResolvedStartCall else {
                        return
                    }
                    if self.rotateWhenOrientationChanged == true {
                        UIDevice.current.beginGeneratingDeviceOrientationNotifications()
                        self.isGeneratingDeviceOrientationNotifications = true
                        NotificationCenter.default.addObserver(self,
                                                               selector: #selector(self.handleOrientationChange),
                                                               name: UIDevice.orientationDidChangeNotification,
                                                               object: nil)
                    }
                    self.completeStartCamera(call: call, startToken: startToken)
                }
            }
        }

        let handleDenied: (AVAuthorizationStatus) -> Void = { _ in
            DispatchQueue.main.async {
                guard startToken == self.startGeneration else { return }
                self.failPendingStart(call, message: "camera permission denied. enable camera access in Settings.", errorCode: "cameraPermissionDenied")
            }
        }

        let authorizationStatus = AVCaptureDevice.authorizationStatus(for: .video)

        switch authorizationStatus {
        case .authorized:
            beginStart()
        case .notDetermined:
            AVCaptureDevice.requestAccess(for: .video) { granted in
                guard startToken == self.startGeneration else { return }
                if granted {
                    beginStart()
                } else {
                    let currentStatus = AVCaptureDevice.authorizationStatus(for: .video)
                    handleDenied(currentStatus)
                }
            }
        case .denied, .restricted:
            handleDenied(authorizationStatus)
        @unknown default:
            handleDenied(authorizationStatus)
        }
    }

    private func cancelFirstFrameTimeout() {
        self.firstFrameTimeoutWorkItem?.cancel()
        self.firstFrameTimeoutWorkItem = nil
    }

    private func teardownAfterFailedStart() {
        self.cameraController.removeGridOverlay()
        if let previewView = self.previewView {
            previewView.removeFromSuperview()
            self.previewView = nil
        }
        self.removeWebViewSizeObserver()
        if let webView = self.webView {
            webView.isOpaque = true
            self.restoreWebViewBackground(webView)
        }
        NotificationCenter.default.removeObserver(self, name: UIDevice.orientationDidChangeNotification, object: nil)
        if self.isGeneratingDeviceOrientationNotifications {
            UIDevice.current.endGeneratingDeviceOrientationNotifications()
            self.isGeneratingDeviceOrientationNotifications = false
        }
        self.cameraController.invalidateActivePrepare()
        self.cameraController.cleanup()
    }

    private func failPendingStart(_ call: CAPPluginCall, message: String, errorCode: String? = nil) {
        let applyFailure = { [weak self] in
            guard let self = self else { return }
            guard !self.hasResolvedStartCall else { return }
            self.hasResolvedStartCall = true
            self.pendingStartCall = nil
            self.cancelFirstFrameTimeout()
            self.cameraController.firstFrameReadyCallback = nil
            self.cameraController.onStartFailure = nil
            self.teardownAfterFailedStart()
            self.isInitializing = false
            self.isInitialized = false
            self.pendingStartBarcodeScannerOptions = nil
            if let errorCode = errorCode {
                call.reject(message, errorCode)
            } else {
                call.reject(message)
            }
        }

        if Thread.isMainThread {
            applyFailure()
        } else {
            DispatchQueue.main.sync {
                applyFailure()
            }
        }
    }

    private func scheduleFirstFrameTimeout(for call: CAPPluginCall, startToken: UInt) {
        self.cancelFirstFrameTimeout()
        let workItem = DispatchWorkItem { [weak self] in
            guard let self = self, startToken == self.startGeneration, !self.hasResolvedStartCall else { return }
            self.failPendingStart(call, message: "Camera preview failed to start: timed out waiting for the first frame")
        }
        self.firstFrameTimeoutWorkItem = workItem
        DispatchQueue.main.asyncAfter(deadline: .now() + 30, execute: workItem)
    }

    private func completeStartCamera(call: CAPPluginCall, startToken: UInt) {
        guard startToken == self.startGeneration else { return }
        // The web view may have resized (fold, unfold, Split View) while the session was being
        // prepared: fit auto-sized dimensions to the current screen, as start() would pick them
        // now, before the first layout. The observer installed below takes the current size as
        // its baseline, so it would not report that change. Explicit dimensions are kept.
        let startDimensions = PreviewResizeLayout.dimensions(
            width: self.width,
            height: self.height,
            widthIsExplicit: self.widthIsExplicit,
            heightIsExplicit: self.heightIsExplicit,
            screenSize: UIScreen.main.bounds.size
        )
        self.width = startDimensions.width
        self.height = startDimensions.height
        // Create and configure the preview view first
        self.updateCameraFrame()

        // Add preview view to hierarchy first
        self.webView?.addSubview(self.previewView)
        if self.toBack == true {
            self.webView?.sendSubviewToBack(self.previewView)
        }
        self.installWebViewSizeObserver()

        // Make webview transparent
        self.makeWebViewTransparent()

        // Don't block on orientation update - it's already set during layer creation
        // Just update asynchronously if needed for future rotations
        DispatchQueue.main.async { [weak self] in
            self?.cameraController.updateVideoOrientation()
        }

        // Configure preview layer - it's already hidden from CameraController
        try? self.cameraController.displayPreview(on: self.previewView)
        // Do not attach native gestures; focus/zoom are controlled from JS for parity

        // Add grid overlay if enabled
        if self.gridMode != "none" {
            self.cameraController.addGridOverlay(to: self.previewView, gridMode: self.gridMode)
        }

        // Setup observers for device rotation and app state changes
        if self.rotateWhenOrientationChanged == true {
            NotificationCenter.default.addObserver(self, selector: #selector(CameraPreview.rotated), name: UIDevice.orientationDidChangeNotification, object: nil)
        }
        NotificationCenter.default.addObserver(self, selector: #selector(CameraPreview.appDidBecomeActive), name: UIApplication.didBecomeActiveNotification, object: nil)
        NotificationCenter.default.addObserver(self, selector: #selector(CameraPreview.appWillEnterForeground), name: UIApplication.willEnterForegroundNotification, object: nil)

        self.isInitializing = false
        self.isInitialized = true

        // Set up callback to wait for first frame before resolving
        self.cameraController.firstFrameReadyCallback = { [weak self] in
            guard let self = self, startToken == self.startGeneration else { return }

            DispatchQueue.main.async {
                guard startToken == self.startGeneration else { return }
                self.resolveStartCall(call, returnedObject: self.visiblePreviewSizeJSObject())
            }
        }

        self.scheduleFirstFrameTimeout(for: call, startToken: startToken)

        // If already received first frame (unlikely but possible), resolve immediately on main thread
        if self.cameraController.hasReceivedFirstFrame {
            DispatchQueue.main.async {
                guard startToken == self.startGeneration else { return }
                self.resolveStartCall(call, returnedObject: self.visiblePreviewSizeJSObject())
            }
        }
    }

    private func barcodeScannerStartOptions(from call: CAPPluginCall) -> (formats: [String], detectionInterval: Int)? {
        if call.getBool("barcodeScanner") == true {
            return (formats: [], detectionInterval: 500)
        }

        guard let options = call.getObject("barcodeScanner") else {
            return nil
        }

        let formats = options["formats"] as? [String] ?? []
        let detectionInterval = (options["detectionInterval"] as? Int) ?? (options["detectionInterval"] as? NSNumber)?.intValue ?? 500
        return (formats: formats, detectionInterval: detectionInterval)
    }

    private func resolveStartCall(_ call: CAPPluginCall, returnedObject: JSObject) {
        guard !hasResolvedStartCall else { return }
        hasResolvedStartCall = true
        pendingStartCall = nil
        cancelFirstFrameTimeout()
        cameraController.firstFrameReadyCallback = nil
        cameraController.onStartFailure = nil

        if let options = pendingStartBarcodeScannerOptions {
            do {
                try self.cameraController.startBarcodeScanner(formats: options.formats, detectionIntervalMs: options.detectionInterval) { [weak self] barcodes in
                    self?.notifyListeners("barcodeScanned", data: ["barcodes": barcodes])
                }
            } catch {
                self.pendingStartBarcodeScannerOptions = nil
                call.reject("Failed to start barcode scanner: \(error.localizedDescription)")
                return
            }
            self.pendingStartBarcodeScannerOptions = nil
        }

        call.resolve(returnedObject)
    }

    @objc func flip(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }

        // Ensure UI operations happen on main thread
        DispatchQueue.main.async {
            // Disable user interaction during flip
            self.previewView.isUserInteractionEnabled = false

            do {
                try self.cameraController.switchCameras()

                // Update preview layer frame without animation
                CATransaction.begin()
                CATransaction.setDisableActions(true)

                // Preserve aspect ratio if it was set (unless cover mode is requested)
                if let previewLayer = self.cameraController.previewLayer {
                    if self.cameraController.requestedAspectMode == "cover" {
                        previewLayer.frame = self.previewView.bounds
                    } else if let aspectRatio = self.cameraController.requestedAspectRatio {
                        let frame = self.cameraController.calculateAspectRatioFrame(for: aspectRatio, in: self.previewView.bounds)
                        previewLayer.frame = frame
                    } else {
                        // No aspect ratio set, use full bounds
                        previewLayer.frame = self.previewView.bounds
                    }

                    // Set videoGravity based on aspectMode
                    previewLayer.videoGravity = self.cameraController.requestedAspectMode == "cover" ? .resizeAspectFill : .resizeAspect
                    // Keep grid overlay in sync with preview if it exists
                    if let gridOverlay = self.cameraController.gridOverlayView {
                        gridOverlay.frame = previewLayer.frame
                    }
                }

                CATransaction.commit()

                self.previewView.isUserInteractionEnabled = true

                // Ensure webview remains transparent after flip
                self.makeWebViewTransparent()

                call.resolve()
            } catch {
                self.previewView.isUserInteractionEnabled = true
                print("Failed to flip camera: \(error.localizedDescription)")
                call.reject("Failed to flip camera: \(error.localizedDescription)")
            }
        }
    }

    @objc func stop(_ call: CAPPluginCall) {
        let force = call.getBool("force") ?? false

        // If force is true, skip all checks and force stop
        if !force {
            if self.isInitializing {
                call.reject("cannot stop camera while initialization is in progress")
                return
            }
            if !self.isInitialized {
                call.reject("camera not initialized")
                return
            }
        }

        // UI operations must be on main thread
        DispatchQueue.main.async {
            if !self.hasResolvedStartCall, let pendingStartCall = self.pendingStartCall {
                self.failPendingStart(pendingStartCall, message: "Camera start cancelled")
            }

            // If a photo capture is in-flight, defer cleanup until it finishes,
            // but hide the preview immediately so UI can close.
            self.cameraController.removeGridOverlay()
            if let previewView = self.previewView {
                previewView.removeFromSuperview()
                self.previewView = nil
            }
            self.removeWebViewSizeObserver()

            // Restore webView to opaque state with original background
            if let webView = self.webView {
                webView.isOpaque = true
                // Restore the original background colors that were saved
                self.restoreWebViewBackground(webView)
            }

            self.startGeneration += 1
            self.cancelFirstFrameTimeout()
            self.isInitialized = false
            self.isInitializing = false

            // Remove notification observers regardless
            NotificationCenter.default.removeObserver(self)
            NotificationCenter.default.removeObserver(self, name: UIDevice.orientationDidChangeNotification, object: nil)
            if self.isGeneratingDeviceOrientationNotifications {
                UIDevice.current.endGeneratingDeviceOrientationNotifications()
                self.isGeneratingDeviceOrientationNotifications = false
            }

            self.cameraController.cancelPendingSampleCapture()

            if CaptureLifecycleCoordination.handleStop(
                state: &self.cameraController.captureLifecycle,
                force: force
            ) {
                self.cameraController.cleanup()
            }

            call.resolve()
        }
    }

    override public func checkPermissions(_ call: CAPPluginCall) {
        let disableAudio = call.getBool("disableAudio") ?? true
        let cameraStatus = self.mapAuthorizationStatus(AVCaptureDevice.authorizationStatus(for: .video))

        var result: [String: Any] = [
            "camera": cameraStatus
        ]

        if disableAudio == false {
            let audioPermission = AVAudioSession.sharedInstance().recordPermission
            result["microphone"] = self.mapAudioPermission(audioPermission)
        }

        call.resolve(result)
    }

    override public func requestPermissions(_ call: CAPPluginCall) {
        let disableAudio = call.getBool("disableAudio") ?? true
        self.disableAudio = disableAudio

        let title = call.getString("title") ?? "Camera Permission Needed"
        let message = call.getString("message") ?? "Enable camera access in Settings to use the preview."
        let openSettingsText = call.getString("openSettingsButtonTitle") ?? "Open Settings"
        let cancelText = call.getString("cancelButtonTitle") ?? "Cancel"
        let showSettingsAlert = call.getBool("showSettingsAlert") ?? false

        var currentCameraStatus = AVCaptureDevice.authorizationStatus(for: .video)
        let audioSession = AVAudioSession.sharedInstance()
        var currentAudioStatus: AVAudioSession.RecordPermission? = disableAudio ? nil : audioSession.recordPermission

        let dispatchGroup = DispatchGroup()
        var pendingRequests = 0

        if currentCameraStatus == .notDetermined {
            pendingRequests += 1
            dispatchGroup.enter()
            AVCaptureDevice.requestAccess(for: .video) { granted in
                currentCameraStatus = granted ? .authorized : .denied
                dispatchGroup.leave()
            }
        }

        if let audioStatus = currentAudioStatus,
           audioStatus == .undetermined {
            pendingRequests += 1
            dispatchGroup.enter()
            audioSession.requestRecordPermission { granted in
                currentAudioStatus = granted ? .granted : .denied
                dispatchGroup.leave()
            }
        }

        let finalizeResponse: () -> Void = { [weak self] in
            guard let self = self else { return }

            let cameraResult = self.mapAuthorizationStatus(currentCameraStatus)
            var result: [String: Any] = [
                "camera": cameraResult
            ]

            if let audioStatus = currentAudioStatus {
                result["microphone"] = self.mapAudioPermission(audioStatus)
            }

            let shouldShowAlert = showSettingsAlert &&
                (cameraResult == "denied" ||
                    ((result["microphone"] as? String) == "denied"))

            guard shouldShowAlert else {
                call.resolve(result)
                return
            }

            self.presentCameraPermissionAlert(title: title,
                                              message: message,
                                              openSettingsText: openSettingsText,
                                              cancelText: cancelText) {
                call.resolve(result)
            }
        }

        if pendingRequests == 0 {
            DispatchQueue.main.async(execute: finalizeResponse)
        } else {
            dispatchGroup.notify(queue: .main, execute: finalizeResponse)
        }
    }
    // Get user's cache directory path
    @objc func getTempFilePath() -> URL {
        let path = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask)[0]
        let identifier = UUID()
        let randomIdentifier = identifier.uuidString.replacingOccurrences(of: "-", with: "")
        let finalIdentifier = String(randomIdentifier.prefix(8))
        let fileName="cpcp_capture_"+finalIdentifier+".jpg"
        let fileUrl=path.appendingPathComponent(fileName)
        return fileUrl
    }

    private func stopExifHeadingUpdatesAfterAbortedCapture() {
        let work = {
            self.locationManager?.stopUpdatingHeading()
            self.currentHeading = CaptureExifHeadingLifecycle.heading(
                after: .captureExifFinished,
                current: self.currentHeading
            )
        }
        if Thread.isMainThread {
            work()
        } else {
            DispatchQueue.main.async(execute: work)
        }
    }

    private func rejectUnlessCameraRunning(_ call: CAPPluginCall) -> Bool {
        let canCapture: Bool = {
            if Thread.isMainThread {
                return CaptureReadiness.canPerformCapture(
                    isInitialized: self.isInitialized,
                    isCaptureSessionRunning: self.cameraController.captureSession?.isRunning ?? false
                )
            }
            return DispatchQueue.main.sync {
                CaptureReadiness.canPerformCapture(
                    isInitialized: self.isInitialized,
                    isCaptureSessionRunning: self.cameraController.captureSession?.isRunning ?? false
                )
            }
        }()
        if !canCapture {
            call.reject("Camera is not running")
            return false
        }
        return true
    }

    @objc func capture(_ call: CAPPluginCall) {
        print("[CameraPreview] capture called with options: \(call.options ?? [:])")
        guard rejectUnlessCameraRunning(call) else {
            return
        }
        let captureRotationDegrees = CaptureRotation.parseDegrees(from: call)
        if CaptureRotation.isInvalidSentinel(captureRotationDegrees) {
            call.reject(CaptureRotation.invalidRotationMessage)
            return
        }
        let withExifLocation = call.getBool("withExifLocation", false)
        print("[CameraPreview] capture called, withExifLocation: \(withExifLocation)")

        if withExifLocation {
            print("[CameraPreview] Location required for capture")

            // Check location services before main thread dispatch
            guard CLLocationManager.locationServicesEnabled() else {
                print("[CameraPreview] Location services are disabled")
                call.reject("Location services are disabled")
                return
            }

            // Check if Info.plist has the required key
            guard Bundle.main.object(forInfoDictionaryKey: "NSLocationWhenInUseUsageDescription") != nil else {
                print("[CameraPreview] ERROR: NSLocationWhenInUseUsageDescription key missing from Info.plist")
                call.reject("NSLocationWhenInUseUsageDescription key missing from Info.plist. Add this key with a description of how your app uses location.")
                return
            }

            // Ensure location manager setup happens on main thread
            DispatchQueue.main.async {
                if self.locationManager == nil {
                    self.locationManager = CLLocationManager()
                    self.locationManager?.delegate = self
                    self.locationManager?.desiredAccuracy = kCLLocationAccuracyBest
                }

                // Check current authorization status
                let currentStatus = self.locationManager?.authorizationStatus ?? .notDetermined

                switch currentStatus {
                case .authorizedWhenInUse, .authorizedAlways:
                    // Already authorized, get location and capture
                    self.getCurrentLocation { _ in
                        self.performCapture(call: call)
                    }

                case .denied, .restricted:
                    // Permission denied
                    print("[CameraPreview] Location permission denied")
                    call.reject("Location permission denied")

                case .notDetermined:
                    // Need to request permission
                    print("[CameraPreview] Location permission not determined, requesting...")
                    // Save the call for the delegate callback
                    print("[CameraPreview] Saving call for location authorization flow")
                    self.bridge?.saveCall(call)
                    self.permissionCallID = call.callbackId
                    self.waitingForLocation = true

                    // Request authorization - this will trigger locationManagerDidChangeAuthorization
                    print("[CameraPreview] Requesting location authorization...")
                    self.locationManager?.requestWhenInUseAuthorization()
                // The delegate will handle the rest

                @unknown default:
                    print("[CameraPreview] Unknown authorization status")
                    call.reject("Unknown location permission status")
                }
            }
        } else {
            print("[CameraPreview] No location required, performing capture directly")
            self.performCapture(call: call)
        }
    }

    private func performCapture(call: CAPPluginCall) {
        print("[CameraPreview] performCapture called")
        guard rejectUnlessCameraRunning(call) else {
            if call.getBool("withExifLocation", false) ?? false {
                self.stopExifHeadingUpdatesAfterAbortedCapture()
            }
            return
        }
        print("[CameraPreview] Call parameters: \(call.options ?? [:])")
        let quality = call.getFloat("quality", 85)
        let saveToGallery = call.getBool("saveToGallery", false)
        let withExifLocation = call.getBool("withExifLocation", false)
        let embedTimestamp = call.getBool("embedTimestamp", false) ?? false
        let embedLocationRequested = call.getBool("embedLocation", false) ?? false
        let effectiveEmbedLocation = (withExifLocation ?? false) && embedLocationRequested
        let width = call.getInt("width")
        let height = call.getInt("height")
        let photoQualityPrioritization = call.getString("photoQualityPrioritization", "speed")
        let mirrorFrontCamera = call.getBool("mirrorFrontCamera", false) ?? false
        let captureOrientation = call.getString("orientation", CaptureOrientationResolver.orientationDevice)
        let captureRotationDegrees = CaptureRotation.parseDegrees(from: call)

        print("[CameraPreview] Raw parameter values - width: \(String(describing: width)), height: \(String(describing: height))")

        print("[CameraPreview] Capture params - quality: \(quality), saveToGallery: \(saveToGallery), withExifLocation: \(withExifLocation ?? false), embedTimestamp: \(embedTimestamp), embedLocation: \(effectiveEmbedLocation) (requested=\(embedLocationRequested)), width: \(width ?? -1), height: \(height ?? -1), mirrorFrontCamera: \(mirrorFrontCamera), orientation: \(captureOrientation ?? CaptureOrientationResolver.orientationDevice)")
        print("[CameraPreview] Current location: \(self.currentLocation?.description ?? "nil")")
        // Safely read frame from main thread for logging
        let (previewWidth, previewHeight): (CGFloat, CGFloat) = {
            if Thread.isMainThread {
                return (self.previewView?.frame.width ?? 0, self.previewView?.frame.height ?? 0)
            }
            var width: CGFloat = 0
            var height: CGFloat = 0
            DispatchQueue.main.sync {
                width = self.previewView?.frame.width ?? 0
                height = self.previewView?.frame.height ?? 0
            }
            return (width, height)
        }()
        print("[CameraPreview] Preview dimensions: \(previewWidth)x\(previewHeight)")

        let capturedFromFrontCamera = self.cameraController.currentCameraPosition == .front
        let gpsForThisCapture = (withExifLocation ?? false) ? self.currentLocation : nil
        let locationForExif = (withExifLocation ?? false) ? self.currentLocation : nil
        let storeToFile = self.storeToFile
        self.cameraController.captureImage(width: width, height: height, quality: quality, gpsLocation: gpsForThisCapture, embedTimestamp: embedTimestamp, embedLocation: effectiveEmbedLocation, photoQualityPrioritization: photoQualityPrioritization, captureOrientationMode: captureOrientation, captureRotationDegrees: captureRotationDegrees) { (image, originalPhotoData, _, error) in
            print("[CameraPreview] captureImage callback received")
            CapturePhotoProcessingQueue.async {
                print("[CameraPreview] Processing capture on background queue (isMain=\(Thread.isMainThread))")
                defer {
                    if withExifLocation ?? false {
                        DispatchQueue.main.async {
                            self.locationManager?.stopUpdatingHeading()
                            self.currentHeading = CaptureExifHeadingLifecycle.heading(
                                after: .captureExifFinished,
                                current: self.currentHeading
                            )
                        }
                    }
                }
                if let error = error {
                    print("[CameraPreview] Capture error: \(error.localizedDescription)")
                    call.reject(error.localizedDescription)
                    return
                }

                guard let capturedImage = image else {
                    print("[CameraPreview] Failed to create image data with EXIF")
                    call.reject("Failed to create image data with EXIF")
                    return
                }

                let imageToEncode: UIImage
                if mirrorFrontCamera, capturedFromFrontCamera {
                    imageToEncode = self.cameraController.mirrorImageHorizontally(capturedImage)
                } else {
                    imageToEncode = capturedImage
                }

                let headingForExif: CLHeading?
                if withExifLocation ?? false {
                    headingForExif = CaptureExifHeadingReader.readCurrentHeading { self.currentHeading }
                } else {
                    headingForExif = nil
                }

                guard let imageDataWithExif = CaptureImageExifEncoder.createImageData(
                    from: imageToEncode,
                    quality: Int(quality),
                    location: locationForExif,
                    heading: headingForExif,
                    originalPhotoData: originalPhotoData
                )
                else {
                    print("[CameraPreview] Failed to create image data with EXIF")
                    call.reject("Failed to create image data with EXIF")
                    return
                }

                print("[CameraPreview] Image data created, size: \(imageDataWithExif.count) bytes")

                let exifData = self.getExifData(from: imageDataWithExif)

                var result = JSObject()
                result["exif"] = exifData

                if storeToFile == false {
                    let base64Image = imageDataWithExif.base64EncodedString()
                    result["value"] = base64Image
                } else {
                    do {
                        let fileUrl = self.getTempFilePath()
                        try imageDataWithExif.write(to: fileUrl)
                        result["value"] = fileUrl.absoluteString
                    } catch {
                        call.reject("Error writing image to file")
                        return
                    }
                }

                if saveToGallery {
                    print("[CameraPreview] Saving to gallery asynchronously...")
                    DispatchQueue.global(qos: .utility).async {
                        self.saveImageDataToGallery(imageData: imageDataWithExif) { success, error in
                            print("[CameraPreview] Save to gallery completed, success: \(success), error: \(error?.localizedDescription ?? "none")")
                        }
                    }
                }

                print("[CameraPreview] Resolving capture call from background queue")
                call.resolve(result)
            }
        }
    }

    private func getExifData(from imageData: Data) -> JSObject {
        guard let imageSource = CGImageSourceCreateWithData(imageData as CFData, nil),
              let imageProperties = CGImageSourceCopyPropertiesAtIndex(imageSource, 0, nil) as? [String: Any],
              let exifDict = imageProperties[kCGImagePropertyExifDictionary as String] as? [String: Any] else {
            return [:]
        }

        var exifData = JSObject()
        for (key, value) in exifDict {
            // Convert value to JSValue-compatible type
            if let stringValue = value as? String {
                exifData[key] = stringValue
            } else if let numberValue = value as? NSNumber {
                exifData[key] = numberValue
            } else if let boolValue = value as? Bool {
                exifData[key] = boolValue
            } else if let arrayValue = value as? [Any] {
                exifData[key] = arrayValue
            } else if let dictValue = value as? [String: Any] {
                exifData[key] = JSObject(_immutableCocoaDictionary: NSMutableDictionary(dictionary: dictValue))
            } else {
                // Convert other types to string as fallback
                exifData[key] = String(describing: value)
            }
        }

        return exifData
    }

    @objc func getSafeAreaInsets(_ call: CAPPluginCall) {
        DispatchQueue.main.async {
            var notchInset: CGFloat = 0
            var orientation: Int = 0

            // Get the current interface orientation
            let interfaceOrientation: UIInterfaceOrientation? = {
                return (UIApplication.shared.connectedScenes.first as? UIWindowScene)?.interfaceOrientation
            }()

            // Convert to orientation number (matching Android values for consistency)
            switch interfaceOrientation {
            case .portrait, .portraitUpsideDown:
                orientation = 1 // Portrait
            case .landscapeLeft, .landscapeRight:
                orientation = 2 // Landscape
            default:
                orientation = 0 // Unknown
            }

            // Get safe area insets
            if let windowScene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
               let window = windowScene.windows.first {
                let safeAreaInsets = window.safeAreaInsets

                switch interfaceOrientation {
                case .portrait:
                    // Portrait: notch is at the top
                    notchInset = safeAreaInsets.top
                case .portraitUpsideDown:
                    // Portrait upside down: notch is at the bottom (but we still call it "top" for consistency)
                    notchInset = safeAreaInsets.bottom
                case .landscapeLeft:
                    // Landscape left: notch is typically on the left
                    notchInset = safeAreaInsets.left
                case .landscapeRight:
                    // Landscape right: notch is typically on the right (but we use left for consistency with Android)
                    notchInset = safeAreaInsets.right
                default:
                    // Unknown orientation, default to top
                    notchInset = safeAreaInsets.top
                }
            } else {
                // Fallback for iOS 14+: try to derive from any available window's safe area
                let anyWindow = UIApplication.shared
                    .connectedScenes
                    .compactMap { $0 as? UIWindowScene }
                    .flatMap { $0.windows }
                    .first
                notchInset = anyWindow?.safeAreaInsets.top ?? 0
            }

            let result: [String: Any] = [
                "orientation": orientation,
                "top": Double(notchInset)
            ]

            call.resolve(result)
        }
    }

    @objc func captureSample(_ call: CAPPluginCall) {
        guard rejectUnlessCameraRunning(call) else {
            return
        }
        let quality: Int = call.getInt("quality") ?? 85
        let mirrorFrontCamera = call.getBool("mirrorFrontCamera", false) ?? false
        let capturedFromFrontCamera = self.cameraController.currentCameraPosition == .front

        self.cameraController.captureSample { image, error in
            guard let image = image else {
                print("Image capture error: \(String(describing: error))")
                call.reject("Image capture error: \(String(describing: error))")
                return
            }

            var outputImage = image
            if mirrorFrontCamera, capturedFromFrontCamera {
                outputImage = self.cameraController.mirrorImageHorizontally(image)
            }
            let imageData = outputImage.jpegData(compressionQuality: CGFloat(quality)/100)

            if self.storeToFile == false {
                guard let imageBase64 = imageData?.base64EncodedString() else {
                    call.reject("Failed to encode image to base64")
                    return
                }
                call.resolve(["value": imageBase64])
            } else {
                do {
                    let fileUrl = self.getTempFilePath()
                    try imageData?.write(to: fileUrl)
                    call.resolve(["value": fileUrl.absoluteString])
                } catch {
                    call.reject("Error writing image to file")
                }
            }
        }
    }

    @objc func startBarcodeScanner(_ call: CAPPluginCall) {
        guard self.isInitialized else {
            call.reject("Camera is not running")
            return
        }

        let formats = call.getArray("formats") as? [String] ?? []
        let detectionInterval = call.getInt("detectionInterval") ?? 500

        do {
            try self.cameraController.startBarcodeScanner(formats: formats, detectionIntervalMs: detectionInterval) { [weak self] barcodes in
                self?.notifyListeners("barcodeScanned", data: ["barcodes": barcodes])
            }
            call.resolve()
        } catch {
            call.reject("Failed to start barcode scanner: \(error.localizedDescription)")
        }
    }

    @objc func stopBarcodeScanner(_ call: CAPPluginCall) {
        self.cameraController.stopBarcodeScanner()
        call.resolve()
    }

    @objc func getSupportedFlashModes(_ call: CAPPluginCall) {
        do {
            let supportedFlashModes = try self.cameraController.getSupportedFlashModes()
            call.resolve(["result": supportedFlashModes])
        } catch {
            call.reject("failed to get supported flash modes")
        }
    }

    @objc func getHorizontalFov(_ call: CAPPluginCall) {
        do {
            let horizontalFov = try self.cameraController.getHorizontalFov()
            call.resolve(["result": horizontalFov])
        } catch {
            call.reject("failed to get FOV")
        }
    }

    @objc func setFlashMode(_ call: CAPPluginCall) {
        guard let flashMode = call.getString("flashMode") else {
            call.reject("failed to set flash mode. required parameter flashMode is missing")
            return
        }
        do {
            var flashModeAsEnum: AVCaptureDevice.FlashMode?
            switch flashMode {
            case "off":
                flashModeAsEnum = AVCaptureDevice.FlashMode.off
            case "on":
                flashModeAsEnum = AVCaptureDevice.FlashMode.on
            case "auto":
                flashModeAsEnum = AVCaptureDevice.FlashMode.auto
            default: break
            }
            if let flashModeEnum = flashModeAsEnum {
                try self.cameraController.setFlashMode(flashMode: flashModeEnum)
            } else if flashMode == "torch" {
                try self.cameraController.setTorchMode()
            } else {
                call.reject("Flash Mode not supported")
                return
            }
            call.resolve()
        } catch {
            call.reject("failed to set flash mode")
        }
    }

    @objc func setVideoQuality(_ call: CAPPluginCall) {
        guard let quality = call.getString("quality") else {
            call.reject("quality is required")
            return
        }
        do {
            try self.cameraController.setVideoQuality(quality)
            call.resolve()
        } catch {
            call.reject("Failed to set video quality: \(error.localizedDescription)")
        }
    }

    @objc func getVideoQuality(_ call: CAPPluginCall) {
        call.resolve(["quality": self.cameraController.getVideoQuality()])
    }

    @objc func getSupportedVideoQualities(_ call: CAPPluginCall) {
        call.resolve(["qualities": self.cameraController.getSupportedVideoQualities()])
    }

    @objc func setVideoCodec(_ call: CAPPluginCall) {
        guard let codec = call.getString("codec") else {
            call.reject("codec is required")
            return
        }
        do {
            try self.cameraController.setVideoCodec(codec)
            call.resolve()
        } catch {
            call.reject("Failed to set video codec: \(error.localizedDescription)")
        }
    }

    @objc func getVideoCodec(_ call: CAPPluginCall) {
        call.resolve(["codec": self.cameraController.getVideoCodec()])
    }

    @objc func getSupportedVideoCodecs(_ call: CAPPluginCall) {
        call.resolve(["codecs": self.cameraController.getSupportedVideoCodecs()])
    }

    @objc func isVideoStabilizationSupported(_ call: CAPPluginCall) {
        call.resolve(["supported": self.cameraController.isVideoStabilizationSupported()])
    }

    @objc func getSupportedVideoStabilizationModes(_ call: CAPPluginCall) {
        call.resolve(["modes": self.cameraController.getSupportedVideoStabilizationModes()])
    }

    @objc func getVideoStabilizationMode(_ call: CAPPluginCall) {
        call.resolve(["mode": self.cameraController.getVideoStabilizationMode()])
    }

    @objc func setVideoStabilizationMode(_ call: CAPPluginCall) {
        guard let mode = call.getString("mode") else {
            call.reject("mode is required")
            return
        }
        do {
            try self.cameraController.setVideoStabilizationMode(mode)
            call.resolve()
        } catch {
            call.reject("Failed to set video stabilization mode: \(error.localizedDescription)")
        }
    }

    @objc func startRecordVideo(_ call: CAPPluginCall) {
        // Validate rotation first so a rejected call leaves codec, bitrate and stabilization untouched.
        let recordingRotationDegrees = CaptureRotation.parseDegrees(from: call)
        if CaptureRotation.isInvalidSentinel(recordingRotationDegrees) {
            call.reject(CaptureRotation.invalidRotationMessage)
            return
        }
        let maxDuration = call.getFloat("maxDuration")
        let maxFileSize = call.getInt("maxFileSize")
        if let videoCodec = call.getString("videoCodec") {
            try? self.cameraController.setVideoCodec(videoCodec)
        }
        let recordingVideoBitrate = VideoRecordingOptions.resolveRecordingVideoBitrateOverride(
            from: call.options["videoBitrate"],
            isKeyPresent: call.options["videoBitrate"] != nil
        )
        self.cameraController.applyRecordingVideoBitrateOverride(recordingVideoBitrate)
        if let videoStabilizationMode = call.getString("videoStabilizationMode") {
            do {
                try self.cameraController.setVideoStabilizationMode(videoStabilizationMode)
            } catch {
                call.reject("Failed to set video stabilization mode: \(error.localizedDescription)")
                return
            }
        }
        self.cameraController.recordingFinishedCallback = { [weak self] fileURL, reason in
            DispatchQueue.main.async {
                self?.notifyListeners("recordingFinished", data: ["videoFilePath": fileURL.absoluteString, "reason": reason])
            }
        }

        do {
            if let frameRate = call.getInt("frameRate") {
                try self.cameraController.setVideoFrameRate(frameRate)
            }
            let allowHapticsAndSystemSoundsDuringRecording = call.getBool("allowHapticsAndSystemSoundsDuringRecording")
                ?? self.cameraController.allowHapticsAndSystemSoundsDuringRecording
            let mirrorFrontCamera = call.getBool("mirrorFrontCamera") ?? false
            try self.cameraController.captureVideo(
                maxDuration: maxDuration,
                maxFileSize: maxFileSize,
                allowHapticsAndSystemSoundsDuringRecording: allowHapticsAndSystemSoundsDuringRecording,
                mirrorFrontCamera: mirrorFrontCamera,
                rotationDegrees: recordingRotationDegrees
            )
            call.resolve()
        } catch {
            call.reject(error.localizedDescription)
        }
    }

    @objc func stopRecordVideo(_ call: CAPPluginCall) {
        self.cameraController.stopRecording { (fileURL, reason, error) in
            guard let fileURL = fileURL, let reason = reason else {
                print(error ?? "Video capture error")
                guard let error = error else {
                    call.reject("Video capture error")
                    return
                }
                call.reject(error.localizedDescription)
                return
            }

            call.resolve(["videoFilePath": fileURL.absoluteString, "reason": reason])
        }
    }

    @objc func isRunning(_ call: CAPPluginCall) {
        let isRunning = self.isInitialized && (self.cameraController.captureSession?.isRunning ?? false)
        call.resolve(["isRunning": isRunning])
    }

    @objc func getAvailableDevices(_ call: CAPPluginCall) {
        let deviceTypes: [AVCaptureDevice.DeviceType] = [
            .builtInWideAngleCamera,
            .builtInUltraWideCamera,
            .builtInTelephotoCamera,
            .builtInDualCamera,
            .builtInDualWideCamera,
            .builtInTripleCamera,
            .builtInTrueDepthCamera
        ]

        let session = AVCaptureDevice.DiscoverySession(
            deviceTypes: deviceTypes,
            mediaType: .video,
            position: .unspecified
        )

        var devices: [[String: Any]] = []

        // Collect all devices by position
        for device in session.devices {
            var lenses: [[String: Any]] = []

            let constituentDevices = device.isVirtualDevice ? device.constituentDevices : [device]

            for lensDevice in constituentDevices {
                var deviceType: String
                switch lensDevice.deviceType {
                case .builtInWideAngleCamera: deviceType = "wideAngle"
                case .builtInUltraWideCamera: deviceType = "ultraWide"
                case .builtInTelephotoCamera: deviceType = "telephoto"
                case .builtInDualCamera: deviceType = "dual"
                case .builtInDualWideCamera: deviceType = "dualWide"
                case .builtInTripleCamera: deviceType = "triple"
                case .builtInTrueDepthCamera: deviceType = "trueDepth"
                default: deviceType = "unknown"
                }

                var baseZoomRatio: Float = 1.0
                if lensDevice.deviceType == .builtInUltraWideCamera {
                    baseZoomRatio = 0.5
                } else if lensDevice.deviceType == .builtInTelephotoCamera {
                    baseZoomRatio = 2.0 // A common value for telephoto lenses
                }

                let lensInfo: [String: Any] = [
                    "label": lensDevice.localizedName,
                    "deviceType": deviceType,
                    "focalLength": 4.25, // Placeholder
                    "baseZoomRatio": baseZoomRatio,
                    "minZoom": Float(lensDevice.minAvailableVideoZoomFactor),
                    "maxZoom": Float(lensDevice.maxAvailableVideoZoomFactor)
                ]
                lenses.append(lensInfo)
            }

            let deviceData: [String: Any] = [
                "deviceId": device.uniqueID,
                "label": device.localizedName,
                "position": device.position == .front ? "front" : "rear",
                "lenses": lenses,
                "minZoom": Float(device.minAvailableVideoZoomFactor),
                "maxZoom": Float(device.maxAvailableVideoZoomFactor),
                "isLogical": device.isVirtualDevice
            ]

            devices.append(deviceData)
        }

        call.resolve(["devices": devices])
    }

    @objc func getZoom(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }

        do {
            let zoomInfo = try self.cameraController.getZoom()
            let lensInfo = try self.cameraController.getCurrentLensInfo()
            let displayMultiplier = self.cameraController.getDisplayZoomMultiplier()

            var minZoom = zoomInfo.min
            var maxZoom = zoomInfo.max
            var currentZoom = zoomInfo.current

            // Apply iOS 18+ display multiplier so UI sees the expected values
            if displayMultiplier != 1.0 {
                minZoom *= displayMultiplier
                maxZoom *= displayMultiplier
                currentZoom *= displayMultiplier
            }

            call.resolve([
                "min": minZoom,
                "max": maxZoom,
                "current": currentZoom,
                "lens": [
                    "focalLength": lensInfo.focalLength,
                    "deviceType": lensInfo.deviceType,
                    "baseZoomRatio": lensInfo.baseZoomRatio,
                    "digitalZoom": Float(currentZoom) / lensInfo.baseZoomRatio
                ]
            ])
        } catch {
            call.reject("Failed to get zoom: \(error.localizedDescription)")
        }
    }

    @objc func setZoom(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }

        guard var level = call.getFloat("level") else {
            call.reject("level parameter is required")
            return
        }

        // If using the multi-lens camera, translate the JS zoom value for the native layer
        // First, convert from UI/display zoom to native zoom using the iOS 18 multiplier
        let displayMultiplier = self.cameraController.getDisplayZoomMultiplier()
        if displayMultiplier != 1.0 {
            level /= displayMultiplier
        }

        let ramp = call.getBool("ramp") ?? true
        let autoFocus = call.getBool("autoFocus") ?? true

        do {
            try self.cameraController.setZoom(level: CGFloat(level), ramp: ramp, autoFocus: autoFocus)
            call.resolve()
        } catch {
            call.reject("Failed to set zoom: \(error.localizedDescription)")
        }
    }

    @objc func getFlashMode(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }

        do {
            let flashMode = try self.cameraController.getFlashMode()
            call.resolve(["flashMode": flashMode])
        } catch {
            call.reject("Failed to get flash mode: \(error.localizedDescription)")
        }
    }

    @objc func setDeviceId(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }

        guard let deviceId = call.getString("deviceId") else {
            call.reject("deviceId parameter is required")
            return
        }

        // Ensure UI operations happen on main thread
        DispatchQueue.main.async {
            // Disable user interaction during device swap
            self.previewView.isUserInteractionEnabled = false

            do {
                try self.cameraController.swapToDevice(deviceId: deviceId)

                // Update preview layer frame without animation
                CATransaction.begin()
                CATransaction.setDisableActions(true)
                self.cameraController.previewLayer?.frame = self.previewView.bounds
                // Set videoGravity based on aspectMode
                self.cameraController.previewLayer?.videoGravity = self.cameraController.requestedAspectMode == "cover" ? .resizeAspectFill : .resizeAspect
                CATransaction.commit()

                self.previewView.isUserInteractionEnabled = true

                // Ensure webview remains transparent after device switch
                self.makeWebViewTransparent()

                call.resolve()
            } catch {
                self.previewView.isUserInteractionEnabled = true
                call.reject("Failed to swap to device \(deviceId): \(error.localizedDescription)")
            }
        }
    }

    @objc func getDeviceId(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }

        do {
            let deviceId = try self.cameraController.getCurrentDeviceId()
            call.resolve(["deviceId": deviceId])
        } catch {
            call.reject("Failed to get device ID: \(error.localizedDescription)")
        }
    }

    // MARK: - Capacitor Permissions

    private func requestLocationPermission(completion: @escaping (Bool) -> Void) {
        print("[CameraPreview] requestLocationPermission called")
        if self.locationManager == nil {
            print("[CameraPreview] Creating location manager")
            self.locationManager = CLLocationManager()
            self.locationManager?.delegate = self
        }

        let authStatus = self.locationManager?.authorizationStatus
        print("[CameraPreview] Current authorization status: \(String(describing: authStatus))")

        switch authStatus {
        case .authorizedWhenInUse, .authorizedAlways:
            print("[CameraPreview] Location already authorized")
            completion(true)
        case .notDetermined:
            print("[CameraPreview] Location not determined, requesting authorization...")
            self.permissionCompletion = completion
            self.locationManager?.requestWhenInUseAuthorization()
        case .denied, .restricted:
            print("[CameraPreview] Location denied or restricted")
            completion(false)
        case .none:
            print("[CameraPreview] Location manager authorization status is nil")
            completion(false)
        @unknown default:
            print("[CameraPreview] Unknown authorization status")
            completion(false)
        }
    }

    private var permissionCompletion: ((Bool) -> Void)?

    public func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        print("[CameraPreview] locationManagerDidChangeAuthorization called, status: \(status.rawValue), thread: \(Thread.current)")

        // Handle pending capture call if we have one
        if let callID = self.permissionCallID, self.waitingForLocation {
            print("[CameraPreview] Found pending capture call ID: \(callID)")

            let handleAuthorization = {
                print("[CameraPreview] Getting saved call on thread: \(Thread.current)")
                guard let call = self.bridge?.savedCall(withID: callID) else {
                    print("[CameraPreview] ERROR: Could not retrieve saved call")
                    self.permissionCallID = nil
                    self.waitingForLocation = false
                    return
                }
                print("[CameraPreview] Successfully retrieved saved call")

                switch status {
                case .authorizedWhenInUse, .authorizedAlways:
                    print("[CameraPreview] Location authorized, getting location for capture")
                    self.getCurrentLocation { _ in
                        self.performCapture(call: call)
                        self.bridge?.releaseCall(call)
                        self.permissionCallID = nil
                        self.waitingForLocation = false
                    }
                case .denied, .restricted:
                    print("[CameraPreview] Location denied, rejecting capture")
                    call.reject("Location permission denied")
                    self.bridge?.releaseCall(call)
                    self.permissionCallID = nil
                    self.waitingForLocation = false
                case .notDetermined:
                    print("[CameraPreview] Authorization not determined yet")
                // Don't do anything, wait for user response
                @unknown default:
                    print("[CameraPreview] Unknown status, rejecting capture")
                    call.reject("Unknown location permission status")
                    self.bridge?.releaseCall(call)
                    self.permissionCallID = nil
                    self.waitingForLocation = false
                }
            }

            // Check if we're already on main thread
            if Thread.isMainThread {
                print("[CameraPreview] Already on main thread")
                handleAuthorization()
            } else {
                print("[CameraPreview] Not on main thread, dispatching")
                DispatchQueue.main.async(execute: handleAuthorization)
            }
        } else {
            print("[CameraPreview] No pending capture call")
        }
    }

    public func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        print("[CameraPreview] locationManager didFailWithError: \(error.localizedDescription)")
    }

    private func getCurrentLocation(completion: @escaping (CLLocation?) -> Void) {
        print("[CameraPreview] getCurrentLocation called")
        self.currentHeading = CaptureExifHeadingLifecycle.heading(
            after: .locationRefreshStarted,
            current: self.currentHeading
        )
        self.locationCompletion = completion
        self.locationManager?.startUpdatingLocation()
        print("[CameraPreview] Started updating location")
        if CLLocationManager.headingAvailable() {
            self.locationManager?.startUpdatingHeading()
            print("[CameraPreview] Started updating heading")
        }
    }

    private var locationCompletion: ((CLLocation?) -> Void)?

    public func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        print("[CameraPreview] locationManager didUpdateLocations called, locations count: \(locations.count)")
        self.currentLocation = locations.last
        if let completion = locationCompletion {
            print("[CameraPreview] Calling location completion with location: \(self.currentLocation?.description ?? "nil")")
            self.locationManager?.stopUpdatingLocation()
            completion(self.currentLocation)
            locationCompletion = nil
        } else {
            print("[CameraPreview] No location completion handler found")
        }
    }

    public func locationManager(_ manager: CLLocationManager, didUpdateHeading newHeading: CLHeading) {
        print("[CameraPreview] locationManager didUpdateHeading: trueHeading=\(newHeading.trueHeading), magneticHeading=\(newHeading.magneticHeading), accuracy=\(newHeading.headingAccuracy)")
        if newHeading.headingAccuracy >= 0 {
            self.currentHeading = newHeading
        }
    }

    private func saveImageDataToGallery(imageData: Data, completion: @escaping (Bool, Error?) -> Void) {
        // Check if NSPhotoLibraryUsageDescription is present in Info.plist
        guard Bundle.main.object(forInfoDictionaryKey: "NSPhotoLibraryUsageDescription") != nil else {
            let error = NSError(domain: "CameraPreview", code: 2, userInfo: [
                NSLocalizedDescriptionKey: "NSPhotoLibraryUsageDescription key missing from Info.plist. Add this key with a description of how your app uses photo library access."
            ])
            completion(false, error)
            return
        }

        let status = PHPhotoLibrary.authorizationStatus()

        switch status {
        case .authorized:
            performSaveDataToGallery(imageData: imageData, completion: completion)
        case .notDetermined:
            PHPhotoLibrary.requestAuthorization { newStatus in
                if newStatus == .authorized {
                    self.performSaveDataToGallery(imageData: imageData, completion: completion)
                } else {
                    completion(false, NSError(domain: "CameraPreview", code: 1, userInfo: [NSLocalizedDescriptionKey: "Photo library access denied"]))
                }
            }
        case .denied, .restricted:
            completion(false, NSError(domain: "CameraPreview", code: 1, userInfo: [NSLocalizedDescriptionKey: "Photo library access denied"]))
        case .limited:
            performSaveDataToGallery(imageData: imageData, completion: completion)
        @unknown default:
            completion(false, NSError(domain: "CameraPreview", code: 1, userInfo: [NSLocalizedDescriptionKey: "Unknown photo library authorization status"]))
        }
    }

    private func performSaveDataToGallery(imageData: Data, completion: @escaping (Bool, Error?) -> Void) {
        // Create a temporary file to write the JPEG data with EXIF
        let tempURL = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString + ".jpg")

        do {
            try imageData.write(to: tempURL)

            PHPhotoLibrary.shared().performChanges({
                PHAssetChangeRequest.creationRequestForAssetFromImage(atFileURL: tempURL)
            }, completionHandler: { success, error in
                // Clean up temporary file
                try? FileManager.default.removeItem(at: tempURL)

                completion(success, error)
            })
        } catch {
            completion(false, error)
        }
    }

    private func isPortrait() -> Bool {
        let interfaceOrientation: UIInterfaceOrientation? = {
            let lookup: () -> UIInterfaceOrientation? = {
                let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
                let activeScene = scenes.first { $0.activationState == .foregroundActive }
                return (activeScene ?? scenes.first)?.interfaceOrientation
            }
            if Thread.isMainThread {
                return lookup()
            } else {
                var value: UIInterfaceOrientation?
                DispatchQueue.main.sync {
                    value = lookup()
                }
                return value
            }
        }()
        return interfaceOrientation?.isPortrait ?? true
    }

    private func calculateCameraFrame(xPosition: CGFloat? = nil, yPosition: CGFloat? = nil, width: CGFloat? = nil, height: CGFloat? = nil, aspectRatio: String? = nil) -> CGRect {
        // Use provided values or existing ones
        let currentWidth = width ?? self.width ?? UIScreen.main.bounds.size.width
        let currentHeight = height ?? self.height ?? UIScreen.main.bounds.size.height
        let currentX = xPosition ?? self.posX ?? -1
        let currentY = yPosition ?? self.posY ?? -1
        let currentAspectRatio = aspectRatio ?? self.aspectRatio

        let paddingBottom = self.paddingBottom ?? 0
        let adjustedHeight = currentHeight - CGFloat(paddingBottom)

        // Cache webView dimensions for performance
        let webViewWidth = self.webView?.frame.width ?? UIScreen.main.bounds.width
        let webViewHeight = self.webView?.frame.height ?? UIScreen.main.bounds.height

        let isPortrait = self.isPortrait()

        var finalX = currentX
        var finalY = currentY
        var finalWidth = currentWidth
        var finalHeight = adjustedHeight

        // Handle auto-centering when position is -1
        if currentX == -1 || currentY == -1 {
            // Only override dimensions if aspect ratio is provided and no explicit dimensions given
            if let ratio = currentAspectRatio,
               currentWidth == UIScreen.main.bounds.size.width &&
                currentHeight == UIScreen.main.bounds.size.height {
                finalWidth = webViewWidth

                // width: 428.0 height: 926.0 - portrait

                print("[CameraPreview] width: \(UIScreen.main.bounds.size.width) height: \(UIScreen.main.bounds.size.height)")

                // Calculate dimensions using centralized method
                let dimensions = AspectRatioLayout.dimensionsForAspectRatio(
                    ratio,
                    availableWidth: finalWidth,
                    availableHeight: webViewHeight - paddingBottom,
                    isPortrait: isPortrait
                )
                if isPortrait {
                    finalHeight = dimensions.height
                    finalWidth = dimensions.width
                } else {
                    // In landscape, recalculate based on available space
                    let landscapeDimensions = AspectRatioLayout.dimensionsForAspectRatio(
                        ratio,
                        availableWidth: webViewWidth,
                        availableHeight: webViewHeight - paddingBottom,
                        isPortrait: isPortrait
                    )
                    finalWidth = landscapeDimensions.width
                    finalHeight = landscapeDimensions.height
                }
            }

            // Center horizontally if x is -1
            if currentX == -1 {
                finalX = (webViewWidth - finalWidth) / 2
            } else {
                finalX = currentX
            }

            // Position vertically if y is -1
            // TODO: fix top, bottom for landscape
            if currentY == -1 {
                // Use full screen height for positioning
                let screenHeight = UIScreen.main.bounds.size.height
                let screenWidth = UIScreen.main.bounds.size.width
                switch self.positioning {
                case "top":
                    finalY = 0
                    print("[CameraPreview] Positioning at top: finalY=0")
                case "bottom":
                    finalY = screenHeight - finalHeight
                    print("[CameraPreview] Positioning at bottom: screenHeight=\(screenHeight), finalHeight=\(finalHeight), finalY=\(finalY)")
                default: // "center"
                    if isPortrait {
                        finalY = (screenHeight - finalHeight) / 2
                        print("[CameraPreview] Centering vertically: screenHeight=\(screenHeight), finalHeight=\(finalHeight), finalY=\(finalY)")
                    } else {
                        // In landscape, center both horizontally and vertically
                        finalY = (screenHeight - finalHeight) / 2
                        finalX = (screenWidth - finalWidth) / 2
                    }
                }
            } else {
                finalY = currentY
            }
        }

        // A fill preview sizes each explicitly positioned axis from the web-view space
        // remaining after that coordinate, unless the caller supplied that dimension.
        if let ratio = currentAspectRatio, AspectRatioLayout.isFillMode(ratio) {
            if currentX != -1 && width == nil && !self.widthIsExplicit {
                finalWidth = AspectRatioLayout.remainingLength(from: currentX, in: webViewWidth)
            }
            if currentY != -1 && height == nil && !self.heightIsExplicit {
                finalHeight = AspectRatioLayout.remainingLength(from: currentY, in: webViewHeight - paddingBottom)
            }
        }

        return CGRect(x: finalX, y: finalY, width: finalWidth, height: finalHeight)
    }

    private func updateCameraFrame() {
        guard let posX = self.posX, let posY = self.posY else {
            return
        }

        // Ensure UI operations happen on main thread
        guard Thread.isMainThread else {
            DispatchQueue.main.async {
                self.updateCameraFrame()
            }
            return
        }

        // Calculate the base frame using the factorized method
        var frame = calculateCameraFrame()

        // Apply aspect ratio adjustments only if not auto-centering
        if posX != -1 && posY != -1,
           let aspectRatio = self.aspectRatio,
           !AspectRatioLayout.isFillMode(aspectRatio),
           let ratio = AspectRatioLayout.parseViewportAspectRatio(aspectRatio, isPortrait: self.isPortrait()) {
            let currentRatio = frame.width / frame.height

            if currentRatio > ratio {
                let newWidth = frame.height * ratio
                frame.origin.x += (frame.width - newWidth) / 2
                frame.size.width = newWidth
            } else {
                let newHeight = frame.width / ratio
                frame.origin.y += (frame.height - newHeight) / 2
                frame.size.height = newHeight
            }
        }

        // Disable ALL animations for frame updates - we want instant positioning
        CATransaction.begin()
        CATransaction.setDisableActions(true)

        // Batch UI updates for better performance
        if self.previewView == nil {
            self.previewView = UIView(frame: frame)
            self.previewView.backgroundColor = UIColor.clear
        } else {
            self.previewView.frame = frame
        }

        // Update preview layer frame efficiently, keeping a centered `contain` frame
        if let previewLayer = self.cameraController.previewLayer {
            previewLayer.frame = self.cameraController.previewLayerFrame(in: self.previewView.bounds)
        }

        // Update grid overlay frame if it exists, aligned with the visible camera image
        if let gridOverlay = self.cameraController.gridOverlayView {
            gridOverlay.frame = self.cameraController.gridOverlayFrame(in: self.previewView.bounds)
        }

        CATransaction.commit()
    }

    @objc func getPreviewSize(_ call: CAPPluginCall) {
        guard self.isInitialized else {
            call.reject("camera not started")
            return
        }

        DispatchQueue.main.async {
            call.resolve(self.visiblePreviewSizeJSObject())
        }
    }

    @objc func setPreviewSize(_ call: CAPPluginCall) {
        guard self.isInitialized else {
            call.reject("camera not started")
            return
        }

        // Always set to -1 for auto-centering if not explicitly provided
        if let xValue = call.getInt("x") {
            self.posX = CGFloat(xValue)
        } else {
            self.posX = -1 // Auto-center if X not provided
        }

        if let yValue = call.getInt("y") {
            self.posY = CGFloat(yValue)
        } else {
            self.posY = -1 // Auto-center if Y not provided
        }

        if let width = call.getInt("width") {
            self.width = CGFloat(width)
            self.widthIsExplicit = true
        }
        if let height = call.getInt("height") {
            self.height = CGFloat(height)
            self.heightIsExplicit = true
        }

        DispatchQueue.main.async {
            // Direct update without animation for better performance
            self.updateCameraFrame()
            self.makeWebViewTransparent()

            call.resolve(self.visiblePreviewSizeJSObject())
        }
    }

    @objc func setFocus(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }

        guard let xCoord = call.getFloat("x"), let yCoord = call.getFloat("y") else {
            call.reject("x and y parameters are required")
            return
        }

        // Reject if values are outside 0-1 range
        if xCoord < 0 || xCoord > 1 || yCoord < 0 || yCoord > 1 {
            call.reject("Focus coordinates must be between 0 and 1")
            return
        }

        DispatchQueue.main.async {
            do {
                // Convert normalized coordinates to view coordinates
                let viewX = CGFloat(xCoord) * self.previewView.bounds.width
                let viewY = CGFloat(yCoord) * self.previewView.bounds.height
                let focusPoint = CGPoint(x: viewX, y: viewY)

                // Convert view coordinates to device coordinates
                guard let previewLayer = self.cameraController.previewLayer else {
                    call.reject("Preview layer not available")
                    return
                }
                let devicePoint = previewLayer.captureDevicePointConverted(fromLayerPoint: focusPoint)

                try self.cameraController.setFocus(at: devicePoint, showIndicator: !self.disableFocusIndicator, in: self.previewView)
                call.resolve()
            } catch {
                call.reject("Failed to set focus: \(error.localizedDescription)")
            }
        }
    }

    // MARK: - White Balance Bridge

    @objc func getWhiteBalanceModes(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }
        do {
            let modes = try self.cameraController.getWhiteBalanceModes()
            call.resolve(["modes": modes])
        } catch {
            call.reject("Failed to get white balance modes: \(error.localizedDescription)")
        }
    }

    @objc func getWhiteBalanceMode(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }
        do {
            let mode = try self.cameraController.getWhiteBalanceMode()
            call.resolve(["mode": mode])
        } catch {
            call.reject("Failed to get white balance mode: \(error.localizedDescription)")
        }
    }

    @objc func setWhiteBalanceMode(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }
        guard let mode = call.getString("mode") else {
            call.reject("mode parameter is required")
            return
        }
        let normalized = mode.uppercased()
        let allowedModes: Set<String> = ["AUTO", "LOCK", "CONTINUOUS"]
        guard allowedModes.contains(normalized) else {
            let allowedList = Array(allowedModes).sorted().joined(separator: ", ")
            call.reject("Invalid white balance mode: \(mode). Allowed values: \(allowedList)")
            return
        }
        do {
            try self.cameraController.setWhiteBalanceMode(mode: normalized)
            call.resolve()
        } catch {
            call.reject("Failed to set white balance mode: \(error.localizedDescription)")
        }
    }

    // MARK: - Exposure Bridge

    @objc func getExposureModes(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }
        do {
            let modes = try self.cameraController.getExposureModes()
            call.resolve(["modes": modes])
        } catch {
            call.reject("Failed to get exposure modes: \(error.localizedDescription)")
        }
    }

    @objc func getExposureMode(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }
        do {
            let mode = try self.cameraController.getExposureMode()
            call.resolve(["mode": mode])
        } catch {
            call.reject("Failed to get exposure mode: \(error.localizedDescription)")
        }
    }

    @objc func setExposureMode(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }
        guard let mode = call.getString("mode") else {
            call.reject("mode parameter is required")
            return
        }
        // Validate against allowed exposure modes before delegating
        let normalized = mode.uppercased()
        let allowedModes: Set<String> = ["AUTO", "LOCK", "CONTINUOUS", "CUSTOM"]
        guard allowedModes.contains(normalized) else {
            let allowedList = Array(allowedModes).sorted().joined(separator: ", ")
            call.reject("Invalid exposure mode: \(mode). Allowed values: \(allowedList)")
            return
        }
        do {
            try self.cameraController.setExposureMode(mode: normalized)
            call.resolve()
        } catch {
            call.reject("Failed to set exposure mode: \(error.localizedDescription)")
        }
    }

    @objc func getExposureCompensationRange(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }
        do {
            let range = try self.cameraController.getExposureCompensationRange()
            call.resolve(["min": range.min, "max": range.max, "step": range.step])
        } catch {
            call.reject("Failed to get exposure compensation range: \(error.localizedDescription)")
        }
    }

    @objc func getExposureCompensation(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }
        do {
            let value = try self.cameraController.getExposureCompensation()
            call.resolve(["value": value])
        } catch {
            call.reject("Failed to get exposure compensation: \(error.localizedDescription)")
        }
    }

    @objc func setExposureCompensation(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }
        guard var value = call.getFloat("value") else {
            call.reject("value parameter is required")
            return
        }
        do {
            // Snap to valid range and step
            var range = try self.cameraController.getExposureCompensationRange()
            if range.step <= 0 { range.step = 0.1 }
            let minValue = min(range.min, range.max)
            let maxValue = max(range.min, range.max)
            // Clamp to [minValue, maxValue]
            value = max(minValue, min(maxValue, value))
            // Snap to nearest step
            let steps = round((value - minValue) / range.step)
            let snapped = minValue + steps * range.step

            try self.cameraController.setExposureCompensation(snapped)
            call.resolve()
        } catch {
            call.reject("Failed to set exposure compensation: \(error.localizedDescription)")
        }
    }

    @objc func getSupportedVideoFrameRates(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }
        do {
            let frameRates = try self.cameraController.getSupportedVideoFrameRates()
            call.resolve(["frameRates": frameRates])
        } catch {
            call.reject("Failed to get supported video frame rates: \(error.localizedDescription)")
        }
    }

    @objc func getVideoFrameRate(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }
        do {
            let frameRate = try self.cameraController.getVideoFrameRate()
            call.resolve(["frameRate": frameRate])
        } catch {
            call.reject("Failed to get video frame rate: \(error.localizedDescription)")
        }
    }

    @objc func setVideoFrameRate(_ call: CAPPluginCall) {
        guard isInitialized else {
            call.reject("Camera not initialized")
            return
        }
        guard let frameRate = call.getInt("frameRate") else {
            call.reject("frameRate parameter is required")
            return
        }
        do {
            try self.cameraController.setVideoFrameRate(frameRate)
            call.resolve()
        } catch {
            call.reject(error.localizedDescription)
        }
    }

    private var lastOrientation: String?
    /// Set while a rotation relayout is queued; the web view resize observer then leaves the
    /// layout (and the `screenResize` event) to it.
    private var orientationRelayoutPending = false

    @objc private func handleOrientationChange() {
        let currentOrientation = self.currentOrientationString()
        if currentOrientation == "portrait-upside-down" || currentOrientation == lastOrientation {
            return
        }
        lastOrientation = currentOrientation
        self.orientationRelayoutPending = true
        DispatchQueue.main.async {
            self.orientationRelayoutPending = false
            let result = self.rawSetAspectRatio()
            self.notifyListeners("screenResize", data: result)
            self.notifyListeners("orientationChange", data: ["orientation": self.currentOrientationString()])
        }
    }

    @objc func deleteFile(_ call: CAPPluginCall) {
        guard let path = call.getString("path"), !path.isEmpty else {
            call.reject("path parameter is required")
            return
        }
        let url: URL?
        if path.hasPrefix("file://") {
            url = URL(string: path)
        } else {
            url = URL(fileURLWithPath: path)
        }
        guard let fileURL = url else {
            call.reject("Invalid path")
            return
        }
        do {
            if FileManager.default.fileExists(atPath: fileURL.path) {
                try FileManager.default.removeItem(at: fileURL)
                call.resolve(["success": true])
            } else {
                call.resolve(["success": false])
            }
        } catch {
            call.reject("Failed to delete file: \(error.localizedDescription)")
        }
    }

    // MARK: - Orientation
    private func currentOrientationString() -> String {
        // Prefer interface orientation for UI-consistent results
        let orientation: UIInterfaceOrientation? = {
            if Thread.isMainThread {
                return (UIApplication.shared.connectedScenes.first as? UIWindowScene)?.interfaceOrientation
            } else {
                var value: UIInterfaceOrientation?
                DispatchQueue.main.sync {
                    value = (UIApplication.shared.connectedScenes.first as? UIWindowScene)?.interfaceOrientation
                }
                return value
            }
        }()
        switch orientation {
        case .portrait: return "portrait"
        case .portraitUpsideDown: return "portrait-upside-down"
        case .landscapeLeft: return "landscape-left"
        case .landscapeRight: return "landscape-right"
        default: return "unknown"
        }
    }

    @objc func getOrientation(_ call: CAPPluginCall) {
        call.resolve(["orientation": self.currentOrientationString()])
    }

    @objc func getPluginVersion(_ call: CAPPluginCall) {
        call.resolve(["version": self.pluginVersion])
    }

}
