# Product requirements
## Goal
Android users choose a VRM and watch the character live and play on their home screen without cloud services. An observational sandbox, not a chatbot.

## Scope
- P0: local import (VRM 0.x and 1.0), 3D rendering, live wallpaper preview and selection, autonomous idle/wander/rest.
- P1: full materials, skeletal motion, touch reaction, VRMA, facial expressions, secondary motion, furniture and toys.
- P2: time-of-day, persistence, multiple characters, optional behavior profiles.
- Non-goals: LLM/TTS, overlay over other apps, AOD, online accounts, remote telemetry, Play Store deployment.

## v0.1.0 experimental acceptance
- Install an APK, launch, and select local low-poly sample VRM.
- Render geometry with flat colors; root moves, bounces, rests and reacts to taps. No claim of full VRM fidelity.
- Reject malformed/unsupported or oversized inputs without replacing the previous valid model; no network or broad storage permission.
- Apply wallpaper using Android system confirmation; stop draw scheduling when hidden/surface destroyed.
- Build, JVM tests, lint, and device smoke check. Device smoke is pending and must be identified in the release.
- Public prerelease only with verified APK signing and explicit limitations.

Original low-poly mascot, slime and anthropomorphic dog fixtures are not bundled. General humanoid rendering and physically correct four-legged animation are future work.
