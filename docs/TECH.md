# Technical plan
## Build
Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9, JDK 17, compile/target SDK 35, min SDK 26. Native Activity, WallpaperService and JVM tests.

## v0.1.0 preview
- VrmGeometry: bounded embedded GLB parser and static world transforms. Float positions, indexed/nonindexed triangles, basic base-color materials, VRM0 orientation normalization. No skin deformation, textures, morphs or full VRM validation. Cap 64 MiB, 24k triangles, 120k processed vertices, 4096 nodes, depth 128.
- ModelStore: validate before AtomicFile replacement; private storage only.
- HabitatScene: orthographic 3D projection, depth sorted flat triangles on Canvas. Deliberately low-poly CPU preview, not a full GPU renderer.
- Behavior: deterministic time-based wander/rest/bounce, tap response. Root transform only.
- HabitatWallpaper: native Engine lifecycle, visible-only scheduling at approximately 12.5 FPS target, model I/O worker. Actual performance unmeasured. Activity preview uses the same scene.
- No app network or microphone permissions, foreground service, or external AI service.

## Next stages
GPU rendering (evaluate Filament or existing VRM renderer), texture/MToon, skeletal and VRMA motion, spring bones, richer behavior, scene props, frame budget measurement. Do not call the current subset a full VRM runtime.

## Verification
JVM tests for header boundaries and behavior. CI assembleDebug/testDebugUnitTest/lintDebug. Device runbook: install, choose each sample, malformed file, wallpaper preview/apply, home swipe, tap, switch app, lock/unlock, relaunch, replace model, measure frame rate/memory/battery. Device runbook is pending.

References: https://developer.android.com/reference/android/service/wallpaper/WallpaperService.Engine and https://vrm.dev/en/
