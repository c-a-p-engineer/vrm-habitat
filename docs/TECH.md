# Technical plan
## Build
Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9, JDK 17, SDK 35/min 26, OpenGL ES 2.0.

## v0.2.0
- VrmGeometry: bounded GLB/static transforms, 64 MiB/250k triangles/250k processed vertices/4096 nodes/depth 128; embedded positions/indices; import progress and specific cap errors.
- ModelStore: validate then atomic private replacement.
- GpuScene: VBO uploaded once per model, depth testing, face normals, four simple material styles; no skinning or texture support. OpenGL ES 2.0 shader and EGL context verified only by device runbook.
- RenderLoop: dedicated EGL thread; shared preview/wallpaper lifecycle; stop frame scheduling when hidden; target 30 FPS.
- Behavior: 8 root transform actions plus tap, automatic cycle and manual preview selection.
- SceneStore: four procedural backgrounds and private image import, 16 MiB input cap, sampled max 2048 pixels, time lighting toggle and style settings.
- No network or microphone permission, foreground service or external AI service.

## Verification
CI build/lint/JVM tests; device runbook: install, import small sample and larger user model; progress/failure/previous model; preview each action; background presets and image, time switch, shader styles; apply wallpaper, app switching, lock/unlock, model replacement, measure memory/FPS/battery. Actual model file is not a repository fixture. Device verification pending.
Future: proper skinning/VRMA, MToon/materials, textures, expressions/spring bones, richer environments and scene props.
