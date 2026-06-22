import { registerWebModule, NativeModule } from "expo";

import {
  CallAudioRoute,
  CallAudioDevicesChangedEvent,
  ReactNativeCallAudioModuleEvents,
} from "./ReactNativeCallAudio.types";

// Web has no telephony audio session; everything is an inert no-op.
class ReactNativeCallAudioModule extends NativeModule<ReactNativeCallAudioModuleEvents> {
  start() {}
  stop() {}
  setRoute(route: CallAudioRoute): CallAudioRoute {
    return route;
  }
  getDevices(): CallAudioDevicesChangedEvent {
    return { available: ["speaker"], selected: "speaker" };
  }
  setProximityEnabled(_enabled: boolean) {}
  hasBluetoothPermission(): boolean {
    return false;
  }
}

export default registerWebModule(
  ReactNativeCallAudioModule,
  "ReactNativeCallAudioModule",
);
