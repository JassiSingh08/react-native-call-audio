# Changelog

## 0.2.0

- Add `hasBluetoothPermission()` — on Android 12+ the `BLUETOOTH_CONNECT` grant is
  required at runtime for Bluetooth routing; use this to gate your Bluetooth control.
  Always `true` on iOS and Android ≤11.
- `"wired"` routing now also covers USB-C audio and CarPlay (iOS `usbAudio`/`carAudio`,
  Android `TYPE_USB_HEADSET`).
- `startCallAudio()` / `stopCallAudio()` are now idempotent — a duplicate `start` no
  longer overwrites the saved audio mode that `stop` restores.
- Align podspec version with `package.json` / `build.gradle`.

## 0.1.0

- Initial release: in-call audio session ownership, earpiece/speaker/bluetooth/wired
  output routing, device-change events, and proximity-to-screen-off.
