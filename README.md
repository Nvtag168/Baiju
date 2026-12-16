# 白驹 · 日记

> 如果今天只能留一个字，你会选哪个？

挑一个字留在字墙上，或写下几篇长短不一的日记。想把今天的心情留到明年，就给未来的自己写一封信。

v1.8.7.0 · versionCode 226 · `com.ren.baiju` · Android 8.0 及以上

## 日常使用

- **日记**支持自动保存和一天多篇。开启每日一篇后，跨日时会合并同一天的记录。
- **信件**可以写给未来的自己，也可以从记忆盲盒重读旧日记。
- **回望**收录往年今日、烦恼焚化炉、打脸日历和带照片及地点的记忆。
- **年谱和我的**展示年度书写记录、字墙和连续天数。

## 换签迁移

正文保存在手机 SQLite 数据库中，照片另存为文件。局域网同步需要另行运行兼容的电脑客户端。仓库只包含 Android 端。

1. 在旧版的「我的」设置中打开「局域网同步」，填写电脑地址和同步口令，选择「上传到电脑」。
2. 在电脑端核对最早和最新日记、每日一字、信件、记忆数量和照片能否打开。另存电脑端数据和原图。同步照片会压缩至最长边不超过 1600 像素。手机显示上传完成时也要核对照片。
3. 确认备份可用后再卸载旧版，安装新签名版。重新填写连接信息，选择「从电脑拉取」。新安装后不要先上传。
4. 核对日期、篇数和照片。若提示数据不完整，保留电脑副本并检查客户端导出格式。

从电脑拉取会替换本机日记、每日一字、信件、焚化炉和打脸日历，记忆按编号合并。拉取前保留最近五份本地 JSON，卸载应用会删除这些副本。

## 字体

Ma Shan Zheng 2.003 的版权和许可见 [SIL Open Font License 1.1](LICENSE-MaShanZheng.txt)。

## 构建与测试

使用 JDK 17、Android SDK 36 和仓库内的 Gradle Wrapper。配置 ANDROID_HOME 或在本机 local.properties 中指定 SDK 路径。

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest :app:lintDebug
./gradlew :app:assembleRelease
```

Windows 可用 `./gradlew.bat`。Debug 使用开发机调试签名。Release 默认生成未签名 APK。Windows 发布脚本 `./build.ps1` 使用 Build Tools 36.0.0，需配置 ANDROID_HOME 和指向仓库外目录的 ANDROID_SIGNING_DIR。脚本读取 `baiju.p12`（别名 release）和 `baiju.pass`，签名、验签后将 APK 和 SHA-256 校验值写入 release 目录。

本版起使用独立发布签名，无法直接覆盖旧签名版。卸载会清除本地数据。后续更新请使用同一发布签名。

---

灰风停的 Android 工具箱　**白驹** · [砚台](https://github.com/Nvtag168/Yantai) · [攻玉](https://github.com/Nvtag168/Gongyu) · [起居](https://github.com/Nvtag168/Qiju) · [度衡](https://github.com/Nvtag168/Duheng)
