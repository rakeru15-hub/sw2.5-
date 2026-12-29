# SW2.5 統合データベース導入ガイド（sw25_database_bundle）

## 同梱ファイル
- `sw25_master.db` — 統合SQLiteマスタデータベース（schema_version=2 / asset_version=2）
- `Sw25DbModels.kt` — DB読み出し用Kotlinモデル（Race / Weapon / Armor / Magic / Monster）
- `Sw25DbHelper.kt` — 2層SQLite管理（assets読み取り専用 `sw25_master.db` ＋ 永続・拡張用 `sw25_runtime.db`）
- `CombatModels.kt` — 複数体出現・剣のかけら強化・部位別HP/MP・2mグリッド座標対応モデル（既存 `CalcModels.kt` の `StatModifier` を利用）
- `DataPackImporter.kt` — APK再ビルドなしで追加サプリ・自作データを `sw25_runtime.db` へ取り込むインポーター
- `expansion_pack_template.json` — 追加データパックJSONテンプレート

## 収録件数（検証済み）
| テーブル名 | 件数 |
| :--- | ---: |
| `action_rules` | 43 |
| `armors` | 56 |
| `arts` | 200 |
| `category_traits` | 15 |
| `combat_feats` | 140 |
| `creation_tables` | 720 |
| `data_packs` | 2 |
| `db_meta` | 4 |
| `gods` | 17 |
| `items` | 234 |
| `magics` | 626 |
| `monster_abilities` | 1503 |
| `monster_parts` | 640 |
| `monster_spoils` | 1085 |
| `monsters` | 401 |
| `mounts` | 30 |
| `races` | 21 |
| `rating_table` | 101 |
| `skills` | 102 |
| `weapon_modes` | 283 |
| `weapons` | 248 |

## GitHub Actions（`.github/workflows/build-apk.yml`）更新箇所
リポジトリ直下に上記ファイルを配置し、`mv` 行を以下に合わせてください。

```yaml
mv sw25_rating_table.json sw25_master.db app/src/main/assets/

mv CalcModels.kt PresetStore.kt CharacterModels.kt CharacterStore.kt CharacterDatabase.kt Sw25DbModels.kt Sw25DbHelper.kt CombatModels.kt DataPackImporter.kt CharacterActivity.kt FloatingCalcService.kt MainActivity.kt RatingCalculator.kt app/src/main/java/com/example/sw25floating/
```

## 適用済み最終修正
- 2段組みPDFのテーブル紐付けズレを全ページ照合・修正（`part_count_spec` 不一致 0件）
- `キマイラ`（ML p.173）のコア部位を `獅子頭、山羊頭、竜頭(すべて)` に更新し3頭部すべてへ `is_core=1` を付与
- `ヒドラ`（ML p.114）・`ファミリア・蜘蛛`（ML p.230）・`レイルウェイカノン`（ML p.164）の列結合／列ズレを分離して全数値を復元
- `レブナント`・`ハイレブナント`・`マギレプリカ` の `※` 表記をINTEGER列 `NULL` ＋ `ext_json` へ退避（型エラー 0件）
- 戦利品のページ跨ぎ・2段組みズレ（`レイルウェイカノン` / `マテリアルディーラー` / `スカイシップ` / `ケッククパック` / `アビスミニオンズ` / `マハティガ` / `メルビズ` / `エゼルヴ` / `ケルベロス` / `サリティガーン` / `ホルグラド` / `ルンゼマーゼ` / `ラグアドログ` / `カトブレパス` / `キマイラ` / `一般人` / `匪賊の雑兵` / `匪賊の弓兵`）を補正
- 2段組みで抜けていた `幻獣`・`妖精`・`魔神`・`人族`・`ゴーレム`・`コロッサス:ポーン` の特殊能力を補完
- `魔神召喚表`（ML p.33 全37件）を `creation_tables`（`table_group='demon_summon'`）、分類共通能力15件を `category_traits` に格納
