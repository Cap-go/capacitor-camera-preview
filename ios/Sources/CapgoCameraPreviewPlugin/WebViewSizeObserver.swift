import UIKit

/// What a web view width change means for the preview.
enum PreviewResizeAction: Equatable {
    /// Same orientation class (a fold or unfold, Split View, Stage Manager, or a 180 degree
    /// rotation): relayout the frame for the new size and emit `screenResize`.
    case resize
    /// A 90 degree rotation with `rotateWhenOrientationChanged`: run the rotation handlers.
    case rotate
    /// A 90 degree rotation with `rotateWhenOrientationChanged: false`: leave the preview as is.
    case ignoreRotation
}

/// Preview sizing after the web view changes size.
///
/// Rotation is not the only thing that resizes the web view: folding or unfolding a foldable
/// (the iPhone Duo goes from a 466x678 pt cover screen to a 951x669 pt inner screen without any
/// interface orientation change), Stage Manager and Split View all do it too.
enum PreviewResizeLayout {
    /// Whether a web view of `newSize` needs a preview relayout, given the size the preview was
    /// last laid out for: its width changed by at least half a point (fold, unfold, rotation,
    /// Split View / Stage Manager), or it grew taller than the laid-out size (a keyboard that was
    /// open during that layout closed, with the Keyboard plugin's `native` resize mode). A
    /// keyboard opening, or closing back to the laid-out height, never does.
    /// Zero sizes (a web view that is not laid out yet) never count.
    static func sizeChanged(from laidOutSize: CGSize, to newSize: CGSize) -> Bool {
        guard newSize.width > 0, newSize.height > 0 else {
            return false
        }
        return abs(laidOutSize.width - newSize.width) >= 0.5 || newSize.height - laidOutSize.height >= 0.5
    }

    /// Whether an interface orientation string (`currentOrientationString()`) is portrait-shaped
    /// (`portrait`, `portrait-upside-down`) or landscape-shaped; `nil` when unknown.
    static func isPortrait(_ orientation: String) -> Bool? {
        switch orientation {
        case "portrait", "portrait-upside-down":
            return true
        case "landscape-left", "landscape-right":
            return false
        default:
            return nil
        }
    }

    /// The orientation class to record once the preview has been laid out in `orientation`; an
    /// unknown orientation keeps the previous class.
    static func layoutClass(afterLayoutIn orientation: String, previous: Bool?) -> Bool? {
        return isPortrait(orientation) ?? previous
    }

    /// Classifies a width change by comparing the orientation class the preview was last laid out
    /// in with the current one. Only a portrait/landscape flip is a rotation: a 180 degree
    /// rotation (which the resize observer may never see, as it keeps the width) cannot make a
    /// later fold or Split View resize look like one.
    static func action(
        lastLayoutIsPortrait: Bool?,
        orientation: String,
        rotateWhenOrientationChanged: Bool
    ) -> PreviewResizeAction {
        guard let lastLayoutIsPortrait, let isPortrait = isPortrait(orientation), isPortrait != lastLayoutIsPortrait else {
            return .resize
        }
        return rotateWhenOrientationChanged ? .rotate : .ignoreRotation
    }

    /// The preview width and height to use after a resize. A dimension the caller passed
    /// explicitly is kept; one that defaulted to the screen size (or came from aspect ratio
    /// sizing) follows the new screen size, exactly as `start()` would pick it now.
    static func dimensions(
        width: CGFloat?,
        height: CGFloat?,
        widthIsExplicit: Bool,
        heightIsExplicit: Bool,
        screenSize: CGSize
    ) -> (width: CGFloat, height: CGFloat) {
        let newWidth = widthIsExplicit ? (width ?? screenSize.width) : screenSize.width
        let newHeight = heightIsExplicit ? (height ?? screenSize.height) : screenSize.height
        return (width: newWidth, height: newHeight)
    }
}

/// An invisible view that tracks its superview's size and reports the changes that need a
/// preview relayout (see `PreviewResizeLayout.sizeChanged`). It remembers the last reported size
/// as the laid-out size, so a keyboard shrinking the height is not recorded.
///
/// It is added to the web view with flexible width and height, so UIKit resizes it (and calls
/// `layoutSubviews`) whenever the web view resizes, whatever the cause.
final class WebViewSizeObserverView: UIView {
    var onSizeChange: ((CGSize) -> Void)?
    private var lastReportedSize: CGSize

    override init(frame: CGRect) {
        self.lastReportedSize = frame.size
        super.init(frame: frame)
        self.isUserInteractionEnabled = false
        self.backgroundColor = .clear
        self.alpha = 0
        self.isAccessibilityElement = false
        self.autoresizingMask = [.flexibleWidth, .flexibleHeight]
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    /// Records `size` as the laid-out size after a layout the observer did not trigger (a
    /// rotation notification or `setAspectRatio`), so a later change is measured against it: e.g.
    /// a layout made while the keyboard shrank the web view relayouts once the keyboard closes.
    func markLaidOut(_ size: CGSize) {
        guard size.width > 0, size.height > 0 else {
            return
        }
        self.lastReportedSize = size
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let size = self.bounds.size
        guard PreviewResizeLayout.sizeChanged(from: self.lastReportedSize, to: size) else {
            return
        }
        self.lastReportedSize = size
        self.onSizeChange?(size)
    }
}

/// What the preview was last laid out for, as the resize observer compares against it: the
/// orientation class (to tell a fold or Split View resize from a 90 degree rotation) and, through
/// the observer, the web view size.
final class PreviewResizeBookkeeping {
    private(set) var layoutIsPortrait: Bool?
    weak var observer: WebViewSizeObserverView?

    /// A new observer for a session laid out in `orientation`.
    func begin(observer: WebViewSizeObserverView?, orientation: String) {
        self.observer = observer
        self.layoutIsPortrait = PreviewResizeLayout.isPortrait(orientation)
    }

    func end() {
        self.observer = nil
    }

    /// A layout that kept the previous preview dimensions (a rotation notification, or a resize
    /// deferred to a queued rotation relayout): only the orientation class changes. Recording the
    /// web view's live size here would hide a narrowing the observer has not laid out yet.
    func recordLayout(in orientation: String) {
        self.layoutIsPortrait = PreviewResizeLayout.layoutClass(afterLayoutIn: orientation, previous: self.layoutIsPortrait)
    }

    /// A layout that fitted the preview to `webViewSize` (`setAspectRatio`, a rotation relayout).
    func recordFittedLayout(in orientation: String, webViewSize: CGSize) {
        self.recordLayout(in: orientation)
        self.observer?.markLaidOut(webViewSize)
    }
}
