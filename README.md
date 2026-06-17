# react-native-call-audio

In-call audio session ownership and output routing (earpiece / speaker / bluetooth /
wired) plus proximity-to-screen-off, for React Native (Expo Modules API, New
Architecture). One JS API, native implementations per platform:

- **Android** — `AudioManager.setCommunicationDevice` (API 31+), `AudioDeviceCallback`
  for real device-change events, `PROXIMITY_SCREEN_OFF_WAKE_LOCK`.
- **iOS** — `AVAudioSession` routing + speaker override, `routeChangeNotification`,
  `isProximityMonitoringEnabled`.

It depends on no calling SDK. It works with LiveKit, react-native-webrtc, Twilio,
Agora, Daily, SIP, or no WebRTC at all.

## Install

```sh
npm install react-native-call-audio
npx expo prebuild
```

Peer deps: `expo`, `react`, `react-native`. No LiveKit / WebRTC dependency.

## Usage

```ts
import {
  startCallAudio,
  stopCallAudio,
  setRoute,
  getDevices,
  setProximityEnabled,
  addDevicesChangedListener,
} from "react-native-call-audio";

// On call connect:
startCallAudio();              // owns the session, starts on earpiece
setProximityEnabled(true);     // ear-to-phone blanks the screen

const sub = addDevicesChangedListener(({ available, selected }) => {
  // available: ("earpiece" | "speaker" | "bluetooth" | "wired")[]
  // selected:  the current output
});

setRoute("speaker");           // returns the route applied

// On call end:
sub.remove();
setProximityEnabled(false);
stopCallAudio();
```

## ⚠️ Using with a WebRTC SDK (LiveKit, react-native-webrtc, etc.)

This module **owns the call audio session**. If your WebRTC SDK also manages the
audio session (most do by default), the two will fight — last writer wins, routing
becomes non-deterministic, and on Android the device list comes back empty. You MUST
tell the WebRTC SDK to NOT manage audio so this module is the sole owner.

**LiveKit (`@livekit/react-native`)** — before any LiveKit usage (e.g. `index.ts`):

```ts
import { registerGlobals } from "@livekit/react-native";

// Let react-native-call-audio own the session; LiveKit must not also manage it.
registerGlobals({ autoConfigureAudioSession: false });
```

Do **not** call `setupIOSAudioManagement` or `AudioSession.startAudioSession()` /
`configureAudio()` — those hand the session back to LiveKit and reintroduce the
conflict.

**Other WebRTC stacks** — disable their built-in audio-session/route management
(the equivalent of the flag above) and drive routing only through this module.

## Platform support

- **Android 12+ (API 31+):** modern `setCommunicationDevice` + `AudioDeviceCallback`.
- **Android 5–11 (API 21–30):** legacy `setSpeakerphoneOn` + Bluetooth SCO, with a
  `BroadcastReceiver` for device-change events. Floor is **API 21**.
- **iOS 15.1+** (the APIs used go back further; the floor just matches typical apps).

## Platform notes

- **iOS:** BT/wired auto-route when connected; `setRoute("bluetooth"/"wired")` clears
  the speaker override and lets the OS route to the connected device.
- **Android Bluetooth:** declares `BLUETOOTH_CONNECT` (API 31+) and `BLUETOOTH`
  (≤30) via manifest merge — no host-app setup needed.
