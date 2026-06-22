import { NativeModule, requireNativeModule } from "expo";

import {
  CallAudioRoute,
  CallAudioDevicesChangedEvent,
  ReactNativeCallAudioModuleEvents,
} from "./ReactNativeCallAudio.types";

declare class ReactNativeCallAudioModule extends NativeModule<ReactNativeCallAudioModuleEvents> {
  /** Begin owning the call audio session (MODE_IN_COMMUNICATION). Starts on earpiece. */
  start(): void;
  /** Release the session and restore prior audio mode. */
  stop(): void;
  /** Force a specific output. Returns the route actually applied. */
  setRoute(route: CallAudioRoute): CallAudioRoute;
  /** Current available + selected routes (same shape as onAudioDevicesChanged). */
  getDevices(): CallAudioDevicesChangedEvent;
  /** Enable/disable proximity-to-screen-off (held only during a call). */
  setProximityEnabled(enabled: boolean): void;
  /**
   * Whether bluetooth call-audio routing is usable. Android 12+ needs the runtime
   * BLUETOOTH_CONNECT grant or BT routing silently no-ops; always true elsewhere.
   */
  hasBluetoothPermission(): boolean;
}

export default requireNativeModule<ReactNativeCallAudioModule>(
  "ReactNativeCallAudio",
);
