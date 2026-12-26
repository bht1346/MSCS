# 变更记录

本项目遵循 [语义化版本](https://semver.org/lang/zh-CN/)。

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
