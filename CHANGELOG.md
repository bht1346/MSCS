# 变更记录

本项目遵循 [语义化版本](https://semver.org/lang/zh-CN/)。

## [2.1.0] - 2026-12-31

新增 Fabric / Forge 专用服模组，覆盖模组服务器。

### 新增

- 抽出零依赖纯 Java 模块 `mscs-server-core`：协议编解码、曲库扫描、24KB 分块下发、等级开关与 `/ms` 指令解析
- 新增 `MSCS-Fabric-Server-2.1.0.jar`：Fabric 专用服模组，使用 `ServerPlayNetworking` 收发 `mscs:main`、Brigadier 注册 `/ms`、`ServerTickEvents` 驱动分块
- 新增 `MSCS-Forge-Server-2.1.0.jar`：Forge 专用服模组，使用 `CustomPayloadEvent.BUS` + `ForgePayload`、`RegisterCommandsEvent.BUS` 与 `TickEvent.ServerTickEvent.Post`
- 模组服曲库目录为 `config/mscs/songs/`，权限采用 OP 判级（OP / 控制台 4 级，普通玩家 0 级）+ `config/mscs/permissions.yml` 等级开关
- CI 增加服务端核心单测与两个服务端模组构建，Release 一并发布五个 jar

### 修复

- 修复多块文件传输时每块都从 `data[0]` 截取的问题，改为按 `offset` 切片；插件服与模组服同步修复
- 服务端每 tick 清理离线玩家会话，避免跨服残留传输任务

## [2.0.0] - 2026-12-26

适配 Minecraft **26.4** 与 **26.4.1**，三端主版本更新。

### 变更

- 服务端插件编译目标升级至 Spigot API `26.4-R0.1-SNAPSHOT`（26.4.1 沿用同一 Bukkit API）
- Forge 客户端升级至 Forge `26.4-67.0.8`，`mods.toml` 声明 `minecraft [26.4,26.5)`、`forge [67,)`，覆盖 26.4 与 26.4.1（Forge 68.x）
- Fabric 客户端升级至 `minecraft 26.4` + Fabric API `0.169.4+26.4`，`fabric.mod.json` 声明 `minecraft ~26.4`，覆盖 26.4 与 26.4.1
- 经逐类比对与双版本实测构建：26.4 与 26.4.1 的原版、Forge、Fabric API 与 MSCS 所用部分完全一致，
  **每个端只需一个 jar 即可同时兼容两个版本**，协议与功能保持不变
- 优化 Fabric 仓库解析顺序，通用依赖走 Maven Central，Fabric 仓库仅承载 `net.fabricmc.*`

## [1.2.0] - 2026-12-26

彩蛋音乐改为远程仓库方案，并新增应季彩蛋。

### 变更

- 彩蛋音频不再打包进模组 jar（音频打包后体积放大数百倍，Forge/Fabric 模组从 3.5MB 回落至约 170KB）
- 音频以 Base64 文本形式存放于公开仓库 `bht1346/yuiy` 的 `site/easter_egg/`，
  触发时先从镜像站 `gh-proxy.org` 拉取，镜像不可用时自动回退到源站 `raw.githubusercontent.com`
- 下载在后台线程进行，解码后切回客户端主线程播放，不阻塞游戏
- 拉取失败仅记录日志，不影响正常游戏与音乐播放
- 拉取到的音频写入 `config/ms/tmp/`，播完即删，仍维持「零缓存不留垃圾」

### 新增

- 应季彩蛋「春风十里报新年」：在时间窗口内进入服务器自动播放一次，
  每个自然日只触发一次，记录写在 `config/ms/tmp/last_seasonal.txt`
- 新增测试：季节窗口 5 项、远程拉取与回退 5 项（本地 HTTP 服务模拟仓库）

## [1.1.0] - 2026-12-26

### 新增

- 内置彩蛋音乐「潮汐」：藏在客户端模组 jar 内的一段环境音乐，
  在完整水源中持续停留 15 分钟以上且播放器空闲时自动响起；
  旁观模式不计时，离开水重置，每次触发后需重新出水再入水才能再次触发
- 彩蛋触发时在聊天栏给出一句含蓄提示，不弹窗、不打断正常播放
- 彩蛋临时文件与缓冲文件一样播完即删，仍维持「零缓存不留垃圾」
- 新增彩蛋状态机单测（JUnit 5，8 项）

### 其他

- Forge/Fabric 构建同时打包客户端核心资源目录
- 断开连接/切换世界时重置彩蛋进度

## [1.0.0] - 2026-12-26

首个公开版本。

### 新增

- 服务端插件 `MSCS-Plugin`：仅依赖 Bukkit/Spigot 标准 API，一个 jar 通用主流插件服
- Forge 客户端模组 `MSCS-Forge`（Forge 66.1.0，0-mixin）
- Fabric 客户端模组 `MSCS-Fabric`（Fabric Loader 0.20.1 + Fabric API 0.165.0+26.3，0-mixin）
- 目录即曲库：服务端 `songs/` 与客户端 `config/ms/` 自动扫描 `.mp3`，文件名即歌名
- `/ms play <文件名> [玩家|@a]` 指定播放，支持 Tab 自动补全
- 本地优先 + 二进制分块下发（不转 Base64），写入 `config/ms/tmp/current_cache.tmp` 单槽位缓冲，播完即删
- 聊天栏可点击快捷条：暂停 / +10s / -10s / 停止
- 管理员控场：`/ms pause|resume|stop|seek [玩家|@a]`
- `HELLO` 握手登记，目标未安装模组时向发起方回显「无法收取音乐」
- `/ms st <等级> true|false` 五级权限开关 + `mscs.level.1` ~ `mscs.level.4` 权限节点
- 三端协议一致性单测（JUnit 5）
- CI：自动构建三端并发布到 Releases

### 目标环境

- Minecraft Java Edition 26.3
- Java 25
