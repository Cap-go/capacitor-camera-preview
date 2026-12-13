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
    }

    func testJsonBooleansRejectButNumericZeroAccepts() throws {
        let zeroJson = try XCTUnwrap("{\"rotation\":0}".data(using: .utf8))
        let zeroOptions = try XCTUnwrap(JSONSerialization.jsonObject(with: zeroJson) as? [AnyHashable: Any])
        XCTAssertEqual(CaptureRotation.parseDegrees(from: zeroOptions), 0)
        XCTAssertEqual(CaptureRotation.parseDegrees(from: ["rotation": NSNumber(value: 0)]), 0)

        let falseJson = try XCTUnwrap("{\"rotation\":false}".data(using: .utf8))
        let falseOptions = try XCTUnwrap(JSONSerialization.jsonObject(with: falseJson) as? [AnyHashable: Any])
        XCTAssertTrue(CaptureRotation.isInvalidSentinel(CaptureRotation.parseDegrees(from: falseOptions)))

        let trueJson = try XCTUnwrap("{\"rotation\":true}".data(using: .utf8))
        let trueOptions = try XCTUnwrap(JSONSerialization.jsonObject(with: trueJson) as? [AnyHashable: Any])
        XCTAssertTrue(CaptureRotation.isInvalidSentinel(CaptureRotation.parseDegrees(from: trueOptions)))
        XCTAssertTrue(CaptureRotation.isInvalidSentinel(CaptureRotation.parseDegrees(from: ["rotation": NSNumber(value: false)])))
        XCTAssertTrue(CaptureRotation.isInvalidSentinel(CaptureRotation.parseDegrees(from: ["rotation": NSNumber(value: true)])))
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