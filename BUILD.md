# 轻点助手 LiveTap 1.1 · 构建与核对

仅想使用时可直接[下载已签名的 Android 版 APK](https://github.com/qingfenglab/LiveTap/releases/download/v1.1.0-beta.1/LiveTap-1.1.apk)。请先确认适配范围和授权说明，再决定是否安装。

## 从源码构建

准备 JDK 17、Gradle 8.10.2、Android SDK Platform 35 和 Build-Tools 35.0.0。将 `JAVA_HOME`、`ANDROID_HOME` 分别指向 JDK 和 Android SDK，并把 Gradle 的 bin 目录加入 PATH。

在含有 `settings.gradle` 的目录运行以下命令。首次构建需要联网获取 Android Gradle Plugin 8.8.2 及测试依赖，应用本身不申请联网权限。

```shell
gradle testReleaseUnitTest lintRelease assembleDebug
```

在 `build/outputs/apk/debug/` 找到调试包。运行 `gradle assembleRelease` 可构建未签名的发布包。自行构建的调试包与上方正式下载的 APK 签名不同，不能直接覆盖安装。这里不包含发布签名密钥。

## 先读这几处

- [应用清单](src/main/AndroidManifest.xml) 和 [服务配置](src/main/res/xml/tap_service.xml) 列出适配的客户端、服务能力和权限。无障碍权限可读取窗口内容、模拟触碰，请仅在理解并信任时开启。
- [WindowGuard.java](src/main/java/dev/livetap/helper/WindowGuard.java) 检查前台窗口和点击位置。[TapService.java](src/main/java/dev/livetap/helper/TapService.java) 负责模拟触碰。助手无法判断直播是否结束，也不能保证每次触碰都计入点赞。
- [TapOptions.java](src/main/java/dev/livetap/helper/TapOptions.java) 和 [MainActivity.java](src/main/java/dev/livetap/helper/MainActivity.java) 负责间隔、定时与设置界面。[TapRunTest.java](src/test/java/dev/livetap/helper/TapRunTest.java) 是本地单元测试。

## 版本核对

1.1 安装包 `LiveTap-1.1.apk` 的 SHA-256 为 `cef212fc3e287398a0ce2c0407a07bb7bc7d02cb2dcca5a48d3fbbce22880a37`。

本次用公开的源码重新构建，逐项核对了 1.1 安装包里的 `classes.dex`、`AndroidManifest.xml`、`resources.arsc` 和两份编译后 XML，内容一致。签名和打包元数据不在此比较范围内。源码公开便于自行核对，不能替代对权限与使用风险的判断。
