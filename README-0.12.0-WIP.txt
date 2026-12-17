VRM Habitat 0.12.0 WIP
Base: public b92a227 + previously delivered 0.11.1 preview
Full source archive, not an APK. No remote changes or publication.

Changes:
- Launcher / lock-screen orientation stays system-controlled.
- With the existing opt-in tilt switch, a visible wallpaper responds even if
  the display stays portrait. Lock screen uses a short ±9° lean with no slide
  or hop; existing lock-screen framing and clipping remain in place.
- Toy box: a selected toy can be requested directly. This refers to the
  app's own 3D scene; it does not recognize or interact with launcher icons.
- Pastel wall shelves, books and plants, softer teddy details, and new
  defaults for layouts that have not previously been saved.
- Added unit cases for targeted toy interaction and restrained lock-screen tilt.

Verification: Git diff --check and ZIP integrity. Android build, unit tests,
and Android device behavior not yet verified for this WIP. With Gradle and
Android SDK 35: gradle -PhabitatPreview=true :app:testDebugUnitTest :app:assembleDebug
