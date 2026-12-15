# DFS App Snitch

Android recreation project inspired by the historical App Snitch interface.

## Current milestone: 0.1.0
- Native Android application (Kotlin).
- Black, minimal installed-app inventory screen.
- Lists launchable apps and package IDs.
- GitHub Actions builds and uploads a debug APK.

## Important status
This milestone does **not** capture network traffic yet. It does not display fabricated IP addresses, ports, timestamps, or TLS data. The traffic engine is the next implementation milestone.

## Build
Run `gradle assembleDebug` with JDK 17 and Gradle 8.9, or use the Android APK workflow.
