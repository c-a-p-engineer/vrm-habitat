# Technical plan
## Build
Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9, JDK 17, SDK 35/min 26, OpenGL ES 2.0.

## v0.4.0
- VrmGeometry: bounded GLB/static transforms, 64 MiB/250k triangles/250k processed vertices/4096 nodes/depth 128; embedded positions/indices; import progress and specific cap errors.
- ModelStore: validate then atomic private replacement.
- GpuScene: VBO uploaded once per model, depth testing, imported smooth normals with face-normal fallback, front fill, linear-space additive emissive material factor, four styles; approximate rest-space humanoid GPU skinning with 22 matrices, no arbitrary inverse bind pose or textures. OpenGL ES 2.0 shader and EGL context verified only by device runbook.
- RenderLoop: dedicated EGL thread; shared preview/wallpaper lifecycle; stop frame scheduling when hidden; target 30 FPS.
- Behavior: 8 procedural root and humanoid joint actions plus tap, automatic cycle and manual preview selection.
- SceneStore: four bundled illustrated PNG backgrounds with sampled thumbnail selection, two legacy procedural backgrounds and private image import, 16 MiB input cap, sampled max 2048 pixels, time lighting toggle and style settings.
- ModelLayout: shared normalized scale, position, floor anchors and bounded wandering. Background texture changes only when the selection/image revision changes.
- No network or microphone permission, foreground service or external AI service.

## Verification
CI build/lint/JVM tests; device runbook: install, import small sample and larger user model; progress/failure/previous model; preview each action; background presets and image, time switch, shader styles; apply wallpaper, app switching, lock/unlock, model replacement, measure memory/FPS/battery. Actual model file is not a repository fixture. Device verification pending.
Future: full bind-matrix skinning/VRMA, MToon/materials, textures, expressions/spring bones, richer environments and scene props.
