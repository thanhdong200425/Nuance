// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "NuanceApp",
    platforms: [
        .macOS(.v15)
    ],
    products: [
        .executable(name: "NuanceApp", targets: ["NuanceApp"]),
        .library(name: "NuanceCore", targets: ["NuanceCore"])
    ],
    targets: [
        .target(
            name: "NuanceCore",
            path: "Sources/NuanceCore"
        ),
        .executableTarget(
            name: "NuanceApp",
            dependencies: ["NuanceCore"],
            path: "Sources/NuanceApp",
            resources: [
                .process("Resources")
            ]
        ),
        .testTarget(
            name: "NuanceCoreTests",
            dependencies: ["NuanceCore"],
            path: "Tests/NuanceCoreTests"
        )
    ]
)
