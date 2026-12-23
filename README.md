# ADTools — 多应用 LSPosed 工具箱（当前支持京东）

ADTools 是一个基于 **LSPosed 现代 API（libxposed 101）** 的多应用工具箱。当前内置京东（`com.jingdong.app.mall`，分析样本 `16.2.85` / `103215`）功能：隐藏底部一级分区 **特价 / 首页 / 秒送 / 新品**，并支持隐藏分区角标、红点。后续接入其他软件时，只需在 `scope.list` 增加包名，并在 [`XposedEntry`](app/src/main/java/com/zoo/adtools/XposedEntry.java) 的 `onPackageReady` 中按包名分发即可。

## 为什么之前不生效 / 本次重写要点

按 LSPosed 最新文档（现代 Xposed API，[Develop Xposed Modules Using Modern Xposed API](https://github.com/LSPosed/LSPosed/wiki/Develop-Xposed-Modules-Using-Modern-Xposed-API)）重写：

1. **现代模块声明**：移除旧的 `assets/xposed_init`、`xposedmodule` / `xposedscope` 元数据与 `arrays.xml`；改用：
   - `META-INF/xposed/java_init.list`：`com.zoo.adtools.XposedEntry`
   - `META-INF/xposed/scope.list`：`com.jingdong.app.mall`
   - `META-INF/xposed/module.prop`：`minApiVersion=101`、`targetApiVersion=101`、`staticScope=true`
   - 模块名称使用 `AndroidManifest.xml` 的 `android:label="@string/app_name"`，描述使用 `android:description="@string/xposed_description"`
2. **配置同步改用 Remote Preferences**：废弃旧的 `XSharedPreferences` 文件读取方式，模块 App 通过 `libxposed/service` 的 `XposedServiceHelper` 获取 `XposedService`，使用 `service.getRemotePreferences("adtools_settings")` 写入；Hook 端通过 `XposedModule.getRemotePreferences("adtools_settings")` 读取，数据由 LSPosed 框架持久化并同步，避免 Android 11+ 跨进程文件不可读导致「开关打开了但 Hook 读到默认值」的问题。
3. **Hook 改为现代拦截器链**：`hook(method).intercept(chain -> ...)`，移除对 `XposedHelpers` 的依赖，反射逻辑自行实现；`ExceptionMode.PROTECTIVE` 防止 Hook 异常影响京东。
4. **增强日志**：LSPosed 日志中过滤 `ADTools` 可看到 `onModuleLoaded`、`onPackageReady`、当前配置、每个底部按钮的 `{label, navLabel, fid, id}` 与匹配分区结果，便于核对版本差异。
5. **补充识别规则**：在原有 `labelName` / `functionId` / `navigationId` 基础上，额外读取 `NavigationButton.label`、`cutLabelName`、`tabNameSelected`、`getTabText()` 文本，并扩展 `functionId` 匹配词；保留「全部隐藏时至少保留第一个按钮」保护。

> 如果更新后仍不生效，请先确认 LSPosed 日志中出现 `ADTools onPackageReady pkg=com.jingdong.app.mall`：
> - 没有该行：模块未加载/未启用/未勾选京东作用域/未重启京东；
> - 有该行但没有 `hooked ...setNavigationButton`：京东版本类/方法名变化，日志会给出异常；
> - 有 `buttons: ...` 日志：贴出即可按实际 `label/fid/id` 精确适配。

## 逆向结论（Hook 点来源）

对 `.apk/JD.apk` 使用 apktool 反编译（APKiD 显示 DexGuard + 多 dex；关键导航类未混淆）：

| 逆向目标 | 位置 | 说明 |
| --- | --- | --- |
| 一级导航容器 | `com.jingdong.common.unification.navigationbar.newbar.NavigationGroup` | `setNavigationButton(List<NavigationButton>, INavigationShow, Activity)` 接收分区按钮列表，内部 `initButtons()` 逐个 `addView` 并按按钮数均分宽度 |
| 导航按钮 | `...newbar.NavigationButton` | `getLabel()` 为分区标题；`NavigationInfo.labelName` / `functionId` 来自服务端；`getNavigationId()` 为内置分区 ID |
| 角标/红点 | `...newbar.RedPointView`（`AiRedPointView` 继承） | 通过 `showRedPoint(boolean)`、`setShowRedPoint(boolean)`、`onVisibilityChanged` 控制显示 |
| 两套导航栏 | `refactor/view/d`（普通）、`refactor/view/m` / `AiNavigationGroup`（AI 导航） | 最终都调用 `NavigationGroup.setNavigationButton(...)`，Hook 父类即可覆盖 |
| 内置分区 ID | `NavigationConstants` | `0=index首页`、`8=new新品`、`10=newh5新品`、`4=home我的`（`functionId=home` 实际是「我的」） |

## UI

- **首页 [`MainActivity`](app/src/main/java/com/zoo/adtools/MainActivity.java)**：顶部应用名 **ADTools** + 副标题 + LSPosed 服务连接状态；应用列表按「应用名称 + 下方小字包名」展示，当前只有 **京东 / com.jingdong.app.mall**，点击进入二级设置页；后续可继续添加软件卡片。
- **京东设置页 [`JdSettingsActivity`](app/src/main/java/com/zoo/adtools/JdSettingsActivity.java)**：
  - 总开关：`启用模块`
  - 分区隐藏（按一级分区排列）：**特价 / 首页 / 秒送 / 新品**
    - 主开关：`隐藏该分区`
    - 二级选项：`隐藏角标 / 红点`（仅隐藏该分区的红点与数字角标）
  - 通用：`隐藏全部角标`
- 纯原生 View 实现（无 AndroidX UI 依赖），支持深色模式与 Android 15 边到边 insets；设置变化通过 `XposedService` 写入 Remote Preferences，Hook 端自动重新读取。

## 模块声明（现代 API）

```
app/src/main/resources/META-INF/xposed/java_init.list   -> com.zoo.adtools.XposedEntry
app/src/main/resources/META-INF/xposed/scope.list       -> com.jingdong.app.mall
app/src/main/resources/META-INF/xposed/module.prop      -> minApiVersion=101 / targetApiVersion=101 / staticScope=true
```

`AndroidManifest.xml`：
```xml
<application
    android:name=".AdToolsApp"
    android:label="@string/app_name"
    android:description="@string/xposed_description" ...>
```

`AdToolsApp` 通过 `XposedServiceHelper` 连接 LSPosed 服务；`AdToolsApp.getPrefs()` 优先返回 Remote Preferences，服务未连接时回退本地偏好用于预览，连接后自动迁移。

## 本地构建

环境：JDK 17、Android SDK Platform 36 / Build-Tools 36.0.0。

```sh
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleRelease -PversionName=1.0.0
# 产物：app/build/outputs/apk/release/app-release.apk
```

依赖：
```kotlin
compileOnly("io.github.libxposed:api:101.0.1")
implementation("io.github.libxposed:service:101.0.0")
```

`versionName` 通过 `-PversionName=x.y.z`（或 `VERSION_NAME`）注入；`versionCode` 默认按 `major*10000+minor*100+patch` 计算，可 `-PversionCode=` 覆盖。

## GitHub Actions

工作流：[`.github/workflows/build.yml`](.github/workflows/build.yml)

- **手动传入**：Actions → `Build LSPosed Module` → `Run workflow`，填写 `version`（如 `1.2.3`）即构建并发版；**不填版本号只构建并上传 artifact，不发版**；
- **推送 tag**：`git tag v1.2.3 && git push origin v1.2.3` 自动识别 `v1.2.3` → `1.2.3`，构建并发版，产物 `ADTools-1.2.3.apk`；
- push 到 `main/master` 或 PR：只构建上传 artifact，不发版；
- SDK：使用 Runner 预装 Android SDK，通过 `sdkmanager` 安装 `platforms;android-36` 与 `build-tools;36.0.0`；
- 签名：可选 Secrets `KEYSTORE_BASE64` / `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD`，未配置时使用 debug 签名。

## 安装与使用

1. 安装 ADTools APK，在 LSPosed 管理器中启用「ADTools」；
2. 静态作用域已固定为 `com.jingdong.app.mall`（`staticScope=true`）；
3. 打开 ADTools，确认「LSPosed 服务已连接」，点击「京东」进入设置，开启需要的分区/角标开关；
4. 强行停止并重新打开京东（若京东此前已在运行，配置可被重新读取，但建议重启以确保导航栏重建）；
5. 如需排查，在 LSPosed 日志中搜索 `ADTools`。
