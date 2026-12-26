[English](README.md) | [Русский](README.ru.md) | **Français** | [Português](README.pt.md) | [Deutsch](README.de.md) | [中文](README.zh.md) | [日本語](README.ja.md)

# borya_ai

[![CI](https://github.com/Velcheor137/borya_ai/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Velcheor137/borya_ai/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/Velcheor137/borya_ai?color=2b74b8)](https://github.com/Velcheor137/borya_ai/releases/latest)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.11%20Fabric-52A535)](#install)
[![License](https://img.shields.io/badge/licence-non--commerciale-8A2BE2)](LICENSE)

**Borya** est un ami qui vit à tes côtés dans Minecraft. On lui parle en russe dans le tchat ordinaire : il comprend, répond et
agit. Il coupe du bois, creuse, construit, fabrique, se bat, pêche et se souvient de ce qui s'est passé.

C'est un fork indépendant du mod « Borya ». Sa cible principale est **Fabric 1.21.11** : le tchat et les nouveautés n'existent
que là. Les versions pour les autres Minecraft sont en pause ; les dernières, sans ces fonctions, se trouvent dans la 1.6.1. Guide complet : [English](README.md).

## Installation
<a name="install"></a>

1. Installe Fabric Loader 0.18.1 ou plus récent et [Fabric API](https://modrinth.com/mod/fabric-api) pour Minecraft 1.21.11, avec Java 21.
2. Mets `borya_ai-<version>-1.21.11-fabric.jar` de la [dernière version](https://github.com/Velcheor137/borya_ai/releases/latest) dans `mods` et supprime l'ancien `mcfriend-….jar`.
3. Crée un nouveau monde : Borya apparaît près de toi. Dans un ancien monde, tape `/summon mcfriend:borya`.

## Activer le tchat

Le tchat marche en solo et dans un monde que tu as ouvert à tes amis ; il est désactivé par défaut. Il faut ta propre clé DeepSeek, OpenAI, OpenRouter ou d'un service
compatible ; Ollama et LM Studio tournent sur ton ordinateur, sans clé. Dans les réglages du mod, remplis « IA », puis active
« Tchat avec Borya » et vérifie la connexion.

Tes messages à Borya et la description de ce qui l'entoure partent chez le fournisseur, et une image de ses yeux seulement si tu
l'autorises. La clé est stockée en clair dans `config/mcfriend.json` : ne partage pas ce fichier.

## Ce qu'il sait faire

- fabriquer un objet à partir des matières premières, avec les coffres de la maison ;
- creuser et bâtir une zone donnée en mots ou au mètre ruban, copier une maison, tout remettre comme avant ;
- retenir des lieux, suivre un accord avant le combat, pêcher avec toi, faire des paris ;
- rapporter des blocs des environs, chercher des animaux et chasser à ta demande ;
- dire pourquoi il refuse et quelle compétence améliorer ;
- obtenir chez le bibliothécaire le livre enchanté choisi sur le bloc-notes (planches, plume, papier) ;
- étiqueter les coffres, bâtir une tonnelle et appeler au dîner, s'occuper des abeilles, reboucher le trou d'un creeper ;
- aller seul à la mine ou s'entraîner seul la nuit, si tu réponds « vas-y tout seul » à son invitation ;
- de lui-même : récupérer tes affaires après ta mort, inspecter la maison, raconter la journée, offrir des cadeaux, tenir sa propre ferme, aller pêcher.

Il demande un « да » (oui) avant un gros travail et avant ce qu'on ne peut pas annuler.

## Touches

`R` : roue des ordres. `H` ou clic droit à main vide : fenêtre de Borya. `K` : compétences. `F9` : limites de la maison.

## Compilation

JDK 21 requis.

```bash
cd versions/1.21.11/fabric
./gradlew build
./gradlew runGameTest
./gradlew runClient
```

| Minecraft | Chargeur | Dossier |
|---|---|---|
| **1.21.11** | Fabric | `versions/1.21.11/fabric/` |
| 1.21.1 | Fabric, Forge, NeoForge | `loaders/` |
| 1.20.1 | Forge, NeoForge | `versions/forge-1.20.1/forge/` |
| 1.16.5 | Fabric, Forge | `versions/1.16.5/` |

## Auteurs et licence

Borya a été créé par **DoNila** ([canal du mod](https://t.me/mcfriend_borya)), qui en détient les droits : voir [LICENSE](LICENSE). L'auteur a
permis d'étendre et de porter le mod à une condition : **ne pas gagner d'argent avec** ([source](docs/AUTHOR_PERMISSION.md)).
Le fork s'appuie sur le travail de [norwenkenji](https://github.com/norwenkenji/mcfriend), [Kenshelent](https://github.com/Kenshelent/mcfriend), [Sollarix Software](https://github.com/Sollarix-Software/mcfriend-advanced), [Serj-Kir](https://github.com/Serj-Kir/mcfriend-remake).
