# Orbit-Next

[Orbit](https://github.com/PianoEthan/Orbit) 的 fork，面向 Wear OS 的哔哩哔哩第三方客户端。

> [!NOTE]
> 本 fork 为 **AI 辅助维护**，只在上游基础上做适配与修正，不保证稳定性。发现问题请提 issue。

- 上游：[PianoEthan/Orbit](https://github.com/PianoEthan/Orbit)（GPL-3.0）
- 本仓库：[HFWY-WATCH/Orbit-Next](https://github.com/HFWY-WATCH/Orbit-Next)
- Gitee 镜像：[hefengwanye/orbit-next](https://gitee.com/hefengwanye/orbit-next)

## 构建

```bash
git submodule sync --recursive
git submodule update --init --recursive
./gradlew :app:assembleFullRelease
```

产物在 `app/build/outputs/apk/full/release/`，要发版的那颗是 `*-universal-release.apk`。

## 许可证

沿用上游 [GNU General Public License v3.0](LICENSE)。
