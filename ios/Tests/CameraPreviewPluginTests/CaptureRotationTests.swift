import AVFoundation
import XCTest
@testable import CapgoCameraPreview

final class CaptureRotationTests: XCTestCase {
    func testOmittedRotationIsNil() {
        XCTAssertNil(CaptureRotation.parseDegrees(from: [:]))
        XCTAssertNil(CaptureRotation.parseDegrees(from: ["rotation": NSNull()]))
    }

    func testValidRotationValues() {
        XCTAssertEqual(CaptureRotation.parseDegrees(from: ["rotation": 0]), 0)
        XCTAssertEqual(CaptureRotation.parseDegrees(from: ["rotation": 90]), 90)
        XCTAssertEqual(CaptureRotation.parseDegrees(from: ["rotation": -90]), -90)
        XCTAssertEqual(CaptureRotation.parseDegrees(from: ["rotation": 180]), 180)
    }

    func testInvalidRotationUsesSentinel() {
        XCTAssertTrue(CaptureRotation.isInvalidSentinel(CaptureRotation.parseDegrees(from: ["rotation": 45])))
        XCTAssertTrue(CaptureRotation.isInvalidSentinel(CaptureRotation.parseDegrees(from: ["rotation": "90"])))
        XCTAssertTrue(CaptureRotation.isInvalidSentinel(CaptureRotation.parseDegrees(from: ["rotation": 90.9])))
        XCTAssertTrue(CaptureRotation.isInvalidSentinel(CaptureRotation.parseDegrees(from: ["rotation": false])))
    }

    func testMapsDegreesToVideoOrientation() {
        XCTAssertEqual(CaptureRotation.toVideoOrientation(0), .portrait)
        XCTAssertEqual(CaptureRotation.toVideoOrientation(90), .landscapeLeft)
        XCTAssertEqual(CaptureRotation.toVideoOrientation(-90), .landscapeRight)
        XCTAssertEqual(CaptureRotation.toVideoOrientation(180), .portraitUpsideDown)
    }

    func testExplicitRotationOverridesOrientationResolver() {
        XCTAssertEqual(
            CaptureOrientationResolver.resolveOrientation(
                mode: "preview",
                previewOrientation: .portrait,
                deviceOrientation: .landscapeLeft,
                rotationDegrees: -90
            ),
            .landscapeRight
        )
    }
}