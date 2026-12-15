# Product requirements
Offline Android VRM home-screen observational sandbox. No LLM/TTS, online account, telemetry or overlay.
## Development preview v0.3.0
Import up to 64 MiB/250k triangles/250k vertices, progress and actionable failures; preserve prior model on invalid import.
GPU preview with soft lighting and procedural humanoid limb animation, 8 actions with automatic cycle and manual preview control, four backgrounds/custom image, optional time lighting, four shader styles. Apply via Android wallpaper confirmation and pause frames when hidden.
Acceptance: CI build, tests, lint; device check of import, rendering, wallpaper lifecycle, settings and motion, GPU performance and memory. Do not claim full VRM compatibility until skinning, textures, MToon and animation are verified.
Redesigned native UI with preview, categorized controls and fixed wallpaper action.
Future: full bind-matrix support, VRMA, spring bones, objects, multiple VRMs, richer simulation.
Original sample fixtures only; user-supplied VRM is not redistributed.
