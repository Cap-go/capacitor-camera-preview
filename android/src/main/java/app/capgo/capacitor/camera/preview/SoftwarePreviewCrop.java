package app.capgo.capacitor.camera.preview;

import android.view.Surface;

/**
 * Center-crop geometry used when the ViewPort crop is unavailable and a still photo is cropped in
 * software to match the visible preview. The rotation is the one the photo was captured with, so
 * a concurrent recording that changes shared state cannot alter a pending photo's crop.
 */
public final class SoftwarePreviewCrop {

    private SoftwarePreviewCrop() {}

    /**
     * @param captureRotation {@link Surface} rotation the photo was captured with.
     * @return {@code {x, y, width, height}} of the crop inside the image.
     */
    public static int[] cropRect(int imageWidth, int imageHeight, int previewWidth, int previewHeight, int captureRotation) {
        int previewW = Math.max(1, previewWidth);
        int previewH = Math.max(1, previewHeight);

        // If the physical capture orientation does not match the preview orientation, swap the ratio.
        boolean physicalInLandscape = captureRotation == Surface.ROTATION_90 || captureRotation == Surface.ROTATION_270;
        boolean previewIsPortrait = previewH > previewW;
        if (physicalInLandscape == previewIsPortrait) {
            int temp = previewW;
            previewW = previewH;
            previewH = temp;
        }

        float previewRatio = (float) previewW / (float) previewH;
        float imgRatio = (float) imageWidth / (float) imageHeight;

        int targetW = imageWidth;
        int targetH = imageHeight;
        if (imgRatio > previewRatio) {
            // Image wider than preview: crop width
            targetW = Math.round(imageHeight * previewRatio);
        } else if (imgRatio < previewRatio) {
            // Image taller than preview: crop height
            targetH = Math.round(imageWidth / previewRatio);
        }
        int x = Math.max(0, (imageWidth - targetW) / 2);
        int y = Math.max(0, (imageHeight - targetH) / 2);
        return new int[] { x, y, Math.min(targetW, imageWidth - x), Math.min(targetH, imageHeight - y) };
    }
}
