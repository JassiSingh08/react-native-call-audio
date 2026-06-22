import type { EventSubscription } from "expo-modules-core";

import CallAudio from "./ReactNativeCallAudioModule";
import type {
  CallAudioRoute,
  CallAudioDevicesChangedEvent,
  CallAudioProximityEvent,
} from "./ReactNativeCallAudio.types";

export default CallAudio;
export * from "./ReactNativeCallAudio.types";

export const startCallAudio = () => CallAudio.start();
export const stopCallAudio = () => CallAudio.stop();
export const setRoute = (route: CallAudioRoute) => CallAudio.setRoute(route);
export const getDevices = () => CallAudio.getDevices();
export const setProximityEnabled = (enabled: boolean) =>
  CallAudio.setProximityEnabled(enabled);
export const hasBluetoothPermission = () => CallAudio.hasBluetoothPermission();

export const addDevicesChangedListener = (
  cb: (e: CallAudioDevicesChangedEvent) => void,
): EventSubscription => CallAudio.addListener("onAudioDevicesChanged", cb);

export const addProximityListener = (
  cb: (e: CallAudioProximityEvent) => void,
): EventSubscription => CallAudio.addListener("onProximityChanged", cb);
