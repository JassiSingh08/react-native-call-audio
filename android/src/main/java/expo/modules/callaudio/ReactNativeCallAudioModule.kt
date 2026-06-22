package expo.modules.callaudio

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

// Owns the in-call audio session and output routing. Two routing tiers:
//   • API 31+ : AudioManager.setCommunicationDevice — shares the AudioManager
//     WebRTC's ADM uses, so it routes WITH WebRTC instead of fighting it.
//   • API <31 : legacy setSpeakerphoneOn + Bluetooth SCO. Device-change events
//     come from a BroadcastReceiver (headset plug, SCO + BT profile state).
// Proximity-to-screen-off uses PROXIMITY_SCREEN_OFF_WAKE_LOCK on all versions.
private const val PROXIMITY_TAG = "react-native-call-audio:proximity"

class ReactNativeCallAudioModule : Module() {
  private val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

  private val context: Context
    get() = requireNotNull(appContext.reactContext) { "React context unavailable" }

  private val audioManager: AudioManager
    get() = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

  private val mainHandler = Handler(Looper.getMainLooper())

  private var savedMode: Int = AudioManager.MODE_NORMAL
  private var wakeLock: PowerManager.WakeLock? = null
  private var started = false

  // Modern (31+) device-change source.
  private var deviceCallback: AudioDeviceCallback? = null
  // Legacy (<31) device-change source + remembered route (no communicationDevice
  // to query, so we track what we set).
  private var legacyReceiver: BroadcastReceiver? = null
  private var legacyRoute: String = "earpiece"

  override fun definition() = ModuleDefinition {
    Name("ReactNativeCallAudio")

    Events("onAudioDevicesChanged", "onProximityChanged")

    Function("start") { start() }
    Function("stop") { stop() }
    Function("setRoute") { route: String -> applyRoute(route) }
    Function("getDevices") { devicesPayload() }
    Function("setProximityEnabled") { enabled: Boolean -> setProximity(enabled) }
    Function("hasBluetoothPermission") { hasBluetoothPermission() }

    OnDestroy { stop() }
  }

  private fun start() {
    if (started) return // re-entrant start would clobber savedMode with MODE_IN_COMMUNICATION
    started = true
    val am = audioManager
    savedMode = am.mode
    am.mode = AudioManager.MODE_IN_COMMUNICATION
    applyRoute("earpiece") // phone-call default
    registerDeviceListener()
    emitDevices()
  }

  private fun stop() {
    if (!started) return
    started = false
    unregisterDeviceListener()
    val am = audioManager
    if (modern) {
      am.clearCommunicationDevice()
    } else {
      @Suppress("DEPRECATION")
      run {
        if (am.isBluetoothScoOn) {
          am.stopBluetoothSco()
          am.isBluetoothScoOn = false
        }
        am.isSpeakerphoneOn = false
      }
    }
    am.mode = savedMode
    releaseWakeLock()
  }

  // --- Routing -------------------------------------------------------------

  private fun applyRoute(route: String): String {
    val applied = if (modern) applyRouteModern(route) else applyRouteLegacy(route)
    emitDevices()
    return applied
  }

  private fun applyRouteModern(route: String): String {
    val am = audioManager
    val targetTypes = when (route) {
      "speaker" -> intArrayOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
      "bluetooth" ->
        intArrayOf(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET)
      "wired" ->
        intArrayOf(
          AudioDeviceInfo.TYPE_WIRED_HEADSET,
          AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
          AudioDeviceInfo.TYPE_USB_HEADSET)
      else -> intArrayOf(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE)
    }
    val device = am.availableCommunicationDevices.firstOrNull { it.type in targetTypes }
    return if (device != null && am.setCommunicationDevice(device)) route else currentRoute()
  }

  @Suppress("DEPRECATION")
  private fun applyRouteLegacy(route: String): String {
    val am = audioManager
    // Always tear down the previous special routing first.
    if (am.isBluetoothScoOn) {
      am.stopBluetoothSco()
      am.isBluetoothScoOn = false
    }
    am.isSpeakerphoneOn = false

    when (route) {
      "speaker" -> am.isSpeakerphoneOn = true
      "bluetooth" -> {
        am.startBluetoothSco()
        am.isBluetoothScoOn = true
      }
      // earpiece / wired: speaker off + no SCO already routes correctly (a wired
      // headset takes priority at the hardware level when connected).
    }
    legacyRoute = route
    return route
  }

  private fun currentRoute(): String {
    if (modern) return routeOf(audioManager.communicationDevice?.type)
    val am = audioManager
    @Suppress("DEPRECATION")
    return when {
      am.isSpeakerphoneOn -> "speaker"
      am.isBluetoothScoOn -> "bluetooth"
      isWiredConnectedLegacy() -> "wired"
      else -> "earpiece"
    }
  }

  private fun routeOf(type: Int?): String = when (type) {
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "speaker"
    AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET -> "bluetooth"
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_USB_HEADSET -> "wired"
    else -> "earpiece"
  }

  private fun availableRoutes(): List<String> {
    val routes = linkedSetOf("earpiece", "speaker")
    if (modern) {
      audioManager.availableCommunicationDevices.forEach { routes.add(routeOf(it.type)) }
    } else {
      if (isBluetoothConnectedLegacy()) routes.add("bluetooth")
      if (isWiredConnectedLegacy()) routes.add("wired")
    }
    return routes.toList()
  }

  @Suppress("DEPRECATION")
  private fun isWiredConnectedLegacy(): Boolean = audioManager.isWiredHeadsetOn

  // API 31+ needs the runtime BLUETOOTH_CONNECT grant for setCommunicationDevice /
  // availableCommunicationDevices to see BT routes; pre-31 the install-time
  // BLUETOOTH perm always applies. Without it BT routing silently no-ops, so the
  // app can call this to gate the BT control / trigger a permission request.
  private fun hasBluetoothPermission(): Boolean {
    if (!modern) return true
    return context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) ==
      PackageManager.PERMISSION_GRANTED
  }

  @Suppress("DEPRECATION") // getDefaultAdapter is the only option on the <31 path
  private fun isBluetoothConnectedLegacy(): Boolean {
    val adapter = BluetoothAdapter.getDefaultAdapter() ?: return false
    return try {
      adapter.getProfileConnectionState(BluetoothProfile.HEADSET) ==
        BluetoothProfile.STATE_CONNECTED
    } catch (_: SecurityException) {
      false
    }
  }

  private fun devicesPayload(): Map<String, Any> =
    mapOf("available" to availableRoutes(), "selected" to currentRoute())

  private fun emitDevices() {
    sendEvent("onAudioDevicesChanged", devicesPayload())
  }

  // --- Device-change listeners --------------------------------------------

  private fun registerDeviceListener() {
    if (modern) {
      if (deviceCallback != null) return
      deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>?) = emitDevices()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>?) = emitDevices()
      }
      audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler)
    } else {
      if (legacyReceiver != null) return
      legacyReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
          // A device came or went, or a BT-route we requested became (un)available
          // — if the selected route is gone, drop back to earpiece.
          if (legacyRoute == "bluetooth" && !isBluetoothConnectedLegacy()) {
            applyRouteLegacy("earpiece")
          }
          emitDevices()
        }
      }
      val filter = IntentFilter().apply {
        addAction(AudioManager.ACTION_HEADSET_PLUG)
        addAction(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)
        addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
      }
      context.registerReceiver(legacyReceiver, filter)
    }
  }

  private fun unregisterDeviceListener() {
    deviceCallback?.let { audioManager.unregisterAudioDeviceCallback(it) }
    deviceCallback = null
    legacyReceiver?.let {
      try {
        context.unregisterReceiver(it)
      } catch (_: IllegalArgumentException) {
        // already unregistered
      }
    }
    legacyReceiver = null
  }

  // --- Proximity -----------------------------------------------------------

  @Suppress("DEPRECATION")
  private fun setProximity(enabled: Boolean) {
    if (!enabled) {
      releaseWakeLock()
      return
    }
    if (wakeLock != null) return
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    if (!pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) return
    wakeLock =
      pm.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, PROXIMITY_TAG).apply {
        setReferenceCounted(false)
        acquire()
      }
  }

  private fun releaseWakeLock() {
    wakeLock?.let { if (it.isHeld) it.release() }
    wakeLock = null
  }
}
