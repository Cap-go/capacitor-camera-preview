import AVFoundation

struct SurfaceZoom {
    let multiplier: CGFloat

    init(multiplier: CGFloat) {
        self.multiplier = multiplier.isFinite && multiplier > 0 ? multiplier : 1
    }

    func deviceFactor(for display: CGFloat, limits: ClosedRange<CGFloat>) -> CGFloat {
        let requested = max(1, min(display, 10)) / multiplier
        return min(limits.upperBound, max(limits.lowerBound, requested))
    }

    func displayFactor(for device: CGFloat) -> CGFloat {
        device * multiplier
    }
}

#if canImport(CapgoNativeSurfaceCore) || canImport(CapgoCapacitorNativeSurface)

extension CameraPreviewSurfaceProducer {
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
        do {
            try device.lockForConfiguration()
            let zoom: SurfaceZoom
            if #available(iOS 18.0, *) {
                zoom = SurfaceZoom(multiplier: CGFloat(device.displayVideoZoomFactorMultiplier))
            } else {
                zoom = SurfaceZoom(multiplier: 1)
            }
            device.videoZoomFactor = zoom.deviceFactor(
                for: zoomFactor,
                limits: device.minAvailableVideoZoomFactor...device.maxAvailableVideoZoomFactor
            )
            let applied = zoom.displayFactor(for: device.videoZoomFactor)
            device.unlockForConfiguration()
            stateLock.lock()
            currentZoomFactor = applied
            stateLock.unlock()
        } catch {
            return
        }
    }
}
#endif
