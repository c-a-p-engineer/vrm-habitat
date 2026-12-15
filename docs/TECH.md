# Technical plan
## Build contract
- Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9, JDK 17, compile/target SDK 35, minimum SDK 26.
- One app module; native Activity and platform widgets initially. No Compose or rendering dependency before the renderer spike.
- CI commands: gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug.
- CI workflow ownership is separate from application code.

## Runtime boundaries
1. Import: Android Storage Access Framework, bounded GLB header probe now; later parse the JSON chunk, VRM extension and resource limits, reject external URLs, verify bone mapping and supported features. Copy or persist a validated selection atomically before replacing the previous model.
2. Renderer: evaluate Filament/gltfio and native WallpaperService surface integration first. Filament alone is not a VRM runtime: MToon, humanoid mapping, expressions and spring bones need explicit support. Evaluate an existing VRM-compatible implementation before custom reimplementation. Keep Android UI independent of the eventual rendering engine.
3. Wallpaper: system preview and wallpaper selection; visibility/surface callbacks own renderer lifetime. Separate render thread if required; release GPU resources on surface destruction. No foreground service or overlay permission for wallpaper-only mode.
4. Behavior: deterministic state machine/utility selection independent of graphics. Start with Idle, Wander, Rest. Bound walking to scene; use animation capabilities and fallback when a model lacks optional motion. A* only when obstacles justify it.
5. Persistence: private app storage, local settings, elapsed-time simulation on resume. No network or microphone permission.
6. Performance: target 30 FPS when visible; low-power 15 FPS option after measuring. Zero scheduled draw loop when hidden. Bound import size and decoded resources.

## Stages
A. Scaffold (launcher, build settings, GLB header probe and unit tests).
B. Renderer spike: render known glTF then VRM 1.0 and 0.x; verify materials and rig. Select engine based on evidence.
C. Wallpaper lifecycle + actual model import and idle/walk.
D. Behavior, touch, fixtures, optimization and prerelease.

## Verification
Unit tests for malformed/short headers and length bounds; CI build, lint and tests; device runbook: install, import valid/invalid VRMs, preview/apply wallpaper, switch apps, lock/unlock, rotate, change model, check memory and frame rate.
Current header probe is deliberately insufficient to accept a model as VRM. No actual model is loaded or persisted in this scaffold.

## References
- https://developer.android.com/build/releases/agp-8-7-0-release-notes
- https://developer.android.com/reference/android/service/wallpaper/WallpaperService.Engine
- https://vrm.dev/en/
- https://github.com/google/filament
