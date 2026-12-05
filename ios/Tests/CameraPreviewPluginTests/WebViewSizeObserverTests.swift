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
        // Height-only change: the Keyboard plugin resizing the web view.
        XCTAssertFalse(PreviewResizeLayout.sizeChanged(from: cover, to: CGSize(width: 466, height: 380)))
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

    func testObserverDoesNotTakeTouches() {
        let observer = WebViewSizeObserverView(frame: CGRect(origin: .zero, size: cover))
        XCTAssertFalse(observer.isUserInteractionEnabled)
        XCTAssertEqual(observer.autoresizingMask, [.flexibleWidth, .flexibleHeight])
    }
}
