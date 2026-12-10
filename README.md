# OpenBrush Spatial · 在空气中作画

**PICO 开发者大赛参赛作品 · PICO Space Pro**

用指尖在房间里画出立体笔触，把完成的作品收进一本可以展开的空间书立。

![参赛概念海报](https://github.com/kudoalbus/openbrush-spatial-source-review/releases/download/pico-contest-2026-12/OpenBrush-Spatial-PICO-2560x1440.jpg)

抬起左手，掌心就是调色板；翻过手，手背上是笔刷册。右手可以在空中画出有颜色、有粗细的三维线条，也可以擦掉或重新着色其中一小段。除了自由创作，用户还可以打开已有的 Open Brush 画作和三维模型，将多件作品并排摆放，逐一旋转、缩放，或把作品放进书本造型的微缩展台，点开展示。

**内容标签**　空间绘画、三维创作、混合现实、手势交互、数字艺术、空间展览

## 评委从哪里开始

| 想了解的功能 | 源码 |
| --- | --- |
| 掌心调色板、手背笔刷册、绘画输入 | [Studio](pico/app/src/main/java/com/openbrush/picoviewer/ui/studio/) |
| 笔画历史、局部擦除与上色 | [Drawing](pico/app/src/main/java/com/openbrush/picoviewer/domain/drawing/) |
| TILT 解析和模型查看器 | [TiltReader](pico/app/src/main/java/com/openbrush/picoviewer/data/TiltReader.kt) · [Viewer](pico/app/src/main/java/com/openbrush/picoviewer/ui/viewer/) |
| 书立的收纳、展开和空间摆放 | [Book Nook](pico/app/src/main/java/com/openbrush/picoviewer/ui/nook/) |

本参赛源码快照从 PICO 开发提交 `01be73236316bd40e64b341afd3d4d6b903462c3` 提取了 93 个 Kotlin 实现文件，供在线审阅。快照省略了 SDK、工程模板、第三方笔刷图像、模型及二进制文件，不能独立构建安装包。完整工程已构建 arm64 APK 并通过 190 项 JVM 测试。PICO 6.1 模拟器通过文件选择器打开了 201,000 个控制点的 TILT，模型报告 401,598 个三角面，并验证了缩放、位置还原和菜单收起与恢复。真机手势、摆放精度及大型作品性能待验收。海报为概念插画。

本项目独立开发，感谢 [Open Brush](https://github.com/icosa-foundation/open-brush)、[Open Brush Toolkit](https://github.com/icosa-foundation/open-brush-toolkit) 和 Tilt Brush 的作者与贡献者。项目新增源代码采用 [Apache-2.0](LICENSE)。第三方代码沿用其版权声明，详见 [NOTICE](pico/NOTICE) 与[素材说明](docs/ASSETS.md)。
