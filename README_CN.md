# 云档盒 (SaveCube)

**简体中文** | [English](README.md)

一款专为 **安卓复古掌机** 打造的 **3DS UI 风格** 游戏存档管理与云同步应用。原生适配 **双屏掌机**（如 Retroid Pocket Duo），同时自适应 **16:9**、**3:2**、**4:3** 单屏掌机。

内置 **实时旋转 3D 机种硬件模型**、**TF 卡高清游戏封面与中文名匹配**、**实机游玩存档智能识别** 与 **覆盖前自动安全备份**，支持连接 **自建云端服务器**、**WebDAV 网盘** 或 **Microsoft OneDrive** 进行跨掌机存档同步。

[![Latest Release](https://img.shields.io/github/v/release/Exynos671/SaveCube?style=flat-square&color=2e9e5b)](https://github.com/Exynos671/SaveCube/releases/latest)
[![Platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/Exynos671/SaveCube/releases/latest)
[![License](https://img.shields.io/badge/License-MIT-blue?style=flat-square)](LICENSE)

---

## 实机预览

| 单屏 16:9（左侧 3D 机种展示） | 单屏 3:2（紧凑双栏布局） |
| :---: | :---: |
| ![16:9 单屏](docs/images/single_16_9.png) | ![3:2 单屏](docs/images/single_3_2.png) |

| 双屏下屏 / 4:3 机种网格 | 3DS 存档封面匹配与多端合并 |
| :---: | :---: |
| ![4:3 机种网格](docs/images/dual_bottom_home.png) | ![3DS 游戏封面](docs/images/games_3ds_covers.png) |

---

## 核心特性

- **纯正 3DS UI 设计与 120fps 实时 3D 机种模型**
  - 纯 Jetpack Compose 实时透视 3D 渲染引擎，为 **3DS、NDS、GBA、GBC、PSP、PS2、NGC、Wii、PS1、N64、DC、SS、SFC、FC、MD、PCE、WS、VB、街机、DOS** 打造独立悬浮自转硬件模型。
  - 内置 4 套 3DS 主题：**森友清风（默认）**、**3DS 经典白银**、**午夜曜黑**、**薄荷奶昔**。
- **双屏与多比例单屏全适配**
  - **双屏模式**（如 Retroid Pocket Duo）：自动识别副屏，上屏 16:9 展示 3D 机种与存档详情，下屏 4:3 交互网格；支持切换桌面后双屏同步恢复前台，以及双屏同步双击返回退出。
  - **单屏模式**：自动识别并适配 **16:9**、**3:2**、**4:3** 屏幕比例，亦可在设置中手动切换预览。
- **原生级手柄 / 摇杆操控与丝滑缩放**
  - 完整接管十字键与左摇杆导航，高对比度 3DS 聚焦框清晰定位，不乱跳焦点。
  - **左右扳机（L2 / R2，支持线性与数字扳机）** 实时调整图标大小（`3 ↔ 4 ↔ 5 ↔ 6` 列），搭配 **120fps 线性平滑缩放动画**。
  - 快捷键：`A` 进入/详情 · `B` 返回 · `X` 智能同步 · `Y` 云端配置 · `L1/R1` 切换机种 · `Start` 设置 · `Select` 切换屏幕布局。
- **智能存档识别、封面同步与单图标聚合**
  - **实机游玩识别**：自动过滤空白/0 字节存档、>80 MB PSP 安装数据包以及整合包批量解压产生的预置模板存档，默认仅同步实机游玩存档（支持顶部一键切换与单档手动纳入/排除）。
  - **直读 ROM 头 Title ID 与封面匹配**：直接读取 TF 卡 `.cci`/`.3ds` 的 64 位 NCSD Title ID 及 `.wbfs`/`.iso` 的 Wii/NGC Game ID，结合 `metadata.pegasus.txt` 与 `media/` 目录精准显示中文游戏名与高清封面；上传存档时自动压缩并同步封面缩略图（约 20 KB），换机拉取无需本地 ROM 也能看封面。
  - **同游戏合单图标**：将同一游戏的原生存档、即时存档与多模拟器存档（如 Azahar / Citra）聚合为一个图标（角标 `+{N}档`），详情页统一展示并整套同步。
  - **快捷刷新与自动重扫**：顶部栏常驻一键刷新按钮，从模拟器切回前台时也会自动重新扫描新存档。
- **多云端后端与安全防护**
  - 支持 **自建云端服务器**（支持 10 版云端历史快照与一键回滚）、**WebDAV 网盘**（坚果云 / Alist / Nextcloud / 群晖 NAS）、**Microsoft OneDrive**（微软设备码 OAuth 授权）。
  - 详尽的新旧时间差与 SHA-256 校验对比；支持同步中 **暂停 / 继续 / 停止** 与双端删除管理；覆盖或删除本地存档前自动在 `/sdcard/SaveCubeBackups/` 留存安全备份，支持详情页一键还原。

---

## 支持机种与模拟器目录

| 机种 | 默认扫描模拟器 / 路径 |
| :--- | :--- |
| **Nintendo 3DS** | Azahar (`azahar/sdmc`)、AzaharPlus (`azadata/sdmc`)、Citra (`citra-emu/sdmc`) |
| **Nintendo DS** | DraStic (`DraStic/backup`、`DraStic/savestates`)、melonDS (`melonDS`)、RetroArch |
| **GBA / GBC / SFC / FC / MD / PS1 / DC / SS / PCE / WS / VB / 街机 / DOS** | RetroArch (`RetroArch/saves`、`RetroArch/states`，自动结合核心日志与 ROM 目录分机种) |
| **PSP** | PPSSPP (`PSP/SAVEDATA` 含 `PARAM.SFO` 与图标、`PSP/PPSSPP_STATE`) |
| **PlayStation 2** | ARMSX2 (`armsx2`)、AetherSX2 / NetherSX2 (`aethersx2DATA/files`) |
| **NGC & Wii** | Dolphin MMJR2 (`mmjr2-vbi`)、Dolphin (`dolphin-emu`) |
| **Nintendo 64** | M64PlusFZ (`M64PlusFZ/GameData`)、RetroArch |
| **自定义目录** | 支持在设置中添加任意扁平文件目录或按游戏分文件夹目录 |

---

## 安装使用

1. 前往 [**GitHub Releases**](https://github.com/Exynos671/SaveCube/releases/latest) 下载最新版 `SaveCube-x.x.x.apk`。
2. 安装到安卓掌机（需 Android 8.0 及以上）。
3. 打开 **云档盒**，按提示授予「全部文件访问权限」以便扫描各模拟器存档和 TF 卡封面。
4. 点击顶部蓝色云朵图标（或按手柄 `Y` 键）进入 **云端配置**，填入你自己的自建服务器、WebDAV 或 OneDrive 信息即可开始跨机同步。

---

## 自建云端服务器部署指南

服务端 [server/savesync_server.py](server/savesync_server.py) 为单文件零依赖 Python 3.10+ 服务，内置 SQLite 索引与 10 版本历史快照。

### 方式一：Python 直接运行

```bash
git clone https://github.com/Exynos671/SaveCube.git
cd SaveCube/server
python3 savesync_server.py
```

首次启动会自动生成高强度 API 访问令牌并保存到 `api_token.txt`，查看命令：

```bash
cat api_token.txt
```

*(也可通过环境变量 `SAVESYNC_API_TOKEN="自定义长密码"` 自行指定令牌，支持 `systemd` 常驻，见 `server/savesync.service`。)*

### 方式二：Docker Compose 一键部署

```bash
cd SaveCube/server
docker compose up -d
cat data/api_token.txt
```

### App 内填写说明

- **服务器地址**：
  - 局域网 NAS 或直连 IP：`http://你的服务器IP:8020`
  - 公网域名 + HTTPS 反代（推荐，Caddy / Nginx 反代 `/savesync/*` → `127.0.0.1:8020` 并放宽上传上限至 `128MB`）：`https://你的域名/savesync`
- **API 访问令牌**：填写上述 `api_token.txt` 中的 `sc3ds_...` 令牌。

#### Caddy 反向代理参考配置

```caddyfile
your-domain.com {
    handle_path /savesync/* {
        request_body {
            max_size 128MB
        }
        reverse_proxy 127.0.0.1:8020
    }
}
```

---

## 从源码编译

需要 JDK 17+（或 JDK 21）与 Android SDK（API 35/36）：

```bash
cd android
./gradlew assembleRelease
```

---

## 开源协议

本项目基于 [MIT License](LICENSE) 开源。
