[English](README.md) | [Русский](README.ru.md) | [Français](README.fr.md) | [Português](README.pt.md) | [Deutsch](README.de.md) | **中文** | [日本語](README.ja.md)

# borya_ai

[![CI](https://github.com/Velcheor137/borya_ai/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Velcheor137/borya_ai/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/Velcheor137/borya_ai?color=2b74b8)](https://github.com/Velcheor137/borya_ai/releases/latest)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.11%20Fabric-52A535)](#install)
[![License](https://img.shields.io/badge/许可-非商业-8A2BE2)](LICENSE)

**鲍里亚**是在 Minecraft 里陪你生活的朋友。你可以在普通聊天栏里用俄语和他说话：他听得懂，会回答，也会动手。砍树、挖掘、
建造、合成、战斗、钓鱼，还记得发生过的事。

这是模组“Borya”的独立分支，主要目标是 **Fabric 1.21.11**：聊天和新能力只在这个版本里有。其他 Minecraft 版本暂停发布，
最后一批（不含这些功能）在 1.6.1 里。完整说明见 [English](README.md)。

## 安装
<a name="install"></a>

1. 为 Minecraft 1.21.11 安装 Fabric Loader 0.18.1 或更新版本和 [Fabric API](https://modrinth.com/mod/fabric-api)，需要 Java 21。
2. 从[最新版本](https://github.com/Velcheor137/borya_ai/releases/latest)下载 `borya_ai-<版本>-1.21.11-fabric.jar` 放进 `mods`，并删除旧的 `mcfriend-….jar`。
3. 新建一个世界，鲍里亚会出现在你身边。旧世界里可以用 `/summon mcfriend:borya`。

## 打开聊天

聊天可在单人游戏和你向朋友开放的世界中使用，默认关闭。需要你自己的 DeepSeek、OpenAI、OpenRouter 或其他兼容服务的密钥；Ollama 和 LM Studio
在你的电脑上运行，不需要密钥。先在模组设置里填好 AI 一项，再打开与鲍里亚的聊天并检查连接。

你对鲍里亚说的话和他周围环境的描述会发送给服务商；他眼中的画面只有在你允许后才会发送。密钥以明文保存在
`config/mcfriend.json`，不要把这个文件发给别人。

## 他会做什么

- 用家里箱子中的材料，从原料开始合成物品；
- 按你说的或用卷尺标出的区域挖掘和建造，照样再建一座房子，把一切恢复原样；
- 记住地点，遵守战斗前的约定，和你一起钓鱼、打赌；
- 在附近挖方块带给你，寻找动物，按你的请求打猎；
- 说明为什么做不到，该升哪个技能；
- 用写字板（木板、羽毛、纸）选好附魔书，他会守着图书管理员直到刷出来；
- 给箱子贴标签，搭凉亭并叫你吃晚饭，照看蜜蜂，补好苦力怕炸出的洞；
- 他邀你下矿或夜里打怪时，回答“你自己去吧”，他就一个人去；
- 主动做的事：你死后收回你的东西，巡视房子，讲讲这一天，送礼物，经营自己的农场，去钓鱼。

做大工程和无法撤销的事之前，他会等你说“да”（好）。

## 按键

`R`：命令轮盘。`H` 或空手右键点他：鲍里亚的窗口。`K`：技能。`F9`：家的边界。

## 构建

需要 JDK 21。

```bash
cd versions/1.21.11/fabric
./gradlew build
./gradlew runGameTest
./gradlew runClient
```

| Minecraft | 加载器 | 目录 |
|---|---|---|
| **1.21.11** | Fabric | `versions/1.21.11/fabric/` |
| 1.21.1 | Fabric, Forge, NeoForge | `loaders/` |
| 1.20.1 | Forge, NeoForge | `versions/forge-1.20.1/forge/` |
| 1.16.5 | Fabric, Forge | `versions/1.16.5/` |

## 作者与许可

鲍里亚由 **DoNila** 创作（[模组频道](https://t.me/mcfriend_borya)），权利归作者所有，见 [LICENSE](LICENSE)。作者允许扩展和移植本模组，
唯一条件是**不得用它赚钱**（[依据](docs/AUTHOR_PERMISSION.md)）。
本分支建立在这些人的工作之上：[norwenkenji](https://github.com/norwenkenji/mcfriend), [Kenshelent](https://github.com/Kenshelent/mcfriend), [Sollarix Software](https://github.com/Sollarix-Software/mcfriend-advanced), [Serj-Kir](https://github.com/Serj-Kir/mcfriend-remake)。
