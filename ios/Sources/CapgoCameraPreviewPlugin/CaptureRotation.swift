import AVFoundation
import Capacitor
import Foundation
import UIKit

/// Maps app-provided capture rotation degrees to `AVCaptureVideoOrientation`.
/// Values match documented capture poses in the plugin API:
/// `0` portrait upright, `90` top edge to the left (`.landscapeRight`),
/// `-90` top edge to the right (`.landscapeLeft`), `180` upside-down portrait.
/// `AVCaptureVideoOrientation` names the video top edge, not `UIDeviceOrientation` landscape names.
enum CaptureRotation {
    static let invalidRotationMessage = "Invalid rotation: expected 0, 90, -90, or 180"

    static func parseDegrees(from options: [AnyHashable: Any]?) -> Int? {
        guard let options else {
            return nil
        }
        guard let raw = options["rotation"] else {
            return nil
        }
        if raw is NSNull {
            return nil
        }
        guard let number = raw as? NSNumber else {
            return CaptureRotation.invalidSentinel
        }
        if CFGetTypeID(number) == CFBooleanGetTypeID() {
            return CaptureRotation.invalidSentinel
        }
        let doubleValue = number.doubleValue
        guard doubleValue.isFinite, doubleValue == doubleValue.rounded() else {
            return CaptureRotation.invalidSentinel
        }
        return validatedDegrees(number.intValue)
    }

    static func parseDegrees(from call: CAPPluginCall) -> Int? {
        parseDegrees(from: call.options)
    }

    /// Distinct marker for an invalid explicit rotation (not omitted).
    static let invalidSentinel = Int.min

    static func isInvalidSentinel(_ value: Int?) -> Bool {
        value == invalidSentinel
    }

    private static func validatedDegrees(_ value: Int) -> Int? {
        switch value {
        case 0, 90, -90, 180:
            return value
        default:
            return invalidSentinel
        }
    }

    static func toVideoOrientation(_ degrees: Int) -> AVCaptureVideoOrientation {
        switch degrees {
        case 0:
            return .portrait
        case 90:
            return .landscapeRight
        case -90:
            return .landscapeLeft
        case 180:
            return .portraitUpsideDown
        default:
            fatalError(invalidRotationMessage)
        }
    }

    /// Applies the image orientation to the pixels so the saved photo keeps the capture rotation.
    static func uprightFullFrame(_ image: UIImage) -> UIImage {
        image.fixedOrientation() ?? image
    }
}
