# Product requirements
## Current direction: Preview 13
Home-screen observational sandbox: an empty island, a resident imported as VRM, autonomous construction, and a read-only island journal. The app works offline: no external news, account, telemetry, or LLM. See [Preview 13 scope](preview13-island.md) and [art direction](island-art-direction.md).

## Development preview v0.4.0
Import up to 64 MiB/250k triangles/250k vertices, progress and actionable failures; preserve prior model on invalid import.
GPU preview with soft lighting and procedural humanoid limb animation, 8 actions with automatic cycle and manual preview control, four illustrated backgrounds, legacy presets/custom image, optional time lighting, four shader styles. Apply via Android wallpaper confirmation and pause frames when hidden.
Acceptance: CI build, tests, lint; device check of import, rendering, wallpaper lifecycle, settings and motion, GPU performance and memory. Do not claim full VRM compatibility until skinning, textures, MToon and animation are verified.
Persisted model size 0.5–1.8×, horizontal/vertical placement and reset; scene-specific floor anchors.
Redesigned native UI with preview, categorized controls and fixed wallpaper action.
Future: full bind-matrix support, VRMA, spring bones, objects, multiple VRMs, richer simulation.
Original sample fixtures only; user-supplied VRM is not redistributed.

## Preview 15 の無人島の暮らし

機能の範囲、既存Previewとの分離、検証継続項目は [Preview 15の仕様](preview15-island.md) を参照。

## Preview 16 の寝床・建築・釣り
[実機指摘に対する変更](preview16-island.md)を参照。
