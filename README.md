**English** | [Русский](README.ru.md) | [Français](README.fr.md) | [Português](README.pt.md) | [Deutsch](README.de.md) | [中文](README.zh.md) | [日本語](README.ja.md)

# mcfriend-advanced

[![CI](https://img.shields.io/github/actions/workflow/status/Sollarix-Software/mcfriend-advanced/ci.yml?branch=main&style=for-the-badge&logo=githubactions&logoColor=white&label=CI)](https://github.com/Sollarix-Software/mcfriend-advanced/actions/workflows/ci.yml)
[![CodeQL](https://img.shields.io/github/actions/workflow/status/Sollarix-Software/mcfriend-advanced/codeql.yml?branch=main&style=for-the-badge&logo=github&logoColor=white&label=CodeQL)](https://github.com/Sollarix-Software/mcfriend-advanced/actions/workflows/codeql.yml)
[![Version](https://img.shields.io/github/v/tag/Sollarix-Software/mcfriend-advanced?sort=semver&style=for-the-badge&logo=github&logoColor=white&label=Version&color=2b74b8)](https://github.com/Sollarix-Software/mcfriend-advanced/tags)
[![Issues](https://img.shields.io/github/issues/Sollarix-Software/mcfriend-advanced?style=for-the-badge&logo=github&logoColor=white&label=Issues)](https://github.com/Sollarix-Software/mcfriend-advanced/issues)
[![Stars](https://img.shields.io/github/stars/Sollarix-Software/mcfriend-advanced?style=for-the-badge&logo=github&logoColor=white&label=Stars&color=E3B341)](https://github.com/Sollarix-Software/mcfriend-advanced/stargazers)

[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1%20%7C%201.20.1%20%7C%201.16.5-52A535?style=for-the-badge&logo=minecraft&logoColor=white)](#build-targets)
[![Loaders](https://img.shields.io/badge/Loaders-Fabric%20%7C%20Forge%20%7C%20NeoForge-E0A575?style=for-the-badge)](#build-targets)
[![Telegram](https://img.shields.io/badge/Telegram-%40sollarixsoftware-26A5E4?style=for-the-badge&logo=telegram&logoColor=white)](https://t.me/sollarixsoftware)
[![License](https://img.shields.io/badge/License-Non--commercial-8A2BE2?style=for-the-badge)](LICENSE)
[![Modrinth](https://img.shields.io/modrinth/dt/xRYHBcAy?style=for-the-badge&logo=modrinth&logoColor=white&color=00AF5C&label=Modrinth)](https://modrinth.com/project/xRYHBcAy)
[![CurseForge](https://img.shields.io/badge/CurseForge-mcfriend--advanced-F16436?style=for-the-badge&logo=curseforge&logoColor=white)](https://www.curseforge.com/minecraft/mc-mods/mcfriend-advanced)

**mcfriend-advanced** is a continuation of the **“Borya”** (mcfriend) mod for Minecraft by the
[Sollarix Software](https://github.com/Sollarix-Software) team. One shared mod codebase with thin wrappers
for Fabric, Forge and NeoForge on 1.21.1, plus branches for 1.20.1 and 1.16.5.

The project is non-commercial: by the author's condition, the mod is not monetized.

## Where the project comes from

- The original “Borya” mod was created by **DoNila** (the mod's channel is [t.me/mcfriend_borya](https://t.me/mcfriend_borya)).
- The port to a shared codebase and multiple loaders is [norwenkenji/mcfriend](https://github.com/norwenkenji/mcfriend).
- QoL, base and interface improvements are in [Kenshelent/mcfriend](https://github.com/Kenshelent/mcfriend).
- mcfriend-advanced continues this line: history, authorship and all credits are preserved.

## What it has on top of norwenkenji's port

These changes came from the Kenshelent fork:

- **Built-in `borya-glow`:** a passive locator pointer, an active search that highlights Borya,
  and a settings screen right in the mod, no separate addon needed.
- **Smart base system (Home / Temporary place / Old homes):**
  - Borya recognizes an open **temporary place** on his own (crafting table + chest/barrel/bed), closes it
    when it is torn down, and tells a camp from a move.
  - An archive of **old homes**: the auto-detector does not drag Borya back to an abandoned base, and when
    a new home with walls is settled in, Borya asks about moving on his own.
  - You can assign a base by hand: `R` → **Home… → “This is our home”** (at least a crafting table is
    required; without walls he grumbles but accepts). The zone adapts to chests, barrels and beds.
  - Support for **barrels** for storing loot.
  - **`F9`** — 3D display of the zones: green is home, orange is a temporary place, red is an old home.
- **A single radial menu on `R`:** a 3D model of Borya in the center (a click opens the `H` window),
  a **“Skills”** button with a `(+N)` counter, items grouped into folders **“Actions…”**
  (with **“Tracking…”** inside), **“Tasks…”**, **“Home…”**. The hanging question
  *“Give it / Let it lie”* about firewood is gone.
- **Reviving Borya in survival:** right-click the fallen Borya or `R` → **“Revive”** —
  takes 1 heart from the player and raises Borya with 2 hearts and 20% saturation.
- **Less skill spam:** instead of a permanent label, Borya himself mentions a new point
  and rarely (once every 6–10 minutes) reminds you if it is unspent.
- **`H` preview fix:** no shaking of the model and head (including with `EntityCulling`),
  the blue channel of the sky color is fixed.

### Chat with Borya (Fabric 1.21.11 only)

In single player you can talk to Borya in the ordinary chat, in Russian: ask him to follow you, to chop twenty logs, to
remember that you like oak. You need your own key from a model provider such as DeepSeek. The chat is off by default.

1. Mod settings → **“AI”**: DeepSeek provider, the key, “Requests” on.
2. Mod settings → **“Chat with Borya”**: turn the chat on and press “Check connection”.

Your messages to Borya and a description of what he sees around him go to the provider. A separate switch, “Borya may
look”, lets him sometimes send a picture from his eyes. The key is stored as plain text in `config/mcfriend.json`. His
character can be replaced with your own `config/mcfriend/prompts/borya-system.ru.txt`.

In this version Borya's lines are written in the chat, there are no bubbles over his head. If he has started digging or
chopping on his own, say “Боря, перестань”: he will not take up work of his own until the next day.

More things to ask for. “Here” and “there” mean the place you look at:

- “руби вот тут и подбери саженцы”, “сруби вон то дерево”: he chops only at the place shown;
- “сходи подбери саженцы”, “держи”, “дай десять палок”, “убери в сундук”, “посади тут саженцы”;
- “накопай железа”, “принеси десять угля”, “сходи за алмазами”, “не ходи в шахту”;
- “иди сюда”, “жди тут”, “встань вон там”, “покажи, где овца”;
- “напомни через десять минут про печку”, “кинь кубик”, “давай в камень-ножницы-бумагу”, “помаши”, “станцуй”.

He knows every skill of the mod and says what to raise and why he cannot do something. More of what he understands:

- “сделай железный нагрудник”, “сделай 16 факелов”: he counts the way from the raw materials, takes them from the chests at
  home, smelts and crafts; if something is missing he says what and how much;
- “выкопай тут 5 на 5 на 3”, “поставь стену 10 на 4 из булыжника”: he shows the frame, tells the estimate and begins after
  your “да”. “Верни как было” puts the last work back;
- “запомни этот домик”, then “построй такой же”; “смотри, как надо”: repeat a pattern three times and he goes on with it;
- “это склад”, “отведи к складу”, “отнеси камень на склад”: places with names;
- “выкопай яму, потом засыпь её”: several things in a row;
- “это твой сундук”: up to 6 chests of his own for his finds;
- “ты с луком”, “крипера не трогай”: an agreement for the fight, until the morning;
- “пойдём порыбачим”, “спорим, я больше угля накопаю”, “хочу когда-нибудь дом у озера”, “что сегодня было?”.

On his own he gathers your things after your death, looks over the house once a day, tells about the day by the fire, notes
the villages and lakes he passes, leaves a sign when he goes out, makes small presents and asks before he touches anything
of yours. He asks for a “да” before spending skill points, diamonds and other things that cannot be put back. The key, the
address and the model cannot be changed from the chat.

“Боря, стоп” ends the order. Buttons appear under his lines: “Stop”, “Show me where” and the answers to his questions.

### Borya's window (key `H`, Fabric 1.21.11 only)

A right click on Borya with an empty hand opens it too. Tabs on the left: what he is doing, orders, things, memory, speech
history, skills and the wardrobe. The button with a sheet of paper saves a report on his last 10 minutes, without the key and the
chat. The place for chopping and gathering can be shown in the world: the wheel changes the
radius, the left button chooses. The window needs neither the chat nor a key. When an order is finished, one line with
a golden bar comes to the chat: what is done and how much. The chat settings turn that off.

### Tape measure (Fabric 1.21.11 only)

The tape measure marks a place for Borya to dig out or to fill. The 2×2 recipe is two planks and two iron ingots,
crosswise. A right click with the tape in hand opens its window.

1. “Mark” hides the window. The left button sets the first and the second corner, `PgUp` and `PgDn` move the top and the
   bottom, the arrows move the sides, `Shift` with them makes the box smaller, `Backspace` removes a part. Up to 12 boxes
   make any shape together. The right button brings the window back.
2. “Dig out” or “Fill”. To fill, put a block from your inventory in the slot: it is a sample and stays with you.
   “Replace” changes the blocks of the area for the chosen one. “Sample” remembers a finished house, up to 8,192 blocks:
   then look at a new place and say “Боря, построй такой же”.
3. “Give to Borya” hands him the work. A side is up to 48 blocks, 32,768 blocks in all. A new area waits in the queue.
4. The window shows how much is done, what he is busy with and his tools. Pause and cancel are there too.

The area waits until Borya is free: sleep, food and other orders go first. He works by day.

**Digging** goes from the top down: he leaves himself stairs in a deep pit and removes them at the end. Stone needs a
pickaxe and the mining skill: he takes a pickaxe at home, makes one or asks for it. He leaves alone blocks with things
inside and those beside water or lava. He cannot reach a place without an open top. For a shaft one block wide say “выкопай колодец
глубиной 20”: he goes down and up by a ladder.

**Filling** goes from the bottom up with one kind of block. Whole cubes will do, sand and gravel will not. What stands
there already stays; grass, flowers, torches and water give way. He goes down into a deep pit by steps of the same blocks.
Beside a tall figure he puts up temporary stairs and takes them away later. When the blocks run out he asks for more.

**A chest or a barrel** within 5 blocks of the edge of the area is his store. He takes a pickaxe, a shovel, an axe and
building blocks from it and puts what he has dug there. One stack of stone and one of dirt he keeps for himself.

### Wardrobe (Fabric 1.21.11 only)

Mod settings → **“Appearance”** → **“Borya's wardrobe”**: coat, clothes, hat and their colours, with Borya shown beside
them. Put your own skins (64×64 PNG, the same as for a player, slim arms fit best) in `config/mcfriend/skins`. The outfit
is seen only on your computer.

## Languages

The interface and Borya's lines follow the player's language: Russian (`ru_*`) gets Russian, English
(`en_us`, `en_gb` and other `en_*`) gets English. The code is ready for other languages: a translation is looked up by the language code
(`fr_fr` → `fr`, `pt_br` → `pt`…), and whatever it lacks is shown in English, then in Russian.
On a server and in network play every player has their own language: the same Borya talks to each player in their own language.
Details and how to add texts are in [`docs/CONTRIBUTING.md`](docs/CONTRIBUTING.md#5-тексты-и-перевод) (in Russian).
The English translation was made by **Serj-Kir** in [mcfriend-remake](https://github.com/Serj-Kir/mcfriend-remake).
English is available on all builds: 1.21.1, 1.20.1 and 1.16.5.

## How the repository is organized

**One shared mod codebase, many loader wrappers.** Borya's logic (mind, memory, skills,
building, window, camera) lives in `common/` and does not know which loader it was launched on.
Only a thin layer in `loaders/` knows the loader; it implements six platform interfaces.

The one-line rule: **`common/` contains no `net.fabricmc`, no `net.minecraftforge`
and no `net.neoforged`**. This is checked by the `checkCommonPurity` task in every build:
a violation fails the build.

### Build targets

| Target | MC | Loader | Folder | Java |
|---|---|---|---|---|
| `common` | 1.21.1 | — (neutral code) | `common/` | 21 |
| Fabric 1.21.11 | 1.21.11 | Fabric Loader 0.18.4, API 0.141.7 | `versions/1.21.11/fabric/` | 21 |
| Fabric 1.21.1 | 1.21.1 | Fabric Loader 0.16.14, API 0.116.15 | `loaders/fabric-1.21.1/` | 21 |
| Forge 1.21.1 | 1.21.1 | Forge 52.1.20 | `loaders/forge-1.21.1/` | 21 |
| NeoForge 1.21.1 | 1.21.1 | NeoForge 21.1.209 | `loaders/neoforge-1.21.1/` | 21 |
| Forge 1.20.1 | 1.20.1 | Forge 47.4.28 | `versions/forge-1.20.1/forge/` | 17 |
| NeoForge 1.20.1 | 1.20.1 | NeoForge 47.1.106 | `versions/forge-1.20.1/forge/` (`-Ploader=neoforge`) | 17 |
| Fabric 1.16.5 | 1.16.5 | Fabric Loader 0.16.9, API 0.42.0+1.16 | `versions/1.16.5/fabric/` | 21 |
| Forge 1.16.5 | 1.16.5 | Forge 36.2.39 | `versions/1.16.5/forge/` | 8 |

1.20.1 has **its own copy** of the shared code (`versions/forge-1.20.1/common/`): the 1.20.1 and 1.21.1 APIs
differ too much for one folder. The differences are described
in [`versions/forge-1.20.1/DELTA.md`](versions/forge-1.20.1/DELTA.md).

1.16.5 also has its own copy (`versions/1.16.5/common/`) for two loaders: Fabric is built with
`gradlew build` on JDK 21, Forge with the `versions/1.16.5/build.ps1` pipeline (transpile to Java 8,
yarn→MCP remap, `reobfJar`). Details are in [`versions/1.16.5/DELTA.md`](versions/1.16.5/DELTA.md).

The lines (`lines/`, translations `lines_<code>/`) and translations (`lang/`) are shared by all versions and live only in the root
`common/src/main/resources`: the 1.20.1 and 1.16.5 builds pick them up on their own. If a version needs its own
variant of a file, it is placed at the same path in `versions/*/common/src/main/resources` and overrides the shared one.

### Structure

```
common/                        shared mod code for 1.21.1
  src/main/java/net/donila/friend/
    platform/                  SPI: Platform, Registry, Network, Events, Client, ClientOnly
    entity/ mind/ skills/ task/ home/ place/ talk/ diary/ ...
    client/                    window, camera, sprites, client mixins
  src/main/resources/          assets, mcfriend.mixins.json, mcfriend.client.mixins.json

loaders/
  fabric-1.21.1/               entry point, tweaks, network, events, registry
  forge-1.21.1/                official Mojang names, no reobf
  neoforge-1.21.1/             mixins are declared in neoforge.mods.toml

versions/
  forge-1.20.1/                common/ + forge/ + probe/ (looking for incompatibilities with the 1.20.1 API)
  1.16.5/                      common/ + fabric/ + forge/

docs/                          architecture, contributing, review, the author's permission
tools/                         build-all.ps1, review.ps1
.github/                       CODEOWNERS, PR template, CI
```

## Building

You need JDK 21 (for 1.20.1 Gradle fetches 17 itself via a toolchain).

Linux / macOS:

```bash
cd loaders/fabric-1.21.1
./gradlew build
```

Windows (PowerShell):

```powershell
$env:JAVA_HOME = '<path>\jdk-21'
cd loaders/neoforge-1.21.1
cmd /c "gradlew.bat build --console=plain"
```

To build the four default Gradle targets at once and get a table of jars and SHA-256 sums:
`.\tools\build-all.ps1`. NeoForge 1.20.1 and Fabric 1.16.5 are also Gradle targets, but are not
included in the script's default list; Forge 1.16.5 is built separately by
`.\versions\1.16.5\build.ps1 -Targets forge`.

Running in game (dev):

```powershell
cd loaders/fabric-1.21.1 ;  cmd /c "gradlew.bat runClient"
cd loaders/forge-1.21.1 ;   cmd /c "gradlew.bat runClient"
cd loaders/neoforge-1.21.1; cmd /c "gradlew.bat runClient"
cd versions/forge-1.20.1/forge; cmd /c "gradlew.bat runServer"
```

Do not build the project while `runClient` is open: `build` cleans `build/classes`, and the running
client crashes with `NoClassDefFoundError`. This is the most common false “breakage” here.

Ready-made files, checksums and the test matrix are in [`docs/RELEASES.md`](docs/RELEASES.md).

## Contributing

`main` is protected. The process is the same for everyone:

1. A branch from `main`: `feature/<what>`, `port/<loader>-<mc>`, `fix/<what>`.
2. Atomic commits: one reason, one commit.
3. A pull request from the template; CI builds the targets.
4. Review by Sollarix Software maintainers; without an explicit “approved” there is no merge.
5. Squash merge, the branch is deleted.

Details are in [`docs/CONTRIBUTING.md`](docs/CONTRIBUTING.md) and [`docs/REVIEW.md`](docs/REVIEW.md).
A port to a new loader or version lives in `loaders/` or `versions/`, and the shared code
is not touched without need.

Bugs and suggestions go to [Issues](https://github.com/Sollarix-Software/mcfriend-advanced/issues).
How to cut a release and maintain the repository — [`docs/MAINTAINING.md`](docs/MAINTAINING.md).

## Authors and license

The author of the mod is **DoNila** (`net.donila.friend`); `LICENSE` in the root records his rights.

In a public statement the author **allowed the community to extend and port the mod** —
“do whatever you want with Borya” — on the single condition: **do not monetize it**.
The basis, quotes and limits are in [`docs/AUTHOR_PERMISSION.md`](docs/AUTHOR_PERMISSION.md),
the screenshot is [`docs/author-permission.png`](docs/author-permission.png).

That is why there will be no paid access to builds, no selling of the mod and no ads inside the builds.

The port and shared code are by norwenkenji and contributors; QoL improvements by Kenshelent;
further development by [Sollarix Software](https://github.com/Sollarix-Software).
Every contributor's work is preserved in the git history.
