# mcmi-project

Minecraft Paper 向けの構造ビューア 2 プラグインと、共有ライブラリ・
リソースパックを 1 つの Gradle ビルドにまとめたリポジトリです。

| モジュール | 内容 | プラグイン名 |
| --- | --- | --- |
| `common/` | 共有ライブラリ (`dev.taikin.miviewer.common`)。各 JAR に shade されます | — |
| `cif/` | CIF 結晶構造ビューア | `CifViewer` |
| `mol/` | 分子・錯体ビューア (XYZ / MOL / SDF / ORCA) | `McMolView` |

`plugins/` に置くのは `cif` と `mol` の 2 つの JAR だけです（common は
shade 済みなので単体で動きます）。

## ビルド

Java 25 と Gradle 9.8.0（wrapper 同梱）。

```bash
./gradlew build              # common + cif + mol のテストと JAR
./gradlew :cif:shadowJar     # CIF だけ
./gradlew :mol:shadowJar     # Mol だけ
./gradlew test               # 全モジュールのテスト
```

出力:

```text
cif/build/libs/mcmi-cif-<version>.jar
mol/build/libs/mcmi-mol-<version>.jar
```

`*-plain.jar` は shadow 前の JAR なのでサーバーには入れないでください。

リリースは `v*` タグで GitHub Actions が両 JAR を GitHub Release に添付します。

## リソースパック

各プラグイン単体のパック:

```bash
python3 cif/resourcepack/build_pack.py
python3 mol/resourcepack/build_pack.py
```

サーバーが配る共有パック（CIF + 分子を 1 つに結合）:

```bash
python3 resourcepack/build_pack.py          # build/viewers-resourcepack.zip
bash scripts/deploy-resourcepack.sh --no-build
```

### 球モデルの解像度（描画負荷）

球アイテムモデルは既定で 5x5x5 ボクセル近似（1原子あたり 54 要素 / 252 三角形）。
`SPHERE_RESOLUTION` 環境変数で 3〜16 に変更できます。数値が大きいほど滑らか
ですが、クライアントの描画負荷が上がります（9 で 828 三角形、3 で 108 三角形）。

```bash
SPHERE_RESOLUTION=7 python3 resourcepack/build_pack.py
```

解像度を変えたら共有パックを配備し直してください（SHA-1 が変わります）。

| 解像度 | 要素 | 三角形/原子 |
| --- | --- | --- |
| 3 | 18 | 108 |
| 4 | 24 | 144 |
| 5 (既定) | 54 | 252 |
| 7 | 98 | 444 |
| 9 (旧既定) | 186 | 828 |

## 配備

```bash
bash cif/scripts/deploy-main.sh            # CifViewer (PlugManX reload)
bash mol/scripts/deploy-main.sh --no-build # McMolView (server restart)
```

テスト対象は `mc` (192.168.100.13) の `mc-backend` です。

## モジュール構成

```text
settings.gradle.kts   include(":common", ":cif", ":mol")
build.gradle.kts      共通の group/version/java toolchain
common/  cif/  mol/
resourcepack/         共有パック builder
scripts/              共有パック配備
```

`common` はかつて submodule でしたが、現在は通常の Gradle プロジェクト
依存 (`implementation(project(":common"))`) です。各プラグインはこれを
shade するので、`common` を別途配布する必要はありません。
