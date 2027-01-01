<div align="center">
  <img src=".github/images/logo.svg" width="112" alt="MSCS Logo">
  <h1 align="center">MSCS 音乐共享系统</h1>
  <p align="center"><b>Music Share Client-Server</b> · 让服务器上的每一个人都能一起听歌</p>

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
    简体中文 | <a href="./README_EN.md">English</a>
  </p>
</div>

---

> **一句话**：把音乐放进一个目录，全服就能一起听。(包含 AI 生成内容)
>
> MSCS 是一套完全独立的 Minecraft Java 版音乐共享方案：一个服务端插件 + 两个客户端模组（Forge / Fabric）。
> 服主把 MP3 放进 `songs/` 目录，玩家把 MP3 放进 `config/ms` 目录，谁想听就敲一条 `/ms play 歌名`。
> 没有 GUI、没有弹窗、没有悬浮窗、没有按键绑定——**一切控制都在聊天框里完成**。

---

## 目录

- [核心特性](#核心特性)
- [快速开始](#快速开始)
- [指令一览](#指令一览)
- [权限与等级](#权限与等级)
- [兼容矩阵](#兼容矩阵)
- [下载](#下载)
- [从源码构建](#从源码构建)
- [项目结构](#项目结构)
- [参与开发](#参与开发)
- [开源协议](#开源协议)
- [致谢与依赖](#致谢与依赖)

---

## 核心特性

### 目录即曲库

不需要注册、不需要清单文件、不需要歌单、不需要编号。
把 `.mp3` 文件丢进目录，插件和模组立刻就能识别到它，**文件名就是歌名**。

```
插件服  plugins/MSCS/songs/    服主自放的歌，全服可听
模组服  config/mscs/songs/     服主自放的歌，全服可听（Fabric / Forge 专用服）
客户端  config/ms/             你自己的歌，只有你能听
客户端  config/ms/tmp/         临时缓冲与非音乐文件，扫描时整体跳过
```

删除一个文件，这个歌就没了。没有隐藏目录，没有花哨的注册流程——所有文件都明明白白摆在你能看见的地方。

### 一套协议，三端互通

服务端插件、Forge 模组、Fabric 模组之间只靠一种最朴素的机制通信：
**通道名 `mscs:main` + 字节数组**。这就是原版游戏自带的 Plugin Message，
所以 Forge 玩家和 Fabric 玩家可以同时在服里，各听各的也行，一起听也行。

二进制本体分块传输，不转 Base64，不占额外空间。

### 全聊天控制

播放的时候，聊天栏会出现一条可点击的快捷条：

```
[MSCS] 正在播放：过年歌.mp3
[暂停] [+10s] [-10s] [停止]
```

点一下就是执行对应的指令。全程不需要按键绑定，不需要图形界面，
不需要动鼠标——手机端玩家也能玩。

### 深海彩蛋

游戏里还藏了一段**内置彩蛋音乐**——不是你目录里的歌，也不是服务器发的，
它由模组在运行时从公开仓库拉取（音频不进安装包，模组体积保持小巧），
条件达成时会自己悄悄响起来。至于怎么触发，我们不写在文档里，
去水里待一会儿吧，或许你会听见的。

某些特定时节，还会有另一首**应景的歌**在你进服务器时自动响起。
同样不剧透，敬请留意。

### 零缓存，不留垃圾

客户端只保留**一个**临时缓冲文件 `config/ms/tmp/current_cache.tmp`：
下一首来了直接覆盖，播完就删。
**永远不会越用越大**，也不会在你的目录里堆出一堆莫名其妙的后缀文件。

### 为第三方交付而生

这个项目的出发点很朴素：有人想给服务器添点音乐，但自己不是服主。

因此：

- **零 Paper 专有 API**，服务端一个 jar 通吃 Paper / Purpur / Spigot / CraftBukkit 等主流插件服
- **0-mixin**，全部使用官方事件与官方 API
- **不碰账号、不碰隐私**；除彩蛋音乐会从公开仓库拉取外，客户端不联任何外网
- **全可见目录 + `说明.txt`**，普通玩家打开文件夹就知道是怎么回事，不会以为你装了带毒的软件
- 插件服走标准 Bukkit 权限节点，模组服走 OP 判级 + 等级开关文件，均不依赖特定权限插件

---

## 快速开始

### 服主：安装服务端

按你的服务器类型选一个 jar，放到对应目录即可：

| 服务器类型 | 下载文件 | 放置目录 | 曲库目录 |
|---|---|---|---|
| Paper / Purpur / Spigot / CraftBukkit | `MSCS-Plugin-*.jar` | `plugins/` | `plugins/MSCS/songs/` |
| Fabric 专用服 | `MSCS-Fabric-Server-*.jar` | `mods/` | `config/mscs/songs/` |
| Forge 专用服 | `MSCS-Forge-Server-*.jar` | `mods/` | `config/mscs/songs/` |

1. 从 [Releases](https://github.com/bht1346/MSCS/releases) 下载对应 jar
2. 放进上表目录，启动服务器，首次运行会自动生成曲库目录与 `说明.txt`
3. 把 MP3 放进曲库目录，即自动识别，无需重启
4. 插件服可在权限插件里给管理员组加 `mscs.level.1` ~ `mscs.level.4`；模组服 OP / 控制台默认 4 级

完事。服务器端只需要这一个 jar，不需要任何额外依赖。

### 玩家：安装客户端模组

1. 装对应你游戏版本的模组：`MSCS-Forge-*.jar` 或 `MSCS-Fabric-*.jar`
2. 放进 `mods/` 文件夹
3. 启动游戏进服，第一次进服会自动创建 `config/ms/` 目录
4. 想听自己的歌，就把 MP3 放进 `config/ms/`（可选，`config/ms/tmp/` 放其他文件）

没装模组也能进服，只是收不到音乐——服务端会明确告诉你「该玩家无法收取音乐」。

### 放歌：三步

```
/ms play 过年歌.mp3          给自己播放
/ms play 过年歌.mp3 @a       全服广播
/ms play 过年歌.mp3 Steve    播给 Steve 一个人
```

文件名支持中文和空格，敲命令时按 `Tab` 会自动补全。

---

## 指令一览

| 指令 | 作用 | 权限要求 |
|---|---|---|
| `/ms play <文件名>` | 给自己播放指定音乐 | 执行者等级开关为 `true` |
| `/ms play <文件名> <玩家>` | 播给指定玩家 | 同上；目标没装模组会回显提示 |
| `/ms play <文件名> @a` | 全服广播 | 同上 |
| `/ms pause [玩家\|@a]` | 暂停 | 自己随意；他人/`@a` 需管理员 |
| `/ms resume [玩家\|@a]` | 继续播放 | 同上 |
| `/ms stop [玩家\|@a]` | 停止播放并清理缓冲 | 同上 |
| `/ms seek <+10\|-10\|+30\|-30\|0:30> [玩家\|@a]` | 快进 / 快退 / 跳转 | 同上 |
| `/ms list` | 列出 `songs/` 目录里现有的 MP3 | 执行者等级开关为 `true` |
| `/ms st <等级> <true\|false>` | 设置某等级的音乐开关 | 建议仅 OP / 控制台 |
| `/ms reload` | 手动重扫 `songs/` 目录 | 仅 OP / 控制台 |

`/ms` 的每个参数都支持 `Tab` 自动补全：子命令、文件名、在线玩家、等级、参数值，全部来自实时扫描结果。

---

## 权限与等级

共 **5 个等级开关**，普通玩家 + 4 级管理员：

| 等级 | 标识 | 说明 |
|---|---|---|
| 0 | `player` | 普通玩家，默认允许给自己放歌 |
| 1 | `vipplayer` | 一级管理员 |
| 2 | `vvipplayer` | 二级管理员 |
| 3 | `vvvipplayer` | 三级管理员 |
| 4 | `svipplayer` | 四级管理员，OP 与控制台默认视为此级 |

开关用法：

```
/ms st player true          允许普通玩家使用音乐指令
/ms st svipplayer false     关闭四级管理员的音乐权限
```

管理员的等级来源按服务端类型区分：

- **插件服**：来自**标准 Bukkit 权限节点** `mscs.level.1` ~ `mscs.level.4`，服主在任意权限插件（LuckPerms 等）里给对应分组加节点即可，不依赖任何特定权限插件 API。
- **模组服（Fabric / Forge）**：OP / 控制台视为 4 级，普通玩家视为 0 级；5 个等级开关保存在 `config/mscs/permissions.yml`，由 OP 用 `/ms st <等级> <true|false>` 调整。

---

## 兼容矩阵

| 端 | 目标版本 | 技术栈 | 说明 |
|---|---|---|---|
| 插件服服务端 | Minecraft **26.4 / 26.4.1** | Bukkit/Spigot 标准 API，Java 25 | 一个 jar 通用，Paper / Purpur / Spigot / CraftBukkit 均可用 |
| Fabric 专用服 | Minecraft **26.4 / 26.4.1** | Fabric Loader **0.20.1** + Fabric API **0.169.4+26.4** | `environment: server`，0-mixin |
| Forge 专用服 | Minecraft **26.4 / 26.4.1** | Forge **67.0.8**（兼容 67.x / 68.x），Java 25 | 0-mixin |
| 客户端 | Minecraft **26.4 / 26.4.1** | Forge **67.0.8**（兼容 Forge 67.x / 68.x），Java 25 | 0-mixin |
| 客户端 | Minecraft **26.4 / 26.4.1** | Fabric Loader **0.20.1** + Fabric API **0.169.4+26.4**（26.4.1 需对应 26.4.1 的 Fabric API） | 0-mixin |

26.4 与 26.4.1 的原版及 Forge/Fabric API 一致，因此**每个端各只需一个 jar 即可同时兼容两个版本**。
服务端与客户端通过原版 `CustomPayload`（Plugin Message）通信，通道名 `mscs:main`。
音频解码使用纯 Java 库 **JLayer**，无原生库依赖，已内置进模组 jar。

---

## 下载

全部成品都在 [Releases](https://github.com/bht1346/MSCS/releases)：

| 文件 | 用途 |
|---|---|
| `MSCS-Plugin-2.1.0.jar` | 插件服服务端，放进 `plugins/` |
| `MSCS-Fabric-Server-2.1.0.jar` | Fabric 专用服模组，放进服务端 `mods/` |
| `MSCS-Forge-Server-2.1.0.jar` | Forge 专用服模组，放进服务端 `mods/` |
| `MSCS-Forge-2.1.0.jar` | Forge 客户端模组，放进客户端 `mods/` |
| `MSCS-Fabric-2.1.0.jar` | Fabric 客户端模组，放进客户端 `mods/` |

> 建议只从本仓库的 Releases 下载。第三方转载的安装包无法保证内容未被篡改。

---

## 从源码构建

环境要求：**JDK 25**、Maven 3.9+、Gradle 9.9（仓库内已附带 Wrapper）。

```bash
git clone https://github.com/bht1346/MSCS.git
cd MSCS
```

服务端核心单测（Maven）：

```bash
cd mscs-server-core
mvn test
```

服务端插件（Maven）：

```bash
cd mscs-plugin
mvn clean package        # 产物：target/MSCS-Plugin-2.1.0.jar
```

Forge / Fabric 服务端模组与客户端模组（Gradle）：

```bash
cd mscs-forge-server  && ./gradlew build   # 产物：build/libs/MSCS-Forge-Server-2.1.0.jar
cd mscs-fabric-server && ./gradlew build   # 产物：build/libs/MSCS-Fabric-Server-2.1.0.jar
cd mscs-forge         && ./gradlew build   # 产物：build/libs/MSCS-Forge-2.1.0.jar
cd mscs-fabric        && ./gradlew build   # 产物：build/libs/MSCS-Fabric-2.1.0.jar
```

服务端核心的测试包含**五端协议一致性单测**（`mscs-server-core/src/test/java/com/mscs/server/ServerCoreTest.java`），
任何一端改动包格式都会让 `mvn test` 变红：

```bash
cd mscs-server-core && mvn test
```

---

## 项目结构

```
MSCS/
├── mscs-client-core/      纯 Java 客户端核心（协议 / 目录扫描 / JLayer 播放器 / 分块重组）
├── mscs-server-core/      纯 Java 服务端核心（协议 / 曲库 / 分块下发 / 权限 / 指令）
├── mscs-plugin/           插件服服务端（Bukkit 标准 API）
├── mscs-fabric-server/    Fabric 专用服模组
├── mscs-forge-server/     Forge 专用服模组
├── mscs-forge/            Forge 客户端模组
├── mscs-fabric/           Fabric 客户端模组
├── .github/workflows/     CI：自动构建五端并发布到 Releases
├── LICENSE                GPL-3.0
└── README.md
```

`mscs-client-core` 与 `mscs-server-core` 均为零外部依赖的纯 Java 核心，被各平台工程**源码级复用**，
各自产出独立 jar；核心单测会交叉比对客户端、插件服与模组服三份协议实现，保证逐字节一致。

---

## 参与开发

- **发现 Bug / 想要功能**：提 [Issue](https://github.com/bht1346/MSCS/issues)
- **参与实现**：Fork 后开分支，提交 PR
- **CI**：每次 push 与 PR 都会自动构建五端；打 `v*` 标签会触发自动发布 Release 并附带成品 jar
- **翻译**：欢迎补充其它语言的 README，目前提供简体中文与 English

改协议、改目录规则、改指令行为之前，请先看 `mscs-client-core`、`mscs-server-core`、
`mscs-plugin/Protocol.java` 与两个载荷类，**各端字节格式必须逐字节一致**，改了一端就一起改。

---

## 开源协议

本项目采用 **[GPL-3.0 License](LICENSE)** 授权。

简单说：你可以在遵守 GPL-3.0 的前提下使用、修改、再分发本项目，
但**分发修改版时必须同样以 GPL-3.0 开放源代码**。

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

## 致谢与依赖

| 库 | 版权 | 许可证 | 官方链接 |
|---|---|---|---|
| JLayer（MP3 解码） | JavaZoom | LGPL-2.1 | https://github.com/philburk/jsyncdoc |
| Bukkit / Spigot API | SpigotMC | LGPL-2.1 | https://hub.spigotmc.org/ |
| Paper API | PaperMC | MIT | https://papermc.io |
| Forge | MinecraftForge | LGPL-2.1 | https://github.com/MinecraftForge |
| Fabric Loader / Fabric API | FabricMC | Apache-2.0 | https://github.com/FabricMC |

另外感谢：

- [FCL](https://github.com/FCL-Team/FoldCraftLauncher) —— 本仓库的 README 结构与发布流程参考了它的做法
- 所有愿意给别人的服务器添点音乐的人

---

## 免责声明

本项目与 Mojang Studios、Microsoft 无关，Minecraft 是 Mojang Studios 的商标。
本项目是独立的第三方开源作品，请支持正版 Minecraft。
使用本项目造成的一切后果由使用者自行承担。
