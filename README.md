# VRM Habitat
An offline Android live wallpaper where VRM characters live and play autonomously.

## v0.1.0 experimental preview
Select a local VRM using the Android file picker. The app displays a flat-color 3D geometry preview, moves/bounces the character, and opens the system live wallpaper picker. The selected model is kept in private app storage; no account or network permission is needed.

**Limits:** GLB 2.0 with VRM 0.x / 1.0 extension; triangle meshes with float positions, embedded binary data, up to 64 MiB, 24,000 triangles and 120,000 processed vertices. Static mesh transforms only, not general skeletal bind/animation, texture, MToon, morph, spring bone, or complete VRM conformance. The provided low-poly experimental fixtures are the intended initial test cases. Larger or unsupported files may be rejected or appear incorrectly. The CPU renderer is deliberately limited; actual device performance and launcher compatibility need testing.

- [Sample models](samples/README.md) (download a .vrm individually; not bundled)
- [Product requirements](docs/PRODUCT.md)
- [Technical plan](docs/TECH.md)

## Build
JDK 17, Gradle 8.9, Android SDK 35.
```sh
gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```
Debug APK: app/build/outputs/apk/debug/app-debug.apk. CI uses installed Gradle; no wrapper yet.
Install only from the repository's verified release or trusted CI artifact. A debug artifact is not a stable signed release.
