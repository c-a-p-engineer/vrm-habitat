# VRM Habitat
Offline Android live wallpaper where VRM characters live and play autonomously.

## v0.2.0 development preview
- Select a local VRM with progress and import errors; private app storage. Limits: 64 MiB, 250,000 triangles, 250,000 processed vertices.
- OpenGL ES 2.0 depth-buffered renderer, static mesh geometry, simple toon/matte/gloss/flat shader styles.
- Eight automatic/preview-selectable root actions: idle, wander, jump, spin, dance, sleep, stretch, cheer; tap reaction.
- Four procedural backgrounds, custom image import (16 MiB, downsampled to at most 2048 pixels), optional local-time lighting.
- System live wallpaper; visible-only frame scheduling, 30 FPS target.

**Limitations:** GLB 2.0 VRM 0.x/1.0, triangle meshes with float positions, embedded binary, no sparse accessors. Static mesh transforms only: no full skinning, textures, MToon, morphs, spring bones, VRMA or full VRM conformance. Actions are whole-model transforms, not limb animation. Runtime speed, actual model appearance and device wallpaper lifecycle require device testing. Background image EXIF rotation is not implemented.

[Samples](samples/README.md) (not bundled). No account, network permission or AI service.

## Build
JDK 17, Gradle 8.9, Android SDK 35.
```sh
gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```
Debug APK: app/build/outputs/apk/debug/app-debug.apk. No Gradle Wrapper yet. Use trusted CI or verified signed release.
