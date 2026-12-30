import XCTest
@testable import CapgoCameraPreview

final class SurfaceZoomTests: XCTestCase {
    func testPinchReleasesNeverFocusAndNextTapWorks() {
        var gesture = SurfaceGesture()
        gesture.down(4)
        gesture.down(7)
        XCTAssertTrue(gesture.beginPinch())
        XCTAssertFalse(gesture.end(4, cancelled: false))
        XCTAssertFalse(gesture.end(7, cancelled: false))
        gesture.down(4)
        XCTAssertTrue(gesture.end(4, cancelled: false))
        gesture.down(4)
        gesture.down(7)
        XCTAssertTrue(gesture.beginPinch())
        XCTAssertFalse(gesture.end(7, cancelled: true))
        XCTAssertFalse(gesture.end(4, cancelled: false))
    }

    func testVirtualCameraUsesDisplayZoom() {
        let zoom = SurfaceZoom(multiplier: 0.5)
        XCTAssertEqual(zoom.deviceFactor(for: 1, limits: 1...20), 2)
        XCTAssertEqual(zoom.displayFactor(for: zoom.deviceFactor(for: 3, limits: 1...20)), 3)
        XCTAssertEqual(zoom.displayFactor(for: zoom.deviceFactor(for: 10, limits: 1...8)), 4)
        XCTAssertEqual(zoom.deviceFactor(for: 1, limits: 3...8), 3)
    }

    func testInvalidMultiplierFallsBackToIdentity() {
        let zoom = SurfaceZoom(multiplier: 0)
        XCTAssertEqual(zoom.deviceFactor(for: 2, limits: 1...8), 2)
        XCTAssertEqual(zoom.deviceFactor(for: 12, limits: 1...20), 10)
    }

    func testStopRetainsProducerUntilTeardown() {
        var producer: CameraPreviewSurfaceProducer? = CameraPreviewSurfaceProducer()
        weak var retained = producer
        let queue = producer!.sessionQueue
        queue.suspend()
        producer?.stop()
        producer = nil
        XCTAssertNotNil(retained)
        queue.resume()
        queue.sync {}
        XCTAssertNil(retained)
    }
}
