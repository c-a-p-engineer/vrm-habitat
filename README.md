# VRM Habitat
An offline Android live wallpaper where VRM characters live and play autonomously.

Status: early Android scaffold. VRM rendering and simulation are not implemented yet. The import screen checks the GLB container header, not VRM conformance.

- [Product requirements](docs/PRODUCT.md)
- [Technical plan](docs/TECH.md)

## Build
JDK 17, Gradle 8.9, Android SDK 35. Install these locally or use the repository CI.
```sh
gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```
Debug APK: `app/build/outputs/apk/debug/app-debug.apk`.
The project currently uses installed Gradle; a Gradle Wrapper is not yet included.
No network permission, accounts, AI API, server, or paid runtime service is required by the app.
No release APK has been published.
