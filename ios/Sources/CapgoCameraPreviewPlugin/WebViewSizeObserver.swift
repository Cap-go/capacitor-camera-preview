import UIKit

/// Preview sizing after the web view changes size.
///
/// Rotation is not the only thing that resizes the web view: folding or unfolding a foldable
/// (the iPhone Duo goes from a 466x678 pt cover screen to a 951x669 pt inner screen without any
/// interface orientation change), Stage Manager and Split View all do it too.
enum PreviewResizeLayout {
    /// Whether a web view resize should relayout the preview: its width changed by at least half
    /// a point. Every fold, unfold, rotation and Split View / Stage Manager width change does that;
    /// a height-only change (the Keyboard plugin's `native` resize mode) must not move the preview.
    /// Zero sizes (a web view that is not laid out yet) never count.
    static func sizeChanged(from oldSize: CGSize, to newSize: CGSize) -> Bool {
        guard newSize.width > 0, newSize.height > 0 else {
            return false
        }
        return abs(oldSize.width - newSize.width) >= 0.5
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

/// An invisible view that tracks its superview's size and reports every change.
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

    override func layoutSubviews() {
        super.layoutSubviews()
        let size = self.bounds.size
        let changed = PreviewResizeLayout.sizeChanged(from: self.lastReportedSize, to: size)
        if size.width > 0, size.height > 0 {
            self.lastReportedSize = size
        }
        guard changed else {
            return
        }
        self.onSizeChange?(size)
    }
}
