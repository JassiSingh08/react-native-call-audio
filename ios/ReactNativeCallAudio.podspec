Pod::Spec.new do |s|
  s.name           = 'ReactNativeCallAudio'
  s.version        = '0.2.0'
  s.summary        = 'Native call audio routing (earpiece/speaker/bluetooth) + proximity'
  s.description    = 'Owns the in-call audio session and routing for voice/video calls.'
  s.author         = ''
  s.homepage       = 'https://docs.expo.dev/modules/'
  s.platforms      = {
    :ios => '15.1'
  }
  s.source         = { git: '' }
  s.static_framework = true

  s.dependency 'ExpoModulesCore'

  # Swift/Objective-C compatibility
  s.pod_target_xcconfig = {
    'DEFINES_MODULE' => 'YES',
  }

  s.source_files = "**/*.{h,m,mm,swift,hpp,cpp}"
end
