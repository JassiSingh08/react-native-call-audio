export type CallAudioRoute = "earpiece" | "speaker" | "bluetooth" | "wired";

export type CallAudioDevicesChangedEvent = {
  /** Routes the OS currently offers (varies as headsets/BT connect & drop). */
  available: CallAudioRoute[];
  /** Route audio is currently flowing through. */
  selected: CallAudioRoute;
};

export type CallAudioProximityEvent = {
  /** True when something (an ear) is near the sensor. */
  near: boolean;
};

export type ReactNativeCallAudioModuleEvents = {
  onAudioDevicesChanged: (event: CallAudioDevicesChangedEvent) => void;
  onProximityChanged: (event: CallAudioProximityEvent) => void;
};
