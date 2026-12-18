# VRM Habitat：無人島オブジェクト台帳

**場所を選ぶ → 何があるか見る → 出現条件と作り直す元を確認する**ための管理資料です。アプリ設定やホーム壁紙には追加しません。[Excel等で開くCSV](island-object-index.csv)には同じ一覧があります。

| 場所 | ひと目でわかる見どころ |
|---|---|
| 庭・小屋 | 畑、牛と柵、巣箱。新規の家なしには初期設備がなく、探してから建てる |
| 森 | 木々、伐採跡、木材、小鳥、任意の的当て |
| 川 | 木の橋、泳ぐ魚、夜のホタル |
| 浜・山 | 砂浜と波・沖の島、雪山と洞窟入口 |
| 洞窟 | 岩壁と発光する結晶。持ち帰り用の小物あり |
| 家の中 | 居間・寝室・台所。和風は畳と布団、住民は3種＋取込 |

![畑と育成・牧場・観察・遊びの小物の造形見本](images/island-props-contact.png)

見本の順、左から。上段：畝、苗、野菜、じょうろ、羊。下段：鶏、巣箱、水桶、観察瓶、的。**造形確認用の単独メッシュ投影**であり、Android実機の配置・サイズ・動作を証明する画像ではありません。

### 台帳の読み方

Preview 13 のブロック造形は [無人島の造形規格](island-art-direction.md) を参照。下に残る旧版投影は造形の変遷資料で、今のモデルを写した画像ではありません。

- **継承**は従来の生成元・場面を確認したもの。細かな頂点単位の部品は一つの造形にまとめています。
- **新規・形状確認**は単独メッシュと基本的なデータ検証まで。表の出現条件は場面設計です。APKでは場面遷移・カメラ・接触・泳ぐ／歩く等の動作を別に確認してください。
- **新規・コード確認**は生成元や接続先があるもの。表示条件・画角は統合版で確認してください。ユーザー取込のVRMや小物は配布物に含めません。

## 場所・小物・住民一覧

| 場所 | 名前 | 用途 | 出現条件 | 生成元 | 状態 |
|---|---|---|---|---|---|
| 川・採集 | 釣り竿 | 魚がかかる前の手元の道具 | 釣りの前半 | Kotlin: IslandDelightProps / island_rod | 単独形状テスト・実機未確認 |
| 庭・畑 | 畝 | 植物を並べる土台 | 畑の場面 | Kotlin: BlockIslandProps / furrows | P13ブロック造形・単体確認 |
| 庭・畑 | 苗 | 成長前の見た目 | 植え付け後・成長前 | Kotlin: BlockIslandProps / sprout | P13ブロック造形・単体確認 |
| 庭・畑 | 熟した野菜 | 育った状態・収穫の合図 | 生育後・収穫段階 | Kotlin: BlockIslandProps / crop | P13ブロック造形・単体確認 |
| 庭・畑 | じょうろ | 水やりの道具 | 水やりの場面 | Kotlin: BlockIslandProps / water_can | P13ブロック造形・単体確認 |
| 庭・牧場 | 羊 | 以前の牧場にいる動物 | Preview 11では描画停止（造形は保持） | Kotlin: IslandProps / sheep | 新規・形状確認 |
| 庭・西の牧場 | 鶏 | 奥の区画を歩き回る（最大4羽） | 餌やり実績で増える | Kotlin: IslandProps / hen と IslandCow | 牧区・個体間隔の回帰テスト、実機未確認 |
| 庭・西の牧場 | 水桶 | 牛区画の門寄りに配置、牛と住民の通路から外す | 牧場の場面 | Kotlin: IslandProps / water_trough と IslandCow | 描画と当たり判定の座標を共有、実機未確認 |
| 庭・西の牧場 | 牛・餌 | 牛の一時脱走と帰還。広い手前区画に最大3頭、門前に餌やり地点 | 既存の牧場出現条件・餌やり実績 | Kotlin: IslandProps / IslandCow | 牧区・状態保存・経路の回帰テスト、実機未確認 |
| 庭・西の牧場 | 状態つき柵 | 外郭5.65×5.00（従来の約2.6倍）。無傷・ひび・隙間・補修、牛・鶏の仕切り | 牛がいる時 | Kotlin: IslandProps / IslandCow | 乾いた原っぱ・門・仕切りの回帰テスト、実機未確認 |
| 庭・自然観察 | 巣箱 | 鳥を眺める場所の目印 | 庭、鳥は初回観察後の晴天時 | Kotlin: IslandProps / nest_box | 新規・形状確認 |
| 庭・自然観察 | 観察瓶 | 自然観察の小道具 | 自然観察の場面 | Kotlin: IslandProps / observation_jar | 新規・形状確認 |
| 森・遊び | 的 | 遊びの目標物 | 設定を有効にした日の散歩・森プレビュー | Kotlin: IslandProps / target | 新規・形状確認 |
| 川 | 木の橋・手すり・緩い坂 | 岸をつなぐ、魚をのぞく | 川の場面 | C++: tools/model_life.cpp → CppLife | 継承 |
| 川・修繕地 | 束ねた橋板 | 原木ではなく加工・運搬済みの材料を示す | 橋の板を準備・施工する場面 | Kotlin: BlockIslandProps / bridge_planks | P13新規・単体形状確認 |
| 川 | 魚 | 泳ぐ・ときどき跳ねる | 昼の川 | C++: tools/model_life.cpp → CppLife / Kotlin: FieldLife | 継承 |
| 庭 | 蝶 | 飛び回る・住人の目を引く | 昼の庭、蝶の行動選択時 | C++: tools/model_life.cpp → CppLife / Kotlin: FieldLife | 継承 |
| 森・山・海 | 小鳥 | 飛び回る | 昼の各フィールド | C++: tools/model_life.cpp → CppLife / Kotlin: FieldLife | 継承 |
| 庭・川 | ホタル | 夜の飛び回る光 | 夜の庭・川 | C++: tools/model_life.cpp → CppLife / Kotlin: FieldLife | 継承 |
| 庭 | 芝地・石畳・花・低木・樹・柵 | 庭の背景と小径 | 庭を表示 | Kotlin: RoomMeshes.garden | 継承 |
| 森・屋外 | 針葉樹・小岩・花・小径 | 林と散歩道 | 森などを表示 | Kotlin: RoomMeshes.outdoor | 継承 |
| 川 | 水面・岸の小石・さざなみ | 橋の下を流れる川 | 川を表示 | Kotlin: RoomMeshes.outdoor | 継承 |
| 浜 | 砂浜・波・沖の島・貝色の小物 | 海辺の背景 | 浜を表示 | Kotlin: RoomMeshes.outdoor | 継承 |
| 山 | 稜線・雪山・石・小径 | 山の背景と散歩道 | 山を表示 | Kotlin: RoomMeshes.outdoor | 継承 |
| 山・洞窟 | 洞口・岩壁・岩峰 | 地上と洞窟をつなぐ景観 | 山または洞窟を表示 | C++: tools/model_island_cave.cpp → IslandCave | 新規・コード確認 |
| 洞窟 | 洞内の床・岩壁・結晶群 | 探検の通路・発光する目印 | 洞窟を表示 | C++: tools/model_island_cave.cpp → IslandCave | 新規・コード確認 |
| 洞窟・持ち帰り | 結晶の記念品 | 探検の成果を見せる小物 | 採取・持ち帰りの演出で使用 | C++: tools/model_island_cave.cpp → IslandCave | 新規・コード確認 |
| 庭・家なし | テント・寝袋 | 家を建てるまでの寝床 | 旧セーブのみ・屋根完成前 | Kotlin: BlockIslandProps / tent, bedroll | P13ブロック造形・単体確認 |
| 庭・家なし | 床・壁・屋根 | 木の小屋ができる工程 | 建築の進捗で順に表示 | Kotlin: BlockIslandProps / floor, walls, roof | P13ブロック造形・単体確認 |
| 庭・工作 | 工作台 | 工作の手元を見せる | 庭の工作エリア | Kotlin: BlockIslandProps / workshop | P13ブロック造形・単体確認 |
| 庭・工作 | 木製ベンチ | 完成後の腰掛け | ベンチ完成後 | Kotlin: BlockIslandProps / bench | P13ブロック造形・単体確認 |
| 庭・工作 | 木のコマ | 作ってから遊ぶおもちゃ | コマ完成後 | Kotlin: BlockIslandProps / top | P13ブロック造形・単体確認 |
| 森・採集 | 若木・切り株・木材 | 伐採の前後・運ぶ材料 | 伐採と運搬の場面 | Kotlin: BlockIslandProps / sapling, stump, logs | P13ブロック造形・単体確認 |
| 庭・採集 | 掘り跡・石 | 掘った跡と運ぶ材料 | 地面を掘る場面 | Kotlin: BlockIslandProps / hole, stone | P13ブロック造形・単体確認 |
| 川・庭 | 摘んだ花・植えた花 | 摘み取りから植え替え | 植物を採集・植える場面 | Kotlin: BlockIslandProps / flower | P13ブロック造形・単体確認 |
| 森・庭 | 斧・スコップ | 工作と採集の道具 | 伐採または掘る場面 | Kotlin: BlockIslandProps / axe, spade | P13ブロック造形・単体確認 |
| 室内・居間 | ラグ・部屋の壁・窓・飾り | 住人の生活空間 | 居間・内装テーマ選択 | Kotlin: RoomMeshes | 継承 |
| 室内・居間 | 本・ページ・ゲームコントローラー | 読書・ゲーム | 対象の生活行動中 | Kotlin: ActivityMeshes | 継承 |
| 室内・寝室 | ベッド・布団・枕・台・照明・窓・カーテン | 就寝・寝返り | 洋風などの寝室を表示 | Kotlin: RoomMeshes.bedroom | 継承 |
| 室内・和室 | 畳・敷き布団・障子・行灯 | 和風の就寝場所 | 和風の寝室を表示 | Kotlin: RoomMeshes.japaneseBedroom | 継承 |
| 室内・台所 | 台・収納・瓶・植木鉢・皿・マグ | 台所の景観と生活動作 | 台所を表示 | Kotlin: RoomMeshes.kitchen | 継承 |
| おもちゃ・飾り | ブロック・ボール・ぬいぐるみ・カップケーキ・アヒル・星・ギフト | 住人の遊びと飾り | ユーザー配置など | Kotlin: ToyKind / RoomMeshes | 継承 |
| おもちゃ・飾り | ユーザー取込小物 | 好きな立体物を置く | ユーザーが取込・配置 | ユーザー提供 / ToyKind.IMPORTED | 継承・同梱なし |
| 住民・全域 | お月見ねこ | 初回の住人 | 新規環境の既定、または選択 | mascots/cat.vrm / tools/generate_mascots.py | 継承 |
| 住民・全域 | 桃色うさぎ | 別の住人 | 住人として選択 | mascots/rabbit.vrm / tools/generate_mascots.py | 継承 |
| 住民・全域 | 空色スライム | 手足のない別の住人 | 住人として選択 | mascots/slime.vrm / tools/generate_mascots.py | 継承 |
| 住民・全域 | ユーザー取込VRM | ユーザーの住人 | ユーザーがVRMを取込・選択 | ユーザー提供 / ModelStore | 継承・同梱なし |
| 庭・牧場 | 木柵 | 牧場のしるし | 栽培と料理を一巡したあと | Kotlin: IslandExtras / pasture | 統合コード確認 |
| 台所・キャンプ | 鍋 | 収穫した物を料理 | 調理・食事中 | Kotlin: IslandExtras / island_pot | 統合コード確認 |
| 庭 | ランタン | 夕暮れとテントの明かり | 夕景オプション作動中または雨宿り | Kotlin: IslandExtras / island_lantern | 統合コード確認 |
| 山・洞窟 | 固定ランタン | 入口と坑道の光 | 各場面を表示 | C++: tools/model_island_cave.cpp → IslandCave | 造形確認 |
| 庭・建築地 | 土地選定の杭・点検札 | 四隅と候補地を示す | 土地選定後・建屋未着工 | Kotlin: StarterProps / site_markers | 新規・形状確認 |
| 庭・建築地 | 仮屋根の四柱 | 建築中のシルエット見本 | 建築序盤の床施工中 | Kotlin: StarterProps / shelter_posts | 新規・形状確認 |
| 庭・建築地 | 布の雨よけ | 床を張った後の簡易屋根 | 基礎の完成後。初期の雨避難は既存の退避場所へ | Kotlin: StarterProps / rain_shelter | 新規・形状確認 |
| 庭・森 | 赤い果実 | 拾う・運ぶ・味わう | 果実の採集／食事の場面 | Kotlin: BlockIslandProps / fruit | P13ブロック造形・単体確認 |
| 森 | 木の実（どんぐり） | 拾う・持ち帰る | 木の実を見つけた場面 | Kotlin: BlockIslandProps / nuts | P13ブロック造形・単体確認 |
| 川 | 釣れた魚 | 釣りが成功したことを見せる | 魚を釣り上げた後。遊泳する魚とは別 | Kotlin: BlockIslandProps / caught_fish | P13ブロック造形・単体確認 |
| 浜 | 漂流瓶 | 便りを届ける | 浜辺の漂流物イベント | Kotlin: BlockIslandProps / drift_bottle | P13ブロック造形・単体確認 |
| 浜・持ち帰り | 便り | 瓶の中身を読んで見せる | 便りを開く場面。島の便りを端末内だけで表示 | Kotlin: BlockIslandProps / drift_letter | P13ブロック造形・単体確認 |
| 浜・贈り物 | 風鈴 | 開封後の贈り物の造形 | 風鈴が贈り物または飾りとして選ばれた場面 | Kotlin: BlockIslandProps / wind_chime | P13ブロック造形・単体確認 |
| 浜・贈り物 | リボンの箱 | 贈り物を開ける前の目印 | 未開封の贈り物が配置された場面 | Kotlin: BlockIslandProps / gift_box | P13ブロック造形・単体確認 |

![候補地の杭、四柱、布の雨よけ](images/starter-props-contact.png)

建築開始の造形見本。左から候補地の杭、四柱、布の雨よけ。単独メッシュの比較で、実機での出現・動作確認とは別です。

![果実、木の実、釣れた魚、漂流瓶、便り、風鈴、贈り物の造形見本](images/island-delight-props-contact.png)

採集と漂流物の単独メッシュ見本。実機の出現・動作確認とは別です。

## 描画・演出・UI（立体物の点数には含めない）

| 分類 | 内容 | 切替・見える条件 | 生成元 |
|---|---|---|---|
| 時間表示 | 太陽・月・星・朝昼晩の空 | 壁紙の時計に従う屋外の空 | DaySky / GpuScene |
| 天気 | 晴れ・曇り・雨・嵐の判定と空の色 | 島の日時で切替。外部天気ではない | IslandWeather / 屋外描画 |
| 省電力の夕景 | 夕焼け色へなめらかに寄せる＋描画間隔を延ばす | 端末が省電力かつ夕景の設定を有効にした時。住人の時計は変えない | IslandPower |
| 画風 | オリジナル、フィギュア、手ごね粘土、切り絵、セルアニメ | ユーザー設定。立体の寸法や配置は変えない | WorldLook / GpuScene |
| リアクション | ♥、怒り、きらめき、Zzz | 対象の行動と表示面に応じる | ReactionMeshes / GpuScene |
| 島の地図 | 6地点のピン、ルートの足跡 | アプリ内のプレビューへの入口。ホーム画面の立体物ではない | IslandMap / IslandRoutes |
| 旧素材 | 部屋・草地・空・浜のPNG | リポジトリ内保管素材。現在の3D背景として表示されるとは限らない | app/src/main/assets/backgrounds |

### 更新手順

新しい造形を追加したら、一覧にも「場所・名前・用途・出現条件・生成元・状態」を追加します。形だけ確認したものとAPKで表示・動作を確認したものは分けて記録します。

### Preview 15 の追加モデル

| 場所 | 小物 | 用途・出現条件 | 生成元 | 状態 |
|---|---|---|---|---|
| 拠点 | 葉っぱ屋根・増築庇 | 雨よけ・増築を終えると設置 | IslandLifeExtras | 統合済み・実機未確認 |
| 拠点 | 整地の跡・焚き火 | 整地／初回着火を終えると表示 | IslandLifeExtras | 統合済み・実機未確認 |
| 海岸 | 桟橋・手漕ぎ舟 | 建造後。乗船中は住民に追従 | IslandLifeExtras | 統合済み・実機未確認 |
| 洞窟 | 棚と照明・貯蔵区画 | 掘り広げた段階に応じて出現 | model_island_cave.cpp | C++再現性確認・実機未確認 |
| 森・浜 | 蜂・カニ | 対象地の短い寄り道イベント | IslandLifeExtras | 統合済み・実機未確認 |
| 雨の屋外 | 泥のしぶき | 泥で移動している間 | IslandLifeExtras | 統合済み・実機未確認 |

### Preview 16：小屋、寝床と釣り
| 場所 | 小物 | 用途・出現条件 | 生成元 | 状態 |
|---|---|---|---|---|
| 拠点 | 葉の寝床・広げた小屋・ベッド | 小屋の段階と寝姿に対応。睡眠中の手前壁は切り欠き | IslandCabin | 形状検査、端末未確認 |
| 拠点 | 杭組み・板材 | 骨組み施工中・資材置き場 | IslandLifeExtras | 統合、端末未確認 |
| 川・海 | 竿・糸・浮き・水しぶき・魚かご | 釣り中。魚と糸を時刻で同期 | IslandLifeExtras / IslandFishing | 単体・統合、端末未確認 |


### Preview 17 の追加物
| 場所 | 名前 | 用途／出現条件 | 生成元 |
|---|---|---|---|
| 野営地 | 石囲い・石と粘土のかまど | 炉を組む／かまどをクラフト | SandboxAccentProps.kt |
| 川岸 | 粘土・渡り石 | 作業中に粘土、浅瀬には常設の石 | SandboxAccentProps.kt・BlockIslandMeshes.kt |
| 草地 | 干し草の餌箱 | 草を乾燥し、牛に与えるとき | SandboxAccentProps.kt |
| 川 | ささくれた板・通行止め板 | 橋の耐久に連動 | SandboxAccentProps.kt |
| 小屋 | 変色した屋根・隙間のある屋根 | 摩耗段階・雨漏りに連動 | IslandCabin.kt |

上記のAndroid壁紙実機表示は未確認。


### Preview 18 の追加・変更
- 庭・畑：耕した土（収穫後も残る）、苗、熟した作物。描画は `GpuScene`、状態は `IslandCultivation`。
- 森・山・水辺：地域の鳥・魚、森のウサギ・シカ・イノシシ、浜のカニ。出現は `IslandWildlife`、造形と動作は `FieldLife`。
- 砂浜・泥道：左右の接地で短く足跡、雨で早く消える。 `IslandFootprints` と `GpuScene`。実機確認は継続。

### Preview 19 の追加・変更
- 山域の奥：歩行範囲外の雪山（`IslandTerrain`・`BlockIslandMeshes`）。
- 屋外の夜：手持ち松明（`IslandLifeExtras`・`IslandTorch`）。日中・雨・就寝時は出さない。
- 雨宿り：遊びの小石（`IslandLifeExtras`）、工事中に使える別位置の仮屋根（`IslandShelter`）。増築後は小屋本体が拡幅。

### Preview 21 の追加
- 対岸「花あかりの原」：花木と苔岩、小道。日中は蝶、夜はホタル。 `IslandFarBank` と `BlockIslandMeshes`。
- 洞窟と奥の森：掘削後の通り穴、帰り道の岩門、森の花。 `IslandCave`（C++生成）と `IslandPortal`。
- 山と河口：山の湧き口と滝、水面の連結。 `IslandRiver` と `BlockIslandMeshes`。

### Preview 29の装飾
干潮の磯の岩、橋の先の草と小鳥、雨上がりの山道の反射を追加。いずれも航行・通行の条件は変更しない。
