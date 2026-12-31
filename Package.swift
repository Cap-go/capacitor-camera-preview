// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "CapgoCameraPreview",
    platforms: [.iOS(.v16)],
    products: [
        .library(
            name: "CapgoCameraPreview",
            targets: ["CapgoCameraPreview"])
    ],
    dependencies: [
        .package(url: "https://github.com/ionic-team/capacitor.git", from: "9.0.0"),
        .package(url: "https://github.com/Cap-go/capacitor-native-surface.git", from: "9.0.3"), // native-surface (configured by sync hook)
    ],
    targets: [
        .target(
            name: "CapgoCameraPreview",
            dependencies: [
                .product(name: "Capacitor", package: "capacitor"),
                .product(name: "CapgoNativeSurfaceCore", package: "capacitor-native-surface"), // native-surface (configured by sync hook)
                .product(name: "CapgoCapacitorNativeSurface", package: "capacitor-native-surface"), // native-surface (configured by sync hook)
            ],
            path: "ios/Sources/CapgoCameraPreviewPlugin",
            swiftSettings: [.define("CAPGO_CAMERA_PREVIEW_DISABLE_CALLKIT")] // CameraPreview CallKit (configured by sync hook)
        ),
        .testTarget(
            name: "CapgoCameraPreviewTests",
            dependencies: ["CapgoCameraPreview"],
            path: "ios/Tests/CameraPreviewPluginTests")
    ]
)
