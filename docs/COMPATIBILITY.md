# Known compatibility limitations

These depend on the head unit's firmware and cannot be verified without the device.

- **Bluetooth metadata**: titles, artwork and controls come from whatever MediaSession the head unit's Bluetooth app publishes. Some firmwares publish no session; then Sulley falls back to media keys and shows "Nothing playing". Use **Settings → Music → Bluetooth diagnostics** to see what the unit exposes.
- **Connected phone name**: comes from ACL broadcasts or the hidden `BluetoothDevice.isConnected()`. Some units hide it, and the status then reads "Not connected" even while audio plays.
- **Audio visualizer**: `Visualizer(0)` needs the playback output mix. Many units route Bluetooth audio outside it or block session 0. Sulley then hides the bars; it never animates fake ones.
- **Brightness**: system-wide only after "Modify system settings" is granted. Some units use their own brightness controller and ignore it.
- **Volume**: changes `STREAM_MUSIC`. Units with an external amplifier or custom volume service may not follow.
- **Voice search**: needs the Google app or a system voice assistant. Without one, a message explains that it is unavailable.
- **In-app updates**: GitHub's API does not show releases of a **private** repository to the app, so the check reports "could not be reached". It works if the repository (or a separate releases repository) is public. Installing also needs "Install unknown apps" allowed for Sulley.
- **Notification access screen**: some Chinese firmwares hide it; Sulley then opens the app details page.
- **Untested on hardware**: every screenshot was rendered on the JVM (Robolectric) with sample data. Real-device testing is still needed.
