require 'json'

package = JSON.parse(File.read(File.join(__dir__, 'package.json')))

Pod::Spec.new do |s|
  s.name = 'CapgoCameraPreview'
  s.version = package['version']
  s.summary = package['description']
  s.license = package['license']
  s.homepage = package['repository']['url']
  s.author = package['author']
  s.source = { :git => package['repository']['url'], :tag => s.version.to_s }
  s.ios.deployment_target = '16.0'
  s.default_subspec = 'Core'

  s.subspec 'Core' do |core|
    core.source_files = 'ios/Sources/**/*.{swift,h,m,c,cc,mm,cpp}'
    core.dependency 'Capacitor'
  end

  s.subspec 'NativeSurface' do |surface|
    surface.dependency 'CapgoCameraPreview/Core'
    surface.dependency 'CapgoCapacitorNativeSurface', '>= 9.1.0'
  end

  s.swift_version = '5.1'
  s.pod_target_xcconfig = { 'SWIFT_ACTIVE_COMPILATION_CONDITIONS' => '$(inherited) CAPGO_CAMERA_PREVIEW_DISABLE_CALLKIT' } # CameraPreview CallKit (configured by sync hook)
end
