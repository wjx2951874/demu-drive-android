# Demu 微盘 Android 客户端

`com.handemu.drive` · Miuix 风格 · 和服务端（`pan.handemu.com` / `drive.handemu.com`）共用一份空间。

## 能做什么

- 登录 / 注册 / 找回密码，账号跟 Demu 其他服务共用（独立启用，不占别的服务配额）
- 文件列表：真缩略图（服务端 320px WebP）、面包屑、搜索、排序、加星标
- 上传：小文件走服务端、大文件直传对象存储、同一文件秒传；上传队列带进度
- 文件夹、移动、复制、改名、删除（进回收站，10 天自动清理）
- 预览：图片 / 文本 / 音视频；图片先给抽样图再补原图
- 分享：有效期、下载次数、密码、流量归属四项手选，不设默认值
- 外部访问：WebDAV 应用专用密码，一次性显示
- 相册备份：最近 30 天新照片增量传到「相册备份」

## 界面结构（和 stamp 课程表、DemuConnect 同源）

```
AppShell  ← 最外层录制页面内容，悬浮胶囊画在录制层之外
 ├─ Scaffold  （每页自己的 Miuix 大标题顶栏，滚动时收起成小标题）
 │    ├─ 一级 Tab（只有三项，传输在正中）：文件 / 传输 / 我的
 │    └─ 二级页：最近 / 星标 / 回收站 / 设置 / 使用教程 / 我的分享 / 预览
 │         └─ 二级页收起底栏，返回是回上一层，不退出 App
 └─ FloatingBottomBar  ← 柔光玻璃 / 悬浮 / 默认 三态，设置里可切
```

- **底栏只有三项**，正中间是「传输」。最近、星标不占底栏，做成文件页顶部两颗小胶囊（和分组标题同一行的位置）；回收站不占 Tab，收进「设置 → 文件」里一行。
- 页面写法照 stamp 课程表：`Column(padding(innerPadding).verticalScroll(...).padding(...))`，分组标题用 `GroupTitle`（body2 / onBackground 0.5 / 左 16 上 16 下 8），卡片 `Card(fillMaxWidth)` 里放 `ArrowPreference` / `SwitchPreference` / 自绘双行。
- 顶栏右上「⋮」是课程表那种就地气泡（Miuix `OverlayListPopup`，贴右上角往下挂），不再是居中大框。
- 二级页按系统返回先回上一级，不直接退出 App；从设置点进回收站，返回还能回到设置。
- 主操作（上传、新建文件夹）常显在列表头右侧的小圆钮，不藏进抽屉。
- 列表行：44dp 缩略图/图标底 + 两行文字 + 右侧「…」，点开预览，长按出操作面板。
- 一级 Tab 页底部留 96dp 给悬浮胶囊；二级页收起底栏，只留 28dp。

## 构建

需要 JDK 21、Android SDK（compileSdk 37、build-tools 36）。

```bash
export JAVA_HOME=/path/to/jdk21
./gradlew :app:assembleRelease
```

签名参数写在 `local.properties`（不入库）：
`sdk.dir`、`demudrive.keystore`、`demudrive.storePassword`、`demudrive.keyAlias`、`demudrive.keyPassword`；
也可以用环境变量 `DEMUDRIVE_KEYSTORE` / `DEMUDRIVE_STORE_PASS` / `DEMUDRIVE_KEY_ALIAS` / `DEMUDRIVE_KEY_PASS` 覆盖。

minSdk 33（Miuix blur 要求），targetSdk 35。
