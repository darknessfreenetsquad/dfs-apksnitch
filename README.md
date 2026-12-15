# DFS App Snitch

Native Android network-monitoring project.

## Implemented in this milestone
- Installed, launchable app inventory with app icons and package names.
- Per-UID received and transmitted byte counters using Android `TrafficStats`, where the device exposes them.
- Live refresh every two seconds while the dashboard is open.
- Aggregate totals for the visible launchable-app UIDs only (not a complete device-wide total).
- Explicit UI distinction between measured byte counters and packet-level connection details that are not implemented.

## Not implemented yet
This build does not capture packets, run a VPN, identify remote IPs/ports/domains, inspect TLS handshakes, or maintain connection history. It does not decrypt HTTPS or read other apps' private data. Those features require a correctly implemented VPN packet-forwarding engine and careful Android-version testing. A VPN that reads and discards packets would break the user's internet connection, so packet interception is intentionally not enabled in this milestone.

## Android limitations
- `TrafficStats.getUidRxBytes/getUidTxBytes` may return -1 on devices that do not expose counters.
- Counters are cumulative since boot and can be unavailable or shared across packages with a shared UID.
- App inventory visibility is subject to Android package-visibility policy and distribution rules.

## Build
Run `gradle assembleDebug` with JDK 17 and Gradle 8.9, or use the GitHub Actions Android workflow.
