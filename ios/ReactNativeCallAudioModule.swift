import ExpoModulesCore
import AVFoundation
import UIKit

// iOS routing via AVAudioSession. We DON'T own WebRTC's session config beyond
// category/mode + the speaker override — the OS handles BT/wired automatically
// and reports changes through routeChangeNotification, which we forward to JS.

public class ReactNativeCallAudioModule: Module {
  private let session = AVAudioSession.sharedInstance()
  private var preferSpeaker = false
  private var started = false

  public func definition() -> ModuleDefinition {
    Name("ReactNativeCallAudio")

    Events("onAudioDevicesChanged", "onProximityChanged")

    Function("start") { self.start() }
    Function("stop") { self.stop() }
    Function("setRoute") { (route: String) -> String in self.applyRoute(route) }
    Function("getDevices") { self.devicesPayload() }
    Function("setProximityEnabled") { (enabled: Bool) in self.setProximity(enabled) }
    // iOS has no per-app permission for call-audio output routing; always true.
    Function("hasBluetoothPermission") { true }

    OnStartObserving {
      NotificationCenter.default.addObserver(
        self, selector: #selector(self.routeChanged(_:)),
        name: AVAudioSession.routeChangeNotification, object: nil)
    }
    OnStopObserving {
      NotificationCenter.default.removeObserver(
        self, name: AVAudioSession.routeChangeNotification, object: nil)
    }
    OnDestroy { self.stop() }
  }

  // MARK: - Lifecycle

  private func start() {
    if started { return }
    started = true
    preferSpeaker = false
    try? session.setCategory(
      .playAndRecord, mode: .voiceChat,
      options: [.allowBluetooth, .allowBluetoothA2DP])
    try? session.setActive(true)
    try? session.overrideOutputAudioPort(.none) // earpiece default
    emitDevices()
  }

  private func stop() {
    if !started { return }
    started = false
    setProximity(false)
    try? session.overrideOutputAudioPort(.none)
    try? session.setActive(false, options: [.notifyOthersOnDeactivation])
  }

  // MARK: - Routing

  private func applyRoute(_ route: String) -> String {
    switch route {
    case "speaker":
      preferSpeaker = true
      try? session.overrideOutputAudioPort(.speaker)
    default:
      // earpiece / bluetooth / wired: clear the speaker override and let the OS
      // route to the connected device (BT/wired auto-route when present).
      preferSpeaker = false
      try? session.overrideOutputAudioPort(.none)
    }
    // No emit here — the override settles async; routeChangeNotification fires the
    // settled value. An immediate emit would broadcast a stale route and fight the
    // optimistic JS update.
    return route
  }

  private func currentRoute() -> String {
    let outputs = session.currentRoute.outputs
    if let port = outputs.first?.portType {
      switch port {
      case .builtInSpeaker: return "speaker"
      case .bluetoothA2DP, .bluetoothLE, .bluetoothHFP: return "bluetooth"
      case .headphones, .headsetMic, .usbAudio, .carAudio: return "wired"
      default: return "earpiece"
      }
    }
    return "earpiece"
  }

  private func availableRoutes() -> [String] {
    var routes: Set<String> = ["earpiece", "speaker"]
    for input in session.availableInputs ?? [] {
      switch input.portType {
      case .bluetoothHFP, .bluetoothLE: routes.insert("bluetooth")
      case .headsetMic, .headphones, .usbAudio, .carAudio: routes.insert("wired")
      default: break
      }
    }
    return Array(routes)
  }

  private func devicesPayload() -> [String: Any] {
    ["available": availableRoutes(), "selected": currentRoute()]
  }

  private func emitDevices() {
    sendEvent("onAudioDevicesChanged", devicesPayload())
  }

  @objc private func routeChanged(_ note: Notification) {
    // The OS may move us off the speaker on a route change; re-assert intent.
    if preferSpeaker, currentRoute() != "speaker" {
      try? session.overrideOutputAudioPort(.speaker)
    }
    emitDevices()
  }

  // MARK: - Proximity

  private func setProximity(_ enabled: Bool) {
    DispatchQueue.main.async {
      let device = UIDevice.current
      device.isProximityMonitoringEnabled = enabled
      if enabled {
        NotificationCenter.default.addObserver(
          self, selector: #selector(self.proximityChanged),
          name: UIDevice.proximityStateDidChangeNotification, object: device)
      } else {
        NotificationCenter.default.removeObserver(
          self, name: UIDevice.proximityStateDidChangeNotification, object: device)
      }
    }
  }

  @objc private func proximityChanged() {
    sendEvent("onProximityChanged", ["near": UIDevice.current.proximityState])
  }
}
