import AVFoundation
import XCTest
@testable import CapgoCameraPreview

final class SurfacePermissionTests: XCTestCase {
    func testDeniedOrRestrictedAccessNeverAllowsFallback() {
        for status in [AVAuthorizationStatus.denied, .restricted] {
            XCTAssertFalse(CameraPreviewSurfaceProducer.canStartCamera(status: status, hasCamera: false))
            XCTAssertFalse(CameraPreviewSurfaceProducer.canStartCamera(status: status, hasCamera: true))
        }
    }

    func testUndeterminedAccessOnlyAllowsCameraLessFallback() {
        XCTAssertTrue(CameraPreviewSurfaceProducer.canStartCamera(status: .notDetermined, hasCamera: false))
        XCTAssertFalse(CameraPreviewSurfaceProducer.canStartCamera(status: .notDetermined, hasCamera: true))
        XCTAssertTrue(CameraPreviewSurfaceProducer.canStartCamera(status: .authorized, hasCamera: true))
    }
}
