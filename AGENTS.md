# VRM Habitat — 作業ガイド

ひとりで無人島に暮らす住民を、Androidの壁紙から眺めるアプリ。短く開いても行動が読め、次に開いたとき生活の痕跡が残ることを優先する。手動の空腹管理・罰則・ログインを要求しない。プレビューとホーム壁紙は別の入口で、プレビューは本番のセーブを変更しない。

## 仕様変更時の決まり
- **仕様を変更するたびに、実装前に一度、関連資料の変更・追加が必要か確認する。** 画面、動作、保存、モデル、検証条件などの影響を確認し、必要な資料は実装と同じ変更に含める。不要なら作業報告に「資料更新不要」と理由を記す。
- [機能と前提](docs/PRODUCT.md)、[構成と依存](docs/TECH.md)、[島の仕様](docs/preview13-island.md)、[Preview 14の変更](docs/preview14-offline.md)、[Preview 15の仕様](docs/preview15-island.md)、[Preview 16の仕様](docs/preview16-island.md)、[Preview 17の仕様](docs/preview17-island.md)、[Preview 18の仕様](docs/preview18-island.md)、[Preview 19の仕様](docs/preview19-island.md)、[Preview 20の仕様](docs/preview20-island.md)、[Preview 21の仕様](docs/preview21-island.md)、[造形ルール](docs/island-art-direction.md)、[制作記録](docs/preview13-worklog.md)、[場所別オブジェクト台帳](docs/island-object-index.md)、[編集用CSV](docs/island-object-index.csv)から、変更が当たる資料だけを更新する。
- 新規・修正・廃止した小物は、場所・名前・用途・出現条件・生成元・検証状態を台帳へ。造形見本とAPK/実機で確認した表示は別に記録する。アプリ側に管理台帳を露出しない。

## アイデア・実装予定・正式資料の流れ
1. 採否未定の案は [docs/island-ideas.md](docs/island-ideas.md) に置く。
2. 採用時に [docs/island-backlog.md](docs/island-backlog.md) へ移し、元の案は削除する。条件・合格基準を書き、未実装・検証途中の項目だけ残す。
3. 実装と必要な検証が済んだ変更と同じ差分で、確定した挙動を機能仕様・技術資料・造形ルール・オブジェクト台帳など該当する正式資料へ転記する。その更新を確認してから、実装予定の元項目を削除する。部分実装の場合は完了部分だけ移し、残りを予定に書き直す。
4. 完了一覧は別に複製しない。正式資料とコミットを辿れるようにし、実機等で未検証の項目を完了扱いしない。

## 実装の入口
- 生活と保存: `RenderLoop.kt` / `HomeRoutine.kt` / `IslandLife.kt` / `WorldStore.kt`。セーブはモード別、ホームで可視・ロック解除時にのみ進む。旧ワールドを勝手に上書きしない。
- 島とカメラ: `IslandRoutes.kt` / `IslandMap.kt` / `FieldTravel.kt` / `CinematicCamera.kt`。屋外は IslandSurface と共通メッシュ、洞窟は別。地図の経路表示は履歴ではなく現在の目的地の目安。
- 造形: `RoomMeshes.kt` / `IslandProps.kt` / `IslandExtras.kt`。C++生成元は `tools/model_life.cpp` と `tools/model_island_cave.cpp`。対応する生成Kotlinは直接作り替えず再生成する。私物VRMを同梱しない。
- 時間・天気・描画: `HabitatClock.kt` / `IslandWeather.kt` / `IslandPower.kt` / `GpuScene.kt`。省電力の表示変更は住民の時計を書き換えない。天気は島内のシミュレーションで、現実の天気ではない。
- 分担する場合は担当名・所有ファイル・成果物・合格条件を先に決める。APKビルドと統合描画は別担当の検証を歓迎する。

## 配布前
外部ニュースは未搭載。追加する場合は[配布・表示の利用条件](docs/resident-news.md)を実装前に確認する。
1. C++を再生成して再現性を確認し、ユニットテストとGLES2を確認。
2. 同じ縦画角で地形の見切れ、明暗、住民の接地と移動を確認。プレビューから本番セーブが変わらないことも確認。
3. APKのパッケージ、署名、SHA-256を確認し、直接 `.apk` を渡す。実機未確認のセンサー、FPS、電池、ランチャー動作を確認済み扱いしない。公開・pushは別途の依頼範囲。
