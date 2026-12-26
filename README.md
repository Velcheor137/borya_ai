**English** | [Русский](README.ru.md) | [Français](README.fr.md) | [Português](README.pt.md) | [Deutsch](README.de.md) | [中文](README.zh.md) | [日本語](README.ja.md)

# borya_ai

[![CI](https://github.com/Velcheor137/borya_ai/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Velcheor137/borya_ai/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/Velcheor137/borya_ai?color=2b74b8)](https://github.com/Velcheor137/borya_ai/releases/latest)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.11%20Fabric-52A535)](#install)
[![License](https://img.shields.io/badge/license-non--commercial-8A2BE2)](LICENSE)

**Borya** is a friend who lives beside you in Minecraft. You talk to him in the ordinary chat, in Russian; he understands,
answers and acts: chops, digs, builds, crafts, fights, fishes and remembers what has happened.

This is an independent fork of the “Borya” mod. Its main target is **Fabric 1.21.11**: the chat, the tape measure, the wardrobe
and the new skills exist only there. Builds for other versions are paused until the mod is finished here; the last ones, without these features, are in 1.6.1.

> The model chooses, the mod checks and acts. Recipes, numbers and reasons for a refusal come from the game, not from the model.

## Install
<a name="install"></a>

1. Install Fabric Loader 0.18.1 or newer and [Fabric API](https://modrinth.com/mod/fabric-api) for Minecraft 1.21.11. Java 21 is required.
2. Download `borya_ai-<version>-1.21.11-fabric.jar` from the [latest release](https://github.com/Velcheor137/borya_ai/releases/latest) and put it into `mods`.
   When updating from an older version, delete the previous `mcfriend-….jar`, otherwise the mod is there twice.
3. Create a new world: Borya appears beside you. In an old world call him with `/summon mcfriend:borya`.

## Turn on the chat

The chat works in single player and in a world you opened to friends. It is off by default. You need your own key from DeepSeek, OpenAI, OpenRouter or another
compatible service. With Ollama and LM Studio the model runs on your computer and needs no key.

1. Mod settings → **“AI”**: the provider, the key, “Requests” on.
2. Mod settings → **“Chat with Borya”**: turn the chat on and press “Check connection”.
3. Write in the game: “Боря, привет”.

Without the chat Borya still lives his life: he obeys the wheel `R` and the window `H` and speaks in ready-made lines.

**What goes to the provider:** your messages to Borya and a description of what is around him, and also your health, hunger, armour
and the next goal in the game. A picture from his eyes is sent only if you turn on “Borya may look”. The key is stored as plain text in `config/mcfriend.json`, so do not share that file.
The key, the address and the model cannot be changed from the chat.

## With friends

Open the world to the network as usual. Everybody needs the same version of the mod, only the host needs a key.

- With friends around Borya listens to those who call him by name: “Боря, иди за мной”. He answers one after another and remembers
  who said what.
- He follows the one who called him last and brings things to the one who asked.
- A guest cannot break off another player's errand, the host can stop any.
- Skills, the home, the bed, the settings and spending precious materials on crafting are up to the host. Borya's bag is shared.
- Answers to friends are paid with your key. In the settings, “Chat with Borya” → “Friends in the chat”, you can limit them (30 an
  hour each at first) or turn them off. What friends write to Borya goes to the provider too; he tells them so at the first talk.

## What you can ask

“Тут” and “там” mean the place you look at.

| What | For example |
|---|---|
| Walk | “иди за мной” (follow me), “жди тут” (wait here), “построй мост ко мне” (build a bridge to me) |
| Gather | “сруби вон то дерево” (chop that tree), “накопай железа” (dig some iron) |
| Craft | “сделай железный нагрудник” (make an iron chestplate), “сделай 16 факелов” (16 torches), “свари три зелья скорости” (brew three potions of swiftness) |
| Dig and build | “выкопай тут 5 на 5 на 3” (dig 5 by 5 by 3 here), “выкопай колодец глубиной 20” (a shaft 20 deep) |
| Repeat | “запомни этот домик” (remember this house), “построй такой же” (build one like it), “верни как было” (put it back) |
| Places | “это склад” (this is the store), “отнеси камень на склад” (take the stone to the store) |
| Fight | “ты с луком” (you take the bow), “крипера не трогай” (leave the creeper alone) |
| Bring | “накопай стак булыжника” (dig a stack of cobblestone), “поищи овец” (look for sheep), “сходи на охоту” (go hunting) |
| Tidy up | “рассортируй сундуки дома” (sort the chests at home, in the order of the creative inventory), “убери камень в сундук” (put the stone away), “подпиши сундуки” (label the chests) |
| Household | “сделай беседку” (build a gazebo), “давай ужинать” (let's have supper), “займись пасекой” (keep the bees), “заделай дыру после крипера” (mend the creeper hole), “выбей у библиотекаря починку” (get mending from the librarian) |
| Without you | “сходи сам” (go by yourself) when he invites you to the mine or to fight at night, “потренируйся сам” (train by yourself) at night, “вылезай из лодки” (get out of the boat) |
| Together | “пойдём порыбачим” (let's fish), “спорим, я больше угля накопаю” (bet I dig more coal), “что сегодня было?” (what happened today?) |
| Other worlds | “пошли в Ад” (let's go to the Nether), “пойдёшь со мной в Край?” (will you come to the End?) |
| Learn | “что дальше?” (what is next?), “что тебе качнуть?” (which skill to raise?), “почему ты не сделал?” (why didn't you do it?) |

- **Several things in a row** work too: “выкопай яму, потом засыпь её” (dig a pit, then fill it).
- **He plans a craft from the raw materials:** takes them from the chests at home, smelts, brews and assembles. If something is
  missing, he says what and how much.
- **Big work begins after your “да” (yes):** first he shows the frame and tells the estimate.
- **He also asks before what cannot be undone:** spending skill points or diamonds, forgetting the home.
- **“Боря, стоп”** ends an order, “Боря, перестань” ends what he has started on his own.

## What he does on his own

- Gathers your things if you die and returns them when you meet.
- Does not go into the Nether and the End unless you call him. If you do, he follows you through the portal and comes back with you,
  while the home and the farm wait. If he gets into trouble and you are not near, he ends up at home with his bag.
- Knows how far you are in the game, from iron to the wither: counts what you and the chests at home have and says what the next
  goal still takes. Reminds you himself at most once a day; the behaviour settings turn it off.
- Looks over the house once a day and points out one thing: a dark corner, a ripe crop, a full chest, a hole in the fence.
- Tells about the day by the fire in the evening.
- Asks for a place for a table by the home and builds a gazebo, or the table alone where it is cramped. In the evening he cooks from
  what the chests hold, calls you and asks how you like it. What you like comes more often, though not every day.
- Remembers what stood by the home before a creeper blew it up and offers to close the hole with the same blocks.
- Labels the chests: ores, food, wood. His own without asking, the others with your leave; the text changes with the contents. A click on
  the sign opens the chest. Your own signs stay as they are.
- Looks after the hives by the home: a campfire below, flowers around, honeycombs or honey. Makes new hives out of the combs.
- Remembers the villages, lakes and caves he has passed.
- Looks closely at villagers and remembers who sells and buys what. If somebody near takes his harvest, he offers to sell it: only as
  much as does not raise the price, and the emeralds are yours. Your own discounts count. You can also ask: “продай урожай” (sell the
  harvest), “купи книгу на починку” (buy a mending book).
- Warns of a raid: sees the bad omen, tells the wave, the side it comes from and how many there are.
- Leaves a note on a sign when he goes out alone.
- Asks for a place for his own farm: water under a trapdoor in the middle, beds, a fence with a gate. Looks for seeds and makes
  it bigger little by little.
  When everything is sown and there is nowhere to grow, he shows a place nearby and asks for one more section, up to six in all.
  He decorates what is ready: a path, flowers, a scarecrow, lanterns at the gate if you gave him some, or torches. More torches along the fence light the beds. What you take away stays away.
  While he has a farm he leaves the beds around alone unless you ask him.
  Spare seeds go through a composter into bone meal, the spare harvest into a chest by the gate. You can also give him the place yourself: the tape measure, the “Farm” tab.
- Goes fishing when there is nothing to do. He makes the rod himself or asks for one.
- Keeps his finds in his own chest: look at a chest and say “это твой сундук”. Food, blocks and tools you put there he takes for
  himself.
- Makes presents, befriends your cat or dog, decorates the corner by his bed.
- His nature changes slowly with what you live through together.

He does not touch your things without a “да”.

## Keys

| Key | What it does |
|---|---|
| `R` | The wheel of orders |
| `H` or a right click on Borya with an empty hand | The window: work, orders, things, memory, wardrobe |
| `Shift` and a right click on Borya | The thing in your hand is for him; with an empty hand, “follow me” or “wait here” |
| `K` | Skills |
| `F9` | Borders of the home, temporary places and old homes |

A right click raises a fallen Borya for one of your hearts. The button with a sheet of paper in the window saves a report on
his last 10 minutes, without the key and the chat: attach it if something goes wrong.

## Tape measure

Exact marking of an area. The 2×2 recipe is two planks and two iron ingots, crosswise. A right click opens the window.

1. **“Mark”**: the left button sets two corners. `PgUp` and `PgDn` move the top and the bottom, the arrows move the sides,
   `Shift` reverses them. `Backspace` removes a part. Up to 12 boxes make any shape together.
2. **Mode**: “Dig out”, “Fill”, “Replace” the blocks with the chosen one, or “Sample” to remember a finished house.
3. **“Give to Borya”**: a side is up to 48 blocks, 32,768 blocks in all. Further areas wait in a queue.

The **“Farm”** tab: mark even ground of at least 7×7 (11×11 is best) and press “Give for the farm”. Old beds are no obstacle, and
Borya lights up whatever is in the way. It also shows what he is doing, what is missing and what grows; the farm can be paused or given up.
To make the farm wider, mark a place right beside it or a big area with the farm in it and press “Make the farm wider”: Borya moves the
fence, and the old beds stay. A place 4 to 32 blocks away becomes a section of its own.

- A chest or a barrel within 5 blocks of the area is his store: he takes tools and blocks from it and puts what he digs there.
  Without one he takes it home (up to 96 blocks away), and makes a chest himself when there is no room.
- Stone needs a pickaxe and the mining skill. He leaves alone blocks with things inside and those beside water or lava.
- He builds with whole cubes; sand and gravel will not do.
- He works by day. Sleep, food and other orders go first.

## Clipboard

A board with a sheet of paper: planks, a feather and paper in any order. It helps to get the enchanted book you want from a librarian.

1. Put a lectern right beside a jobless villager and better fence them in. Take away other job blocks (barrels, composters,
   furnaces): a villager takes any free one within 48 blocks.
2. Put Borya beside it and click the lectern with the clipboard. Choose the book, the level and the price: the list comes from the game,
   with how often such a book turns up. The highest price is inclusive: with a limit of 30 a book for 30 emeralds will do, and for 31
   Borya goes on searching. In the chat: “выбей починку не дороже 30” (get mending for no more than 30).
3. **“Let Borya search”**: he breaks the lectern, waits until the villager forgets the job, places it again and looks at the goods. When
   he finds the book, he stops and calls you. Buy something from the villager at once, then the goods stay.

At night he waits for the morning: a sleeping villager takes no job. If the villager does not come to the lectern, Borya places it anew,
and after several failures he stops and the clipboard says why. A villager who has already traded does not change his goods.

## Wardrobe

Window `H` → the last tab: coat, clothes, hat and colours. Put your own skins (64×64 PNG, as for a player) in
`config/mcfriend/skins`. The outfit is seen only on your computer. His character can be replaced as well:
`config/mcfriend/prompts/borya-system.ru.txt`.

## Languages

The windows and ready-made lines exist in Russian, English, German, French, Portuguese, Japanese and Chinese. The live chat
is made for Russian.

## What is missing

- He has no special tactics against blazes, ghasts and the dragon. In the Nether and the End he goes with you, fights as usual and does what you ask.
- Chat on a dedicated server: it works only in a world opened from your own computer.
- Borya cannot enchant or build redstone machines, nor repair or upgrade enchanted things.
- Part of what is new in 1.5.0 and 1.6.0 has been checked by tests and in a world without a player, but not by hand in the game. The
  fishing line, the windows and the look of buildings are worth a look of your own.

Found a bug? Save a report with the button in Borya's window: it shows what he was doing and what was in his way.

## Building

You need JDK 21.

```bash
cd versions/1.21.11/fabric
./gradlew build         # build and tests, the file is in build/libs
./gradlew runGameTest   # Borya digs, builds and crafts in a real world, about four minutes
./gradlew runClient     # the game with the mod
```

| Minecraft | Loader | Folder |
|---|---|---|
| **1.21.11** | Fabric | `versions/1.21.11/fabric/` |
| 1.21.1 | Fabric, Forge, NeoForge | `loaders/` |
| 1.20.1 | Forge, NeoForge | `versions/forge-1.20.1/forge/` |
| 1.16.5 | Fabric, Forge | `versions/1.16.5/` |

`common/` holds the code for 1.21.1, the other versions have a copy of their own beside their folder. Lines and translations
shared by all are in `common/src/main/resources`. The internal mod id is still `mcfriend`: saved worlds depend on it. The code in `common` does not know the loader, every build checks that.
Forge for 1.16.5 is built separately and is not part of a release.

What differs in our version and how it was checked is in [`versions/1.21.11/DELTA.md`](versions/1.21.11/DELTA.md), the code is
described in [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) (both in Russian). GitHub Actions builds a release from a tag
`vX.Y.Z`, which must match `version.properties`.

## Authors and license

Borya was created by **DoNila** ([the mod's channel](https://t.me/mcfriend_borya)), who holds the rights, see [LICENSE](LICENSE).
The author allowed the community to extend and port the mod on one condition: **do not make money from it**. The basis is in
[`docs/AUTHOR_PERMISSION.md`](docs/AUTHOR_PERMISSION.md). So the mod is free, with no ads and no paid access.

The fork grew from the work of many people: [norwenkenji](https://github.com/norwenkenji/mcfriend) — shared code and ports,
[Kenshelent](https://github.com/Kenshelent/mcfriend) — homes and the wheel, [Sollarix Software](https://github.com/Sollarix-Software/mcfriend-advanced) —
mcfriend-advanced, from which we split off, [Serj-Kir](https://github.com/Serj-Kir/mcfriend-remake) — the English translation. Their work is kept in the git history.
