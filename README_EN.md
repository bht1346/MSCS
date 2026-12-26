<div align="center">
  <img src=".github/images/logo.svg" width="112" alt="MSCS Logo">
  <h1 align="center">MSCS — Music Share Client-Server</h1>
  <p align="center"><b>MSCS 音乐共享系统</b> · Let everyone on a server listen to the same music</p>

  <p align="center">
    <a href="LICENSE"><img alt="License: GPL-3.0" src="https://img.shields.io/badge/License-GPL--3.0-blue.svg"></a>
    <img alt="Minecraft 26.4 / 26.4.1" src="https://img.shields.io/badge/Minecraft-26.4%20%2F%2026.4.1-6BAF4A?style=flat-square&logo=minecraft&logoColor=white">
    <img alt="Java 25" src="https://img.shields.io/badge/Java-25-ED8B00?style=flat-square&logo=openjdk&logoColor=white">
    <img alt="Fabric" src="https://img.shields.io/badge/Fabric-0.169.4%2B26.4-DB14AF?style=flat-square">
    <img alt="Forge" src="https://img.shields.io/badge/Forge-67.0.8-1E2A32?style=flat-square">
  </p>

  <p align="center">
    <a href="https://github.com/bht1346/MSCS/actions/workflows/build.yml"><img alt="Build" src="https://github.com/bht1346/MSCS/actions/workflows/build.yml/badge.svg"></a>
    <img alt="Downloads" src="https://img.shields.io/github/downloads/bht1346/MSCS/total?style=flat-square&color=4CAF50">
    <img alt="Release" src="https://img.shields.io/github/v/release/bht1346/MSCS?style=flat-square&color=4CAF50">
    <img alt="Stars" src="https://img.shields.io/github/stars/bht1346/MSCS?style=flat-square&color=gold">
  </p>

  <p align="center">
    <a href="./README.md">简体中文</a> | English
  </p>
</div>

---

> **In one line:** drop MP3 files into a folder, and the whole server can listen together.
>
> MSCS is a fully standalone music sharing solution for Minecraft Java Edition:
> one server plugin plus two client mods (Forge / Fabric).
> The owner drops MP3s into `songs/`, players drop MP3s into `config/ms/`,
> and anyone can start a track with `/ms play <filename>`.
> No GUI, no popups, no overlays, no key bindings — **everything happens in chat**.

---

## Table of contents

- [Features](#features)
- [Quick start](#quick-start)
- [Commands](#commands)
- [Permissions](#permissions)
- [Compatibility](#compatibility)
- [Download](#download)
- [Building from source](#building-from-source)
- [Project layout](#project-layout)
- [Contributing](#contributing)
- [License](#license)
- [Credits](#credits)

---

## Features

### The folder is the library

No registration, no manifest file, no playlists, no numeric IDs.
Drop a `.mp3` in and the plugin or mod picks it up immediately — **the filename is the song name**.

```
Server  plugins/MSCS/songs/     songs for everyone on the server
Client  config/ms/              your own songs, only you can play them
Client  config/ms/tmp/          transfer buffer and non-music files, skipped by the scanner
```

Delete a file and the song is gone. No hidden directories, no registration ceremony —
every file sits where you can plainly see it.

### One protocol, three artifacts

The server plugin, the Forge mod and the Fabric mod talk to each other through the
simplest mechanism the game already provides:
**channel `mscs:main` plus a byte array** — vanilla Plugin Message.
So Forge players and Fabric players can share the same server and the same music.

The MP3 body is transferred in binary chunks. No Base64, no 33% overhead.

### Everything is chat

While a track is playing, a clickable bar shows up in chat:

```
[MSCS] Now playing: new-year.mp3
[Pause] [+10s] [-10s] [Stop]
```

One click runs the matching command. No key bindings, no GUI, no mouse needed —
it works fine on a phone.

### The deep-sea easter egg

There is a hidden **built-in easter egg track** in the game — not a file from
your folder, not something the server sent. The mod pulls it from a public
repository at runtime (the audio never ships inside the install package, so the
mod stays small), and it quietly starts playing when a certain condition is met.
We won't tell you how to trigger it here. Go spend some time in the water.
Maybe you'll hear it.

In certain seasons of the year, another **seasonal track** starts playing on its
own the moment you join a server. No spoilers either — stay alert.

### Zero cache, zero litter

The client keeps exactly **one** buffer file, `config/ms/tmp/current_cache.tmp`:
the next track overwrites it, and it is deleted when playback ends.
It **never** grows, and it never leaves a trail of odd files in your folder.

### Built for third-party delivery

The premise of this project is simple: someone wants to add music to a server they
do not own. Therefore:

- **No Paper-only APIs** — one jar runs on Paper, Purpur, Spigot, CraftBukkit and other mainstream plugin servers
- **0-mixin** — official events and official APIs only
- **No accounts, no telemetry**; the only network call the client ever makes is fetching the easter-egg track from a public repository
- **Visible folders plus a `说明.txt`** so ordinary players never get spooked by an unfamiliar file
- Permission checks use standard Bukkit permission nodes, so any permission plugin works

---

## Quick start

### For server owners

1. Download `MSCS-Plugin-*.jar` from [Releases](https://github.com/bht1346/MSCS/releases)
2. Drop it into `plugins/`
3. Start the server — `plugins/MSCS/songs/` is created automatically
4. Put your MP3 files into `plugins/MSCS/songs/`
5. (Optional) grant `mscs.level.1` … `mscs.level.4` to your admin groups in your permission plugin

That is the whole setup. One jar, no dependencies.

### For players

1. Install `MSCS-Forge-*.jar` or `MSCS-Fabric-*.jar` into `mods/`
2. Join the server — `config/ms/` is created automatically on first join
3. (Optional) put your own MP3 files into `config/ms/`; keep everything else in `config/ms/tmp/`

You can still join without the mod, you just will not receive music. The server
tells the sender explicitly: "this player cannot receive music".

### Playing a track

```
/ms play new-year.mp3          play for yourself
/ms play new-year.mp3 @a       broadcast to everyone
/ms play new-year.mp3 Steve    play for Steve only
```

Chinese characters and spaces are supported; press `Tab` to autocomplete.

---

## Commands

| Command | Description | Permission |
|---|---|---|
| `/ms play <file>` | Play a track for yourself | Sender's level switch is `true` |
| `/ms play <file> <player>` | Play for a specific player | Same; targets without the mod get a clear notice |
| `/ms play <file> @a` | Broadcast to the whole server | Same |
| `/ms pause [player\|@a]` | Pause | Yourself freely; others need an admin level |
| `/ms resume [player\|@a]` | Resume | Same |
| `/ms stop [player\|@a]` | Stop and clean up the buffer | Same |
| `/ms seek <+10\|-10\|+30\|-30\|0:30> [player\|@a]` | Skip forward / back / jump | Same |
| `/ms list` | List the MP3 files currently in `songs/` | Sender's level switch is `true` |
| `/ms st <level> <true\|false>` | Toggle a level's music permission | Suggested: OP / console only |
| `/ms reload` | Rescan `songs/` manually | Suggested: OP / console only |

Every argument of `/ms` is tab-completable: subcommands, file names, online players,
levels and parameter values all come from the live directory scan.

---

## Permissions

Five level switches in total — regular players plus four admin tiers:

| Level | Identifier | Notes |
|---|---|---|
| 0 | `player` | Regular players; may play for themselves by default |
| 1 | `vipplayer` | Tier-1 admin |
| 2 | `vvipplayer` | Tier-2 admin |
| 3 | `vvvipplayer` | Tier-3 admin |
| 4 | `svipplayer` | Tier-4 admin; OP and console count as this level |

Toggling:

```
/ms st player true          allow regular players to use music commands
/ms st svipplayer false     revoke tier-4 admins' music permission
```

Admin tiers come from the **standard Bukkit permission nodes** `mscs.level.1` …
`mscs.level.4`. Grant them in whichever permission plugin the server already uses
(LuckPerms, PermissionsEx, a built-in system) — the plugin itself depends on none of them.

---

## Compatibility

| Side | Target | Stack | Notes |
|---|---|---|---|
| Server | Minecraft **26.4 / 26.4.1** | Bukkit/Spigot standard API, Java 25 | One jar for Paper / Purpur / Spigot / CraftBukkit |
| Client | Minecraft **26.4 / 26.4.1** | Forge **67.0.8** (works with Forge 67.x / 68.x), Java 25 | 0-mixin |
| Client | Minecraft **26.4 / 26.4.1** | Fabric Loader **0.20.1** + Fabric API **0.169.4+26.4** (use the matching 26.4.1 build on 26.4.1) | 0-mixin |

Minecraft 26.4 and 26.4.1 share the same vanilla, Forge and Fabric APIs used by MSCS,
so **one jar per side supports both versions**.
Server and client talk over vanilla `CustomPayload` (Plugin Message) on channel `mscs:main`.
MP3 decoding uses the pure-Java **JLayer** library — no native dependencies, bundled into the mod jars.

---

## Download

All artifacts live in [Releases](https://github.com/bht1346/MSCS/releases):

| File | Purpose |
|---|---|
| `MSCS-Plugin-2.0.0.jar` | Server plugin, goes into `plugins/` |
| `MSCS-Forge-2.0.0.jar` | Forge client mod, goes into `mods/` |
| `MSCS-Fabric-2.0.0.jar` | Fabric client mod, goes into `mods/` |

> Download only from this repository's Releases. Mirrored copies cannot be guaranteed untampered.

---

## Building from source

Requirements: **JDK 25**, Maven 3.9+, Gradle 9.9 (a wrapper is included).

```bash
git clone https://github.com/bht1346/MSCS.git
cd MSCS
```

Server plugin (Maven):

```bash
cd mscs-plugin
mvn clean package        # -> target/MSCS-Plugin-1.1.0.jar
```

Forge mod (Gradle):

```bash
cd mscs-forge
./gradlew build          # -> build/libs/MSCS-Forge-1.1.0.jar
```

Fabric mod (Gradle):

```bash
cd mscs-fabric
./gradlew build          # -> build/libs/MSCS-Fabric-1.1.0.jar
```

The plugin's test suite includes a **cross-endpoint protocol consistency test**
(`mscs-plugin/src/test/java/com/mscs/plugin/ProtocolTest.java`). Change the wire
format on one side and `mvn test` goes red:

```bash
cd mscs-plugin && mvn test
```

---

## Project layout

```
MSCS/
├── mscs-client-core/      pure-Java client core (protocol / scanner / JLayer player / chunk reassembly)
├── mscs-plugin/           server plugin (Bukkit standard API)
├── mscs-forge/            Forge client mod
├── mscs-fabric/           Fabric client mod
├── .github/workflows/     CI: builds all three artifacts and publishes them to Releases
├── LICENSE                GPL-3.0
└── README.md
```

`mscs-client-core` is reused at **source level** by both the Forge and the Fabric
project, so the two clients behave identically while still shipping separate jars.

---

## Contributing

- **Bugs and feature requests**: open an [issue](https://github.com/bht1346/MSCS/issues)
- **Code**: fork, branch, open a pull request
- **CI**: every push and pull request builds all three artifacts; tagging `v*` publishes a Release with the jars attached
- **Translations**: more README languages are welcome — Chinese and English ship today

Before touching the protocol, the folder layout or command behaviour, read
`mscs-client-core` and `mscs-plugin/Protocol.java`. **All three ends must stay
byte-for-byte identical**, so change them together.

---

## License

Released under the **[GPL-3.0 License](LICENSE)**.

In short: you may use, modify and redistribute this project under GPL-3.0,
but **modified distributions must also be published under GPL-3.0**.

```
Copyright (C) 2026 MSCS Contributors

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with this program.  If not, see <https://www.gnu.org/licenses/>.
```

---

## Credits

| Library | Authors | License | Link |
|---|---|---|---|
| JLayer (MP3 decoding) | JavaZoom | LGPL-2.1 | https://github.com/philburk/jsyncdoc |
| Bukkit / Spigot API | SpigotMC | LGPL-2.1 | https://hub.spigotmc.org/ |
| Paper API | PaperMC | MIT | https://papermc.io |
| Forge | MinecraftForge | LGPL-2.1 | https://github.com/MinecraftForge |
| Fabric Loader / Fabric API | FabricMC | Apache-2.0 | https://github.com/FabricMC |

And thanks to:

- [FCL](https://github.com/FCL-Team/FoldCraftLauncher) — the README layout and release flow here follow its conventions
- Everyone willing to add a bit of music to somebody else's server

---

## Disclaimer

This project is not affiliated with Mojang Studios or Microsoft. Minecraft is a trademark
of Mojang Studios. MSCS is an independent third-party open-source project — please support
the real game. You are responsible for how you use it.
