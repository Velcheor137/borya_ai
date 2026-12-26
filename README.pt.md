[English](README.md) | [Русский](README.ru.md) | [Français](README.fr.md) | **Português** | [Deutsch](README.de.md) | [中文](README.zh.md) | [日本語](README.ja.md)

# borya_ai

[![CI](https://github.com/Velcheor137/borya_ai/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Velcheor137/borya_ai/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/Velcheor137/borya_ai?color=2b74b8)](https://github.com/Velcheor137/borya_ai/releases/latest)
[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.11%20Fabric-52A535)](#install)
[![License](https://img.shields.io/badge/licença-não--comercial-8A2BE2)](LICENSE)

**Borya** é um amigo que vive ao seu lado no Minecraft. Você fala com ele em russo no chat comum: ele entende, responde e
age. Corta madeira, cava, constrói, fabrica, luta, pesca e lembra do que aconteceu.

Este é um fork independente do mod "Borya". O alvo principal é o **Fabric 1.21.11**: o chat e as novidades só existem nele. As
versões para outros Minecraft estão em pausa; as últimas, sem essas funções, estão na 1.6.1. Guia completo: [English](README.md).

## Instalação
<a name="install"></a>

1. Instale o Fabric Loader 0.18.1 ou mais novo e a [Fabric API](https://modrinth.com/mod/fabric-api) para o Minecraft 1.21.11, com Java 21.
2. Coloque `borya_ai-<versão>-1.21.11-fabric.jar` da [última versão](https://github.com/Velcheor137/borya_ai/releases/latest) em `mods` e apague o antigo `mcfriend-….jar`.
3. Crie um mundo novo: o Borya aparece ao seu lado. Em um mundo antigo, use `/summon mcfriend:borya`.

## Ligar o chat

O chat funciona no modo de um jogador e em um mundo que você abriu para amigos; vem desligado. É preciso ter sua própria chave da DeepSeek, OpenAI, OpenRouter ou de um
serviço compatível; Ollama e LM Studio rodam no seu computador, sem chave. Nas configurações do mod, preencha "IA", depois
ligue o chat com o Borya e verifique a conexão.

Suas mensagens ao Borya e a descrição do que há em volta dele vão para o provedor; uma imagem dos olhos dele, só se você
permitir. A chave fica em texto simples em `config/mcfriend.json`: não compartilhe esse arquivo.

## O que ele sabe fazer

- fabricar um item desde a matéria-prima, usando os baús de casa;
- cavar e construir uma área dita em palavras ou marcada com a trena, copiar uma casa, deixar tudo como era;
- lembrar lugares, seguir um acordo antes da luta, pescar com você, apostar;
- trazer blocos dos arredores, procurar animais e caçar a seu pedido;
- dizer por que recusou e qual habilidade melhorar;
- conseguir com o bibliotecário o livro encantado escolhido na prancheta (tábuas, pena, papel);
- etiquetar baús, construir um quiosque e chamar para o jantar, cuidar das abelhas, fechar o buraco de um creeper;
- ir sozinho à mina ou treinar sozinho à noite, se você responder “vai sozinho” ao convite dele;
- por conta própria: recolher suas coisas depois da sua morte, inspecionar a casa, contar o dia, dar presentes, cuidar da própria fazenda, ir pescar.

Ele espera um "да" (sim) antes de um trabalho grande e antes do que não dá para desfazer.

## Teclas

`R`: roda de ordens. `H` ou clique direito com a mão vazia: janela do Borya. `K`: habilidades. `F9`: limites da casa.

## Compilação

É preciso o JDK 21.

```bash
cd versions/1.21.11/fabric
./gradlew build
./gradlew runGameTest
./gradlew runClient
```

| Minecraft | Carregador | Pasta |
|---|---|---|
| **1.21.11** | Fabric | `versions/1.21.11/fabric/` |
| 1.21.1 | Fabric, Forge, NeoForge | `loaders/` |
| 1.20.1 | Forge, NeoForge | `versions/forge-1.20.1/forge/` |
| 1.16.5 | Fabric, Forge | `versions/1.16.5/` |

## Autores e licença

O Borya foi criado por **DoNila** ([canal do mod](https://t.me/mcfriend_borya)), que detém os direitos: veja [LICENSE](LICENSE). O mod pode ser
ampliado e portado com uma condição: **não ganhar dinheiro com ele** ([fonte](docs/AUTHOR_PERMISSION.md)).
O fork se apoia no trabalho de [norwenkenji](https://github.com/norwenkenji/mcfriend), [Kenshelent](https://github.com/Kenshelent/mcfriend), [Sollarix Software](https://github.com/Sollarix-Software/mcfriend-advanced), [Serj-Kir](https://github.com/Serj-Kir/mcfriend-remake).
