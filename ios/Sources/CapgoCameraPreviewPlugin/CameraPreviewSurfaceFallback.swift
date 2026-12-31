import CoreVideo
import Foundation
import QuartzCore
#if canImport(CapgoNativeSurfaceCore)
import CapgoNativeSurfaceCore
#elseif canImport(CapgoCapacitorNativeSurface)
import CapgoCapacitorNativeSurface
#endif

#if canImport(CapgoNativeSurfaceCore) || canImport(CapgoCapacitorNativeSurface)

private struct BarColor {
    let blue: UInt8
    let green: UInt8
    let red: UInt8
}

/// Synthetic live SMPTE color-bar feed for iOS Simulators or devices without camera access.
final class CameraPreviewSurfaceFallback {
    private static let palette: [BarColor] = [
        BarColor(blue: 235, green: 235, red: 235),
        BarColor(blue: 16, green: 235, red: 235),
        BarColor(blue: 235, green: 235, red: 16),
        BarColor(blue: 16, green: 235, red: 16),
        BarColor(blue: 235, green: 16, red: 235),
        BarColor(blue: 16, green: 16, red: 235),
        BarColor(blue: 235, green: 16, red: 16)
    ]

    private var timer: DispatchSourceTimer?
    private var pool: CVPixelBufferPool?
    private var frameCount: Int = 0

    func start(
        config: NativeSurfaceConfig,
        queue: DispatchQueue,
        stateProvider: @escaping () -> (reversed: Bool, brightened: Bool),
        onFrame: @escaping (CVPixelBuffer) -> Void
    ) {
        stop()
        let attrs: [CFString: Any] = [
            kCVPixelBufferPixelFormatTypeKey: kCVPixelFormatType_32BGRA,
            kCVPixelBufferWidthKey: config.width,
            kCVPixelBufferHeightKey: config.height,
            kCVPixelBufferIOSurfacePropertiesKey: [:] as CFDictionary
        ]
        var createdPool: CVPixelBufferPool?
        let status = CVPixelBufferPoolCreate(kCFAllocatorDefault, nil, attrs as CFDictionary, &createdPool)
        guard status == kCVReturnSuccess, let validPool = createdPool else { return }
        pool = validPool

        let source = DispatchSource.makeTimerSource(queue: queue)
        let intervalMs = max(8, 1000 / max(1, config.fps))
        source.schedule(deadline: .now(), repeating: .milliseconds(intervalMs))
        source.setEventHandler { [weak self] in
            self?.emitFrame(stateProvider: stateProvider, onFrame: onFrame)
        }
        timer = source
        source.resume()
    }

    func stop() {
        timer?.cancel()
        timer = nil
        pool = nil
    }

    private func emitFrame(
        stateProvider: () -> (reversed: Bool, brightened: Bool),
        onFrame: (CVPixelBuffer) -> Void
    ) {
        guard let activePool = pool else { return }
        var pixelBufferOpt: CVPixelBuffer?
        let status = CVPixelBufferPoolCreatePixelBuffer(kCFAllocatorDefault, activePool, &pixelBufferOpt)
        guard status == kCVReturnSuccess, let pixelBuffer = pixelBufferOpt else { return }

        frameCount &+= 1
        let state = stateProvider()
        CVPixelBufferLockBaseAddress(pixelBuffer, [])
        fillColorBars(pixelBuffer: pixelBuffer, reversed: state.reversed, brightened: state.brightened)
        CVPixelBufferUnlockBaseAddress(pixelBuffer, [])
        onFrame(pixelBuffer)
    }

    private func fillColorBars(pixelBuffer: CVPixelBuffer, reversed: Bool, brightened: Bool) {
        guard let baseAddress = CVPixelBufferGetBaseAddress(pixelBuffer) else { return }
        let width = CVPixelBufferGetWidth(pixelBuffer)
        let height = CVPixelBufferGetHeight(pixelBuffer)
        let bytesPerRow = CVPixelBufferGetBytesPerRow(pixelBuffer)
        let ptr = baseAddress.assumingMemoryBound(to: UInt8.self)
        let barWidth = max(1, width / Self.palette.count)
        let scanY = (frameCount * 6) % max(1, height)
        let colors = reversed ? Array(Self.palette.reversed()) : Self.palette
        let boost: UInt8 = brightened ? 20 : 0

        for rowIndex in 0..<height {
            let row = ptr + rowIndex * bytesPerRow
            let isScanLine = abs(rowIndex - scanY) < 4
            for colIndex in 0..<width {
                let offset = colIndex * 4
                if isScanLine {
                    row[offset] = 255
                    row[offset + 1] = 255
                    row[offset + 2] = 255
                    row[offset + 3] = 255
                } else {
                    let color = colors[min(colors.count - 1, colIndex / barWidth)]
                    row[offset] = min(255, color.blue &+ boost)
                    row[offset + 1] = min(255, color.green &+ boost)
                    row[offset + 2] = min(255, color.red &+ boost)
                    row[offset + 3] = 255
                }
            }
        }
    }
}

#endif
