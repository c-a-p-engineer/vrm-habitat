# Technical plan
## Build
Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9, JDK 17, SDK 35/min 26, OpenGL ES 2.0.

## Current direction: Preview 13
Procedural block meshes, seed-based action planning, a separate island save, and offline island notes are documented in [Preview 13 scope](preview13-island.md), [object catalog](island-object-index.md), and [offline notes](resident-news.md). The following v0.4.0 section is historical.

## v0.4.0
- VrmGeometry: GLB 2.0 with VRM 0.x/1.0; hard ceilings 64 MiB file, 4 MiB JSON, 350,000 triangles, 350,000 processed vertices, 4,096 nodes and primitives, depth below 128. The selected scene's mesh instances count individually. Large models can still be refused based on estimated heap usage and current device headroom. Normalization arrays are allocated from actual triangle counts; GPU upload stages the base vertex stream in chunks of at most 3.75 MiB. The VBO itself stays full-size. Limit, unsupported format, truncation, and storage errors are reported at import; the previous selection is kept when import is rejected before saving.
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

## Preview 15 の島進行・セーブ

- `IslandSandbox` が資源・道具・建築を管理し、v1セーブを読み、進行状態をv2で保存。新規Previewは別パッケージなので旧アプリからの自動移し替えはしない。
- `IslandProvisions` は満腹度・寄り道の再発条件を記録。天気は通常の暦から、表示の昼夜は選択速度の時刻から計算。本番の進行・報酬は壁紙が見えていてロックが解除されているときのみ。
- `IslandFooting` と `RoomGait` は面に応じて歩幅・速度・補助関節を変える。`IslandCave.expansion` はC++生成を使い、洞窟段階を描画キャッシュのキーに含める。DebugLabは本番WorldStoreへの参照を持たない。

## Preview 16：可視時間・寝床支持・釣りの軌道
`IslandSandbox` は旧レコードを読み、v3に可視経過と加工・建築状態を保存。`IslandCabin` の床と入口・寝床アンカーを使い、睡眠中は手前壁を外す。`IslandFishing` は時刻から浮き・糸・魚を計算し、魚と糸の先端に同じ座標を使用。モデルはローカル生成、通信は不要。
