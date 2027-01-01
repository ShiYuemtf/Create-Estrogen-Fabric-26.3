# Create: Estrogen · Fabric 26.3

[简体中文](#zh) · [English](#en) · [v1.0.2 联机测试 / Multiplayer tests](docs/v1.0.2.md) · [v1.0.1 性能 / Performance](docs/v1.0.1.md)

<a id="zh"></a>
## 简体中文

这是 [Estrogen](https://github.com/MayaqqDev/Estrogen) 与 [Create: Estrogen](https://github.com/MayaqqDev/Create-Estrogen) 的**非官方核心玩法移植版**，适用于 Minecraft Java 版 26.3。两个模组一起使用，可以搭建机械动力生产线、制作贴片，并使用空中冲刺。

**v1.0.2 以源码形式发布。** GitHub 的源码压缩包不能直接放进 `mods`。上游 Estrogen 保留原画和音乐的权利。构建脚本从两个上游项目的指定提交读取所需素材，校验后在本地生成两个 JAR。仓库不分发原画、音乐、预编译模组或第三方依赖。

**从 v1.0.1 升级：** 停服并退出游戏，在服务端和客户端都将 `createestrogen` 的 `port.2` 换成 `port.3`。保留 `estrogen` 的 `port.2`，两端完整重启。新版在登录时同步配方序列化器编号，并修复了蛾翼修补材料可能变成空气的问题。

### 构建与安装

1. 安装 JDK 25、Gradle 9.9.3 和 Python 3.11，确保 `java`、`gradle`、`python` 可在命令行运行。下载并解压此仓库的源码。
2. 从 [Create Fly](https://www.curseforge.com/minecraft/mc-mods/create-fly/files) 下载 **26.3 / 6.0.9-3** 版，在仓库中创建 `addon/libs`，把文件放到 `addon/libs/create-fly-26.3-6.0.9-3.jar`。
3. 在仓库根目录运行下面两条命令。首次构建需要联网，脚本会依次构建两个模块并执行离线测试。

```sh
python -m pip install Pillow
python build.py
```

4. 使用 Fabric Loader **0.20.1** 启动 Minecraft **26.3**。关闭游戏，移出旧的 `estrogen` 和 `createestrogen`，将以下四个文件放进该实例的 `mods` 目录。已有相同版本的依赖只保留一份。

| 模组 | 实测版本 / 文件来源 |
| --- | --- |
| [Fabric API](https://modrinth.com/mod/fabric-api/versions) | `0.167.0+26.3` / `0.170.0+26.3` |
| [Create Fly](https://www.curseforge.com/minecraft/mc-mods/create-fly/files) | 第 2 步下载的 `create-fly-26.3-6.0.9-3.jar` |
| Estrogen | `core/build/libs/estrogen-6.0.13+26.3.port.2.jar` |
| Create: Estrogen | `addon/build/libs/createestrogen-2.0.0+26.3.port.3.jar` |

### 开始游玩

- **创造模式**：翻页查找“雌激素”和“机械动力：雌激素”标签。把鼠标移到离心机上，按住思索键查看动力和储罐教程。
- **生存模式**：用玻璃瓶右击成年马，经分液、搅拌过滤获得原料。离心机下方放原料罐，上方放空罐，侧面用小齿轮带动至 **256 RPM**。正反转都能生产，每刻产出 1 mB 液态雌激素。
- **冲刺与贴片**：给曲奇注入 250 mB 液态雌激素以制作雌二醇片。服用后起跳，松开跳跃键，在空中再按一次即可冲刺。贴片注液后放在副手使用。

本版使用原版装备栏，未移植完整梦境、飞蛾生物、角色外观渲染、配置界面和全部可选联动。旧存档升级和大型整合包兼容性尚未验证，请先备份。

<a id="en"></a>
## English

This is an **unofficial port of the core gameplay** of [Estrogen](https://github.com/MayaqqDev/Estrogen) and [Create: Estrogen](https://github.com/MayaqqDev/Create-Estrogen) to Minecraft Java Edition 26.3 on Fabric. Together, the two mods let you build a Create processing line, manufacture patches and dash in midair.

**v1.0.2 is a source release.** The GitHub source archive is not a mod. Upstream Estrogen reserves all rights to its original art and music. The build reads the required assets from pinned upstream revisions, verifies their hashes and generates two JARs locally. This repository does not distribute the original artwork, music, compiled mods or third-party dependencies.

**Upgrading from v1.0.1:** Stop the server and quit the game. Replace `createestrogen` `port.2` with `port.3` on both sides, keep `estrogen` `port.2`, then restart both. This update synchronizes recipe serializer IDs at login and prevents air from becoming the moth elytra repair material.

### Build and install

1. Install JDK 25, Gradle 9.9.3 and Python 3.11. Make sure `java`, `gradle` and `python` are on your PATH. Clone this repository or extract its source archive.
2. Download [Create Fly](https://www.curseforge.com/minecraft/mc-mods/create-fly/files) **6.0.9-3 for 26.3**. Create `addon/libs` and place the file at `addon/libs/create-fly-26.3-6.0.9-3.jar`.
3. Run the following from the repository root. The first build needs internet access. The script builds the core mod first, then the add-on, and runs both sets of offline checks.

```sh
python -m pip install Pillow
python build.py
```

4. Set up Minecraft **26.3** with Fabric Loader **0.20.1**. Close the game, remove previous copies of both mods and put these four files in the instance's `mods` directory. Keep just one copy of each dependency.

| Mod | Tested version / file |
| --- | --- |
| [Fabric API](https://modrinth.com/mod/fabric-api/versions) | `0.167.0+26.3` / `0.170.0+26.3` |
| [Create Fly](https://www.curseforge.com/minecraft/mc-mods/create-fly/files) | `create-fly-26.3-6.0.9-3.jar` from step 2 |
| Estrogen | `core/build/libs/estrogen-6.0.13+26.3.port.2.jar` |
| Create: Estrogen | `addon/build/libs/createestrogen-2.0.0+26.3.port.3.jar` |

### Getting started

- **Creative**: Look for the Estrogen and Create: Estrogen tabs on the inventory pages. Hold the Ponder key over the centrifuge to see how to power it and place the tanks.
- **Survival**: Use a glass bottle on an adult horse, then drain and filter the fluid in a mixer. Supply filtered horse urine from the tank below the centrifuge and leave the upper tank empty. Drive a small cogwheel from the side at **256 RPM** in either direction to produce 1 mB of liquid estrogen per tick.
- **Dash and patches**: Use a spout to fill a cookie with 250 mB of liquid estrogen. Eat the resulting pill, jump, release the jump key and press it again in midair to dash. Fill a patch and hold it in your off hand for a sustained effect.

This port uses vanilla equipment slots. The full dream mechanics, moth mobs, character rendering, configuration UI and some optional integrations are outside its scope. Back up existing worlds before trying the port. World upgrades and large modpacks have not been tested.

## 来源与许可 / Credits and licensing

原作者为 Mayaqq 及贡献者。本仓库的移植工作独立于上游项目。代码遵循 LGPL-3.0-or-later；该许可不涵盖 Estrogen 保留权利的原画和音乐。

Original projects by Mayaqq and contributors. This port is independent of upstream. The code is licensed under LGPL-3.0-or-later. That license does not cover Estrogen's reserved artwork or music.

- [Estrogen · 1.21.1-only · 3579885](https://github.com/MayaqqDev/Estrogen/tree/3579885250796dc2cbad82e3c0ea91a6d475ec2f) — [许可 / License](core/LICENSE)
- [Create: Estrogen · 1.21.1 · 571fca6](https://github.com/MayaqqDev/Create-Estrogen/tree/571fca640a9e81215be4aba8d0d7885e4efc5a1e) — [许可 / License](addon/LICENSE)
- [Create Fly](https://github.com/ZurrTum/Create-Fly) · [Fabric](https://fabricmc.net/) · [素材校验清单 / Asset manifest](tools/assets.json)

---

本项目的移植、性能优化、测试与文档编写由 ChatGPT 辅助完成。

This port, its performance optimizations, testing and documentation were completed with assistance from ChatGPT.
