// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "NuanceApp",
    platforms: [
        .macOS(.v15)
    ],
    products: [
        .executable(name: "NuanceApp", targets: ["NuanceApp"])
    ],
    targets: [
        .executableTarget(
            name: "NuanceApp",
            path: "Sources/NuanceApp"
        )
    ]
)
