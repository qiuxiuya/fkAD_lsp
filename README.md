# 京东净化（JDClean）— 京东底部导航分区隐藏 LSPosed 模块

针对京东 `com.jingdong.app.mall`（分析样本：`16.2.85` / `versionCode 103215`，`targetSdk 36`）的 LSPosed 模块：  
静态作用域仅声明 **京东**，用于隐藏底部一级分区：**特价 / 首页 / 秒送 / 新品**，并支持隐藏对应分区的角标、红点。

## 逆向结论（Hook 点来源）

对 `.apk/JD.apk` 使用 apktool 反编译（APKiD 显示 DexGuard + 多 dex；关键导航类未混淆）后定位到：

| 逆向目标 | 位置 | 说明 |
| --- | --- | --- |
| 一级导航容器 | `com.jingdong.common.unification.navigationbar.newbar.NavigationGroup` | `setNavigationButton(List<NavigationButton>, INavigationShow, Activity)` 接收完整分区按钮列表，内部 `initButtons()` 逐个 `addView` 并按 `buttons.size()` 均分宽度 |
| 导航按钮 | `...newbar.NavigationButton` | `getLabel()` 返回分区标题；`getNavigationInfo()` 中的 `NavigationInfo.labelName` / `functionId` 来自服务端配置；`getNavigationId()` 为内置分区 ID |
| 角标/红点 | `...newbar.RedPointView`（`AiRedPointView` 继承它） | 通过 `showRedPoint(boolean)`、`setShowRedPoint(boolean)`、`onVisibilityChanged` 控制显示 |
| 两套导航栏实现 | `refactor/view/d`（普通）、`refactor/view/m` / `AiNavigationGroup`（AI 导航） | 最终都调用 `NavigationGroup.setNavigationButton(...)`，因此只 Hook 父类即可同时覆盖 |
| 内置分区 ID | `NavigationConstants` | `0=index首页`、`8=new新品`、`10=newh5新品`、`4=home我的`（注意 `functionId=home` 实际是「我的」，不是首页） |

Hook 逻辑（[`XposedEntry.java`](app/src/main/java/com/zoo/jdclean/XposedEntry.java)）：

1. 在 `NavigationGroup.setNavigationButton` 的 `before` 阶段读取模块配置，按标题/`labelName`/`functionId`/`navigationId` 识别四个分区并过滤掉开启隐藏的 `NavigationButton`；
2. 将过滤后的列表作为新参数传回，`initButtons()` 使用剩余按钮重建并自动重排宽度；
3. 防止四个分区全部隐藏导致底部栏空白：若全部命中则保留第一个按钮；
4. 记录开启「隐藏角标」分区的 `RedPointView` 实例，Hook `RedPointView.showRedPoint` / `setShowRedPoint` / `onVisibilityChanged` 强制隐藏；
5. 配置通过 `XSharedPreferences` 读取，500ms 节流 `reload()`；修改开关后重启京东（或重新进入主页）生效；
6. 日志 TAG 为 `[JDClean]`，会输出每个按钮的 `{label=, navLabel=, functionId=, id=}` 与匹配结果，便于新版本核对。

> 分区标题来自服务端下发，默认文字均为中文；识别规则对 `京东特价`、`京东秒送` 等带前缀文案同样生效，并保留 `functionId`/`navigationId` 兜底。

## UI

[`MainActivity.java`](app/src/main/java/com/zoo/jdclean/MainActivity.java) 为纯原生 View 实现（无 AndroidX 依赖，支持深色模式与 Android 15 边到边 insets）：

- 顶部：应用图标、**APP 名称「京东净化」**，下方小字显示包名 **`com.jingdong.app.mall`**，以及 `LSPosed 模块 · 静态作用域：京东` 徽标和模块版本；
- 总开关：`启用模块`（关闭后所有规则失效）；
- 分区隐藏（按一级分区排列）：**特价 / 首页 / 秒送 / 新品**
  - 主开关：`隐藏该分区`（从底部导航栏移除并重排）
  - 二级选项：`隐藏角标 / 红点`（仅隐藏该分区上的红点与数字角标）
- 通用：`隐藏全部角标`；
- 关于与重启提示。

开关状态实时写入 `SharedPreferences`（`jdclean_settings`），Hook 端自动读取。

## 模块声明

- `AndroidManifest.xml`：
  - `xposedmodule=true`、`xposeddescription`、`xposedminversion=93`
  - `xposedscope=@array/xposed_scope`（**静态工作域**）
- `res/values/arrays.xml`：`xposed_scope = ["com.jingdong.app.mall"]`
- `assets/xposed_init`：`com.zoo.jdclean.XposedEntry`
- `META-INF/xposed/scope.list`：`com.jingdong.app.mall`

## 本地构建

环境：JDK 17、Android SDK Platform 35 / Build-Tools 35.0.0。

```sh
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleRelease -PversionName=1.0.0
# 产物：app/build/outputs/apk/release/app-release.apk
```

`versionName` 通过 `-PversionName=x.y.z`（或环境变量 `VERSION_NAME`）注入；`versionCode` 默认按 `major*10000+minor*100+patch` 计算，也可用 `-PversionCode=` 覆盖。

## GitHub Actions

工作流：[`.github/workflows/build.yml`](.github/workflows/build.yml)

支持两种版本号来源：

1. **手动传入**：Actions → `Build LSPosed Module` → `Run workflow`，填写 `version`（如 `1.2.3`）即构建并创建 GitHub Release；**不填写版本号时只构建并上传 artifact，不会发版**；
2. **推送 tag 自动识别**：
   ```sh
   git tag v1.2.3
   git push origin v1.2.3
   ```
   自动取 `v1.2.3` → `1.2.3`，构建并创建 GitHub Release，产物 `JDClean-1.2.3.apk`。

其它规则：

- 推送到 `main` / `master` 或 PR：自动构建并上传 artifact（版本号取最近 tag，没有则为 `1.0.0`），不创建 Release；
- 只有手动填写了 `version` 或推送 `v*` tag 时才会发版（`steps.ver.outputs.release == 'true'`）。

### 签名

- 可选签名：在仓库 Secrets 配置 `KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD` 即可使用自有签名；未配置时使用 CI 自动生成的 debug key 签名（可正常安装，但后续升级建议固定签名）。
- 本地也可放在仓库根目录 `keystore.properties`（已加入 `.gitignore`）：

```properties
storeFile=/absolute/path/release.jks
storePassword=***
keyAlias=***
keyPassword=***
```

### Android SDK

Workflow 直接使用 GitHub Runner 预装的 Android SDK（`/usr/local/lib/android/sdk`），并通过其中的 `sdkmanager` 安装 `platforms;android-35` 与 `build-tools;35.0.0`，不依赖已损坏的 `android-actions/setup-android@v3`（其内部调用已废弃的 `sdkmanager tools` 会报错）。

## 安装与使用

1. 安装构建出的 APK，在 LSPosed 管理器中启用「京东净化」；
2. 静态作用域已声明为 `com.jingdong.app.mall`，如需可手动确认勾选京东；
3. 打开模块设置，按需开启 `特价 / 首页 / 秒送 / 新品` 的隐藏开关与角标开关；
4. 强行停止并重新打开京东，底部导航栏即按配置隐藏并自动重排；
5. 若新版本京东调整了导航实现，可在 LSPosed 日志中搜索 `[JDClean]` 查看按钮匹配详情。
