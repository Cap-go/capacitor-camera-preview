import UIKit
import XCTest
@testable import CapgoCameraPreview

final class WebViewSizeObserverTests: XCTestCase {
    // iPhone Duo cover and inner screens, in points.
    private let cover = CGSize(width: 466, height: 678)
    private let inner = CGSize(width: 951, height: 669)

    func testSizeChangedIgnoresZeroAndSubPointChanges() {
        XCTAssertFalse(PreviewResizeLayout.sizeChanged(from: cover, to: .zero))
        XCTAssertFalse(PreviewResizeLayout.sizeChanged(from: cover, to: CGSize(width: 466.2, height: 678)))
        // Height-only shrink: the Keyboard plugin resizing the web view.
        XCTAssertFalse(PreviewResizeLayout.sizeChanged(from: cover, to: CGSize(width: 466, height: 380)))
        // Growing taller than the laid-out size: a keyboard open during that layout closed.
        XCTAssertTrue(PreviewResizeLayout.sizeChanged(from: CGSize(width: 466, height: 380), to: cover))
        XCTAssertTrue(PreviewResizeLayout.sizeChanged(from: cover, to: inner))
        XCTAssertTrue(PreviewResizeLayout.sizeChanged(from: .zero, to: cover))
    }

    func testDefaultDimensionsFollowTheNewScreen() {
        let result = PreviewResizeLayout.dimensions(
            width: cover.width,
            height: cover.height,
            widthIsExplicit: false,
            heightIsExplicit: false,
            screenSize: inner
        )
        XCTAssertEqual(result.width, inner.width)
        XCTAssertEqual(result.height, inner.height)
    }

    func testExplicitDimensionsAreKept() {
        let result = PreviewResizeLayout.dimensions(
            width: 200,
            height: 300,
            widthIsExplicit: true,
            heightIsExplicit: false,
            screenSize: inner
        )
        XCTAssertEqual(result.width, 200)
        XCTAssertEqual(result.height, inner.height)
    }

    func testObserverReportsSuperviewResizes() {
        let container = UIView(frame: CGRect(origin: .zero, size: cover))
        let observer = WebViewSizeObserverView(frame: container.bounds)
        container.addSubview(observer)
        var reported: [CGSize] = []
        observer.onSizeChange = { reported.append($0) }

        container.frame = CGRect(origin: .zero, size: inner)
        observer.layoutIfNeeded()
        XCTAssertEqual(observer.bounds.size, inner)
        XCTAssertEqual(reported, [inner])

        // A layout pass at the same size reports nothing new.
        observer.setNeedsLayout()
        observer.layoutIfNeeded()
        XCTAssertEqual(reported, [inner])

        // A keyboard shrinking only the height is not reported.
        container.frame = CGRect(origin: .zero, size: CGSize(width: inner.width, height: 300))
        observer.layoutIfNeeded()
        XCTAssertEqual(reported, [inner])

        container.frame = CGRect(origin: .zero, size: cover)
        observer.layoutIfNeeded()
        XCTAssertEqual(reported, [inner, cover])
    }

    func testOrientationClasses() {
        XCTAssertEqual(PreviewResizeLayout.isPortrait("portrait"), true)
        XCTAssertEqual(PreviewResizeLayout.isPortrait("portrait-upside-down"), true)
        XCTAssertEqual(PreviewResizeLayout.isPortrait("landscape-left"), false)
        XCTAssertEqual(PreviewResizeLayout.isPortrait("landscape-right"), false)
        XCTAssertNil(PreviewResizeLayout.isPortrait("unknown"))
    }

    func testSameOrientationClassIsAResize() {
        // Fold/unfold or Split View in the same orientation.
        XCTAssertEqual(
            PreviewResizeLayout.action(lastLayoutIsPortrait: true, orientation: "portrait", rotateWhenOrientationChanged: true),
            .resize
        )
        // After an unseen 180 degree rotation into upside-down, a width change is still a resize.
        XCTAssertEqual(
            PreviewResizeLayout.action(lastLayoutIsPortrait: true, orientation: "portrait-upside-down", rotateWhenOrientationChanged: true),
            .resize
        )
        XCTAssertEqual(
            PreviewResizeLayout.action(lastLayoutIsPortrait: true, orientation: "portrait-upside-down", rotateWhenOrientationChanged: false),
            .resize
        )
        // Unknown orientation or no previous layout: relayout for the new size.
        XCTAssertEqual(
            PreviewResizeLayout.action(lastLayoutIsPortrait: true, orientation: "unknown", rotateWhenOrientationChanged: false),
            .resize
        )
        XCTAssertEqual(
            PreviewResizeLayout.action(lastLayoutIsPortrait: nil, orientation: "landscape-left", rotateWhenOrientationChanged: false),
            .resize
        )
    }

    func testQuarterTurnFollowsTheRotationOption() {
        XCTAssertEqual(
            PreviewResizeLayout.action(lastLayoutIsPortrait: true, orientation: "landscape-left", rotateWhenOrientationChanged: true),
            .rotate
        )
        XCTAssertEqual(
            PreviewResizeLayout.action(lastLayoutIsPortrait: false, orientation: "portrait-upside-down", rotateWhenOrientationChanged: true),
            .rotate
        )
        XCTAssertEqual(
            PreviewResizeLayout.action(lastLayoutIsPortrait: true, orientation: "landscape-right", rotateWhenOrientationChanged: false),
            .ignoreRotation
        )
    }

    func testObserverRestoresTheHeightAfterAKeyboardConstrainedResize() {
        let keyboardOpenCover = CGSize(width: cover.width, height: 380)
        let keyboardOpenInner = CGSize(width: inner.width, height: 370)
        let container = UIView(frame: CGRect(origin: .zero, size: keyboardOpenCover))
        let observer = WebViewSizeObserverView(frame: container.bounds)
        container.addSubview(observer)
        var reported: [CGSize] = []
        observer.onSizeChange = { reported.append($0) }

        // Unfold (or a Split View resize) while the keyboard is open: laid out at the reduced height.
        container.frame = CGRect(origin: .zero, size: keyboardOpenInner)
        observer.layoutIfNeeded()
        XCTAssertEqual(reported, [keyboardOpenInner])

        // The keyboard closes: the full height comes back and must relayout the preview.
        container.frame = CGRect(origin: .zero, size: inner)
        observer.layoutIfNeeded()
        XCTAssertEqual(reported, [keyboardOpenInner, inner])

        // The keyboard opens again: the preview keeps its full-height layout.
        container.frame = CGRect(origin: .zero, size: keyboardOpenInner)
        observer.layoutIfNeeded()
        XCTAssertEqual(reported, [keyboardOpenInner, inner])
    }

    func testObserverDoesNotTakeTouches() {
        let observer = WebViewSizeObserverView(frame: CGRect(origin: .zero, size: cover))
        XCTAssertFalse(observer.isUserInteractionEnabled)
        XCTAssertEqual(observer.autoresizingMask, [.flexibleWidth, .flexibleHeight])
    }
}
