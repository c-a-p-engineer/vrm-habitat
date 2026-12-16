# VRM Habitat
Offline Android live wallpaper where VRM characters live and play autonomously.

## v0.6.0 development preview
- One procedural 3D dollhouse with floor, walls, rug, bed, desk, shelves and window. Depth-buffered furniture and props; simple bounded swept movement with furniture collision.
- Toy box: blocks, ball, plush and one reusable imported static GLB prop (8 MiB / 20k triangles); up to eight saved placements with position and removal controls. Local play director approaches, picks up, carries and places props; stacks blocks and rolls balls. Hand attachment uses the humanoid palette with a root-relative fallback.
- Limitations: toy motion is kinematic, not rigid-body physics or exact IK; placement is restricted to the central clear floor; scene geometry is fixed. Only self-contained GLB geometry and material colors, no textures. Runtime play state is transient; edited layout persists.
- Select a local VRM with progress and import errors; private app storage. Limits: 64 MiB, 250,000 triangles, 250,000 processed vertices.
- OpenGL ES 2.0 depth-buffered renderer, rest-space humanoid skinning approximation, imported smooth normals, emissive material factors and soft front lighting, simple toon/matte/gloss/flat shader styles.
- Fifteen automatic/preview-selectable actions: idle, wander, jump, spin, dance, sleep, stretch, cheer, explore depth, approach, peek, escape, knock, press and look. Local randomized scheduler avoids consecutive repeats and pauses when hidden.
- Perspective camera and depth-aware floor placement; deliberate edge exits and re-entry, climbing gestures, glass contact effects, touch-coordinate head tracking (root fallback for unrigged models). No camera, sensors or network needed.
- Camera tab with horizontal/vertical framing, yaw, pitch and zoom. Try Lifted to leave more blank space below the character, or the left and right presets. Settings are reused by preview and wallpaper. No background-image picker or runtime image background; the 3D dollhouse is the scene. Local-time lighting is optional.
- Redesigned dark UI, live preview, action/camera/size/style/toy tabs, persistent wallpaper CTA.
- Persistent character size (0.5–1.8×), horizontal placement and vertical framing; the character remains on the 3D floor.
- System live wallpaper; visible-only frame scheduling, 30 FPS target.

**Limitations:** GLB 2.0 VRM 0.x/1.0, triangle meshes with float positions, embedded binary, no sparse accessors. Humanoid joints use a 22-matrix GPU palette and normalized rest-space weights; auxiliary joints follow their nearest humanoid ancestor. Assumes authored geometry is in bind pose; arbitrary inverse bind matrices, textures, MToon, morphs, spring bones, VRMA and full VRM conformance remain unsupported. Glass contact, climbing and gaze are procedural approximations, not exact IK, collision or eyeball tracking. Wallpaper touch delivery depends on launcher. Runtime speed, actual model appearance and device wallpaper lifecycle require device testing. Biometric controls belong to Android; compare the actual lock screen with the wallpaper and adjust the frame if necessary.

[Samples](samples/README.md) (not bundled). No account, network permission or AI service.

## Build
JDK 17, Gradle 8.9, Android SDK 35.
```sh
gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```
Debug APK: app/build/outputs/apk/debug/app-debug.apk. No Gradle Wrapper yet. Use trusted CI or verified signed release.
