# Product requirements
## Goal
Android users choose a VRM and watch the character live and play on their home screen without cloud services. The target experience is an observational sandbox, not a chatbot.

## Scope
- P0: local import (VRM 0.x and 1.0), correct model/material rendering, live wallpaper preview and selection, autonomous idle/wander/rest.
- P1: touch reaction, VRMA, facial expressions, secondary motion, simple furniture and toys.
- P2: time-of-day, persistence, multiple characters, optional behavior profiles.
- Non-goals: LLM/TTS, overlay over other apps, AOD, online accounts, remote telemetry, Play Store deployment.

## Acceptance for v0.1.0
- Install an APK and open the launcher Activity on supported Android devices.
- Choose a local VRM via the system file picker. No broad storage permissions or network use; malformed/non-VRM files produce a useful error without replacing the last valid selection.
- Render a supported sample with correct orientation, material and stable idle animation, including after reopening the app.
- Apply the live wallpaper with system confirmation; character moves visibly on home screen.
- Stop continuous rendering while the wallpaper is hidden or the surface is destroyed; resume without crash.
- Verify on an Android device; measure frame rate, memory and battery separately.
- Public source and prerelease APK via GitHub Releases; signing key must never enter Git history.

## Character fixtures
Original low-poly mascot, slime and dog-like animal. Start with a humanoid-rigged mascot and evaluate stylized nonhuman anatomy separately. VRM requires a humanoid bone mapping; nonhumanoid procedural motion may need a separate glTF asset format rather than claiming universal VRM compatibility. No third-party character assets without permission.

## Current milestone
Requirements and Android scaffold only. Full import validation, 3D rendering, wallpaper service, motion, device testing and release are separate milestones.
