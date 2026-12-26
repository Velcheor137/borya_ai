[English](README.md) | [Русский](README.ru.md) | [Français](README.fr.md) | [Português](README.pt.md) | **Deutsch** | [中文](README.zh.md) | [日本語](README.ja.md)

# borya_ai

[![CI](https://github.com/Velcheor137/borya_ai/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Velcheor137/borya_ai/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/Velcheor137/borya_ai?color=2b74b8)](https://github.com/Velcheor137/borya_ai/releases/latest)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.11%20Fabric-52A535)](#install)
[![License](https://img.shields.io/badge/Lizenz-nicht--kommerziell-8A2BE2)](LICENSE)

**Borja** ist ein Freund, der in Minecraft neben dir lebt. Du sprichst mit ihm auf Russisch im normalen Chat: Er versteht,
antwortet und handelt. Er fällt Bäume, gräbt, baut, stellt Dinge her, kämpft, angelt und erinnert sich an das Erlebte.

Das ist ein eigenständiger Fork der Mod „Borya“. Das Hauptziel ist **Fabric 1.21.11**: Den Chat und die neuen Fähigkeiten gibt
es nur dort. Dateien für andere Minecraft-Versionen erscheinen vorerst nicht; die letzten, ohne diese Funktionen, gibt es in 1.6.1. Ausführliche Anleitung: [English](README.md).

## Installation
<a name="install"></a>

1. Installiere Fabric Loader 0.18.1 oder neuer und die [Fabric API](https://modrinth.com/mod/fabric-api) für Minecraft 1.21.11, dazu Java 21.
2. Lege `borya_ai-<Version>-1.21.11-fabric.jar` aus der [neuesten Version](https://github.com/Velcheor137/borya_ai/releases/latest) in `mods` und lösche die alte `mcfriend-….jar`.
3. Erstelle eine neue Welt: Borja erscheint neben dir. In einer alten Welt hilft `/summon mcfriend:borya`.

## Chat einschalten

Der Chat läuft im Einzelspieler und in einer Welt, die du für Freunde geöffnet hast; anfangs ist er aus. Du brauchst einen eigenen Schlüssel von DeepSeek, OpenAI, OpenRouter oder
einem kompatiblen Dienst; Ollama und LM Studio laufen ohne Schlüssel auf deinem Rechner. Fülle in den Mod-Einstellungen „KI“ aus,
schalte dann den Chat mit Borja ein und prüfe die Verbindung.

Deine Nachrichten an Borja und eine Beschreibung seiner Umgebung gehen an den Anbieter, ein Bild aus seinen Augen nur, wenn du es
erlaubst. Der Schlüssel steht im Klartext in `config/mcfriend.json`: Gib diese Datei nicht weiter.

## Was er kann

- einen Gegenstand vom Rohstoff an herstellen, mit dem Material aus den Truhen zu Hause;
- einen Bereich ausheben oder bebauen, den du nennst oder mit dem Maßband markierst, ein Haus nachbauen, alles zurücksetzen;
- sich Orte merken, Absprachen vor dem Kampf einhalten, mit dir angeln, wetten;
- Blöcke in der Umgebung holen, Tiere suchen und auf deine Bitte jagen;
- sagen, warum er etwas ablehnt und welche Fähigkeit hilft;
- mit dem Klemmbrett (Bretter, Feder, Papier) beim Bibliothekar das gewünschte Zauberbuch erwürfeln;
- Truhen beschriften, eine Laube bauen und zum Abendessen rufen, Bienen halten, Löcher nach einem Creeper schließen;
- allein in die Mine oder nachts zum Training gehen, wenn du auf seine Einladung „geh allein“ antwortest;
- von sich aus: nach deinem Tod deine Sachen holen, nach dem Haus sehen, vom Tag erzählen, Geschenke machen, eine eigene Farm anlegen, angeln gehen.

Vor großen Arbeiten und vor allem, was sich nicht rückgängig machen lässt, wartet er auf dein „да“ (ja).

## Tasten

`R`: Befehlsrad. `H` oder Rechtsklick mit leerer Hand: Borjas Fenster. `K`: Fähigkeiten. `F9`: Grenzen des Zuhauses.

## Bauen

Benötigt wird JDK 21.

```bash
cd versions/1.21.11/fabric
./gradlew build
./gradlew runGameTest
./gradlew runClient
```

| Minecraft | Loader | Ordner |
|---|---|---|
| **1.21.11** | Fabric | `versions/1.21.11/fabric/` |
| 1.21.1 | Fabric, Forge, NeoForge | `loaders/` |
| 1.20.1 | Forge, NeoForge | `versions/forge-1.20.1/forge/` |
| 1.16.5 | Fabric, Forge | `versions/1.16.5/` |

## Autoren und Lizenz

Borja stammt von **DoNila** ([Kanal der Mod](https://t.me/mcfriend_borya)), dort liegen auch die Rechte: siehe [LICENSE](LICENSE). Die Mod darf erweitert
und portiert werden, unter einer Bedingung: **kein Geld damit verdienen** ([Quelle](docs/AUTHOR_PERMISSION.md)).
Der Fork baut auf der Arbeit von [norwenkenji](https://github.com/norwenkenji/mcfriend), [Kenshelent](https://github.com/Kenshelent/mcfriend), [Sollarix Software](https://github.com/Sollarix-Software/mcfriend-advanced), [Serj-Kir](https://github.com/Serj-Kir/mcfriend-remake) auf.
