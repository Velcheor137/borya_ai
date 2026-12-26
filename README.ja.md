[English](README.md) | [Русский](README.ru.md) | [Français](README.fr.md) | [Português](README.pt.md) | [Deutsch](README.de.md) | [中文](README.zh.md) | **日本語**

# borya_ai

[![CI](https://github.com/Velcheor137/borya_ai/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Velcheor137/borya_ai/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/Velcheor137/borya_ai?color=2b74b8)](https://github.com/Velcheor137/borya_ai/releases/latest)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.11%20Fabric-52A535)](#install)
[![License](https://img.shields.io/badge/ライセンス-非営利-8A2BE2)](LICENSE)

**ボリャ**は、Minecraft で君のそばに暮らす友だちです。普通のチャットでロシア語で話しかけると、理解して、答えて、動きます。
木を切り、掘り、建て、作り、戦い、釣りをして、起きたことを覚えています。

これは MOD「Borya」の独立したフォークです。主な対象は **Fabric 1.21.11** で、チャットと新しい能力はここにしかありません。
ほかのバージョン向けの公開は休止中です。これらの機能を含まない最後のファイルは 1.6.1 にあります。詳しい説明は [English](README.md) へ。

## インストール
<a name="install"></a>

1. Minecraft 1.21.11 用の Fabric Loader 0.18.1 以降と [Fabric API](https://modrinth.com/mod/fabric-api) を入れます。Java 21 が必要です。
2. [最新リリース](https://github.com/Velcheor137/borya_ai/releases/latest)の `borya_ai-<バージョン>-1.21.11-fabric.jar` を `mods` に入れ、古い `mcfriend-….jar` は消します。
3. 新しいワールドを作ると、ボリャがそばに現れます。古いワールドでは `/summon mcfriend:borya` で呼べます。

## チャットを有効にする

チャットはシングルプレイと、友達に公開したワールドで使えます。最初はオフです。DeepSeek、OpenAI、OpenRouter などの自分のキーが必要です。Ollama と LM Studio は
自分のパソコンで動くので、キーは要りません。MOD の設定で AI の項目を入力し、ボリャとのチャットをオンにして接続を確認します。

ボリャへのメッセージと、周りの様子の説明がプロバイダーに送られます。ボリャの目から見た画像は、許可したときだけ送られます。
キーは `config/mcfriend.json` に平文で保存されるので、このファイルは人に渡さないでください。

## できること

- 家のチェストの材料を使い、原料から物を作る
- 言葉や巻き尺で示した場所を掘る、建てる、同じ家をもう一軒建てる、元に戻す
- 場所を覚える、戦う前の約束を守る、一緒に釣りをする、賭けをする
- 近くでブロックを掘ってくる、動物を探す、頼まれたら狩りをする
- できない理由と、上げるべきスキルを教える
- クリップボード（板材・羽根・紙）で選んだエンチャント本を、司書が売るまで粘る
- チェストに札を付ける、あずまやを建てて夕食に呼ぶ、ミツバチの世話をする、クリーパーの穴をふさぐ
- 誘われたとき「一人で行って」と答えると、一人で鉱山へ行ったり、夜の訓練に出かけたりする
- 自分から：君が死んだら持ち物を集める、家を見回る、その日のことを話す、贈り物をする、自分の農場を育てる、釣りに行く

大きな作業や元に戻せないことの前には、「да」（はい）を待ちます。

## キー

`R`：命令ホイール。`H` または素手で右クリック：ボリャのウィンドウ。`K`：スキル。`F9`：家の範囲。

## ビルド

JDK 21 が必要です。

```bash
cd versions/1.21.11/fabric
./gradlew build
./gradlew runGameTest
./gradlew runClient
```

| Minecraft | ローダー | フォルダー |
|---|---|---|
| **1.21.11** | Fabric | `versions/1.21.11/fabric/` |
| 1.21.1 | Fabric, Forge, NeoForge | `loaders/` |
| 1.20.1 | Forge, NeoForge | `versions/forge-1.20.1/forge/` |
| 1.16.5 | Fabric, Forge | `versions/1.16.5/` |

## 作者とライセンス

ボリャを作ったのは **DoNila** です（[MOD のチャンネル](https://t.me/mcfriend_borya)）。権利は作者にあります。[LICENSE](LICENSE) を見てください。
拡張と移植は、**この MOD でお金を稼がない**という条件で許可されています（[根拠](docs/AUTHOR_PERMISSION.md)）。
このフォークは次の人たちの仕事の上にあります：[norwenkenji](https://github.com/norwenkenji/mcfriend), [Kenshelent](https://github.com/Kenshelent/mcfriend), [Sollarix Software](https://github.com/Sollarix-Software/mcfriend-advanced), [Serj-Kir](https://github.com/Serj-Kir/mcfriend-remake)。
