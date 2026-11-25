// swift-tools-version:5.3

import PackageDescription

let package = Package(
  name: "tauri-plugin-addressbook",
  platforms: [
    .iOS(.v13),
  ],
  products: [
    .library(
      name: "tauri-plugin-addressbook",
      type: .static,
      targets: ["tauri-plugin-addressbook"])
  ],
  dependencies: [
    .package(name: "Tauri", path: "../.tauri/tauri-api")
  ],
  targets: [
    .target(
      name: "tauri-plugin-addressbook",
      dependencies: [
        .byName(name: "Tauri")
      ],
      path: "Sources")
  ]
)
