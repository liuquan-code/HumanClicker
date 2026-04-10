# 类人连点（HumanClicker）— 打包流程与代码说明

## 一、环境要求

- **JDK 17**
- **Android SDK**（建议通过 Android Studio 安装）
- **Android Studio Hedgehog (2023.1.1)** 或更新版本（推荐，可自动处理 Gradle Wrapper与 SDK 路径）

---

## 二、获取工程与首次打开

1. 工程根目录：`HumanClicker/`（与 `settings.gradle.kts` 同级）。
2. 用 **Android Studio**选 **Open**，指向 `HumanClicker` 文件夹。
3. 若项目里还没有 `gradlew` / `gradle-wrapper.jar`：**直接用 Android Studio 打开工程**，同步 Gradle 时 IDE 会生成 Wrapper；或在本机已安装 Gradle 时于项目根目录执行：
   ```bash
   gradle wrapper --gradle-version 8.2
   ```
4. 首次同步后，AS 会生成或提示配置 `local.properties`中的 `sdk.dir=...`（请勿提交含本机绝对路径的 `local.properties` 到公共仓库，除非团队约定）。

---

## 三、打包 / 安装流程

### 调试包（Debug APK）

在工程根目录 `HumanClicker`下：

```bash
# Windows（需先有 gradlew.bat）
.\gradlew.bat :app:assembleDebug```

产物路径：

```text
app/build/outputs/apk/debug/app-debug.apk
```

安装到已开启 USB 调试的手机：

```bash
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

### 发布包（Release APK，需签名）

1. 在 Android Studio：**Build → Generate Signed Bundle / APK**，按向导创建 keystore 并选择 **release**。
2. 或在 `app/build.gradle.kts` 中配置 `signingConfigs` 后执行：

```bash
.\gradlew.bat :app:assembleRelease
```

产物路径：

```text
app/build/outputs/apk/release/app-release.apk
```

---

## 四、使用说明（与权限）

1. 首次进入完成 **引导页**：开启本应用的 **无障碍服务**；按需开启 **悬浮窗（显示在其他应用上层）**。
2. 在主页 **新建/编辑方案**，选择模式：
   - **固定点**：单坐标连点。
   - **多点循环**：多行 `x,y`循环点击。
   - **区域随机**：矩形内随机点。
3. 设置 **间隔分布**（正态 / 三角）、**按压时长**、**长停顿 / 少点 / 多点** 等概率参数。
4. 选中方案后点 **开始**；**停止** 带对话框确认。
5. **显示悬浮球**：以前台通知 + 悬浮窗方式控制启停；若开启「停止需二次点击悬浮球」，运行中需 **连点两次** 才停止（防误触）。

---

## 五、代码结构说明| 路径 | 职责 |
|------|------|
| `app/src/main/java/.../domain/` | 纯逻辑：`ClickProfile`配置模型、`ClickScheduler` 间隔与行为随机、`Point` |
| `app/src/main/java/.../data/` | `ProfileStore` + `ProfileRepository`（DataStore + kotlinx.serialization JSON） |
| `app/src/main/java/.../service/AutoClickAccessibilityService.kt` | 无障碍服务：`GestureDescription` 执行点击，协程调度 |
| `app/src/main/java/.../service/OverlayBallService.kt` | 前台服务 + `WindowManager` 悬浮球、二次确认停止 |
| `app/src/main/java/.../service/ClickSession.kt` | 跨组件暂存：待启动方案、`activeProfile` |
| `app/src/main/java/.../util/Permissions.kt` | 无障碍是否开启、悬浮窗权限、跳转系统设置 |
| `app/src/main/java/.../ui/ProfileEditorParser.kt` | 多点文本解析/格式化 |
| `MainActivity.kt` | Compose UI：引导、主页、方案编辑 |
| `MainViewModel.kt` | 读写 DataStore、选中方案 |
| `HumanClickerApp.kt` | `Application`，持有 `ProfileRepository` |
| `app/src/main/res/xml/accessibility_service_config.xml` | 无障碍服务元数据（`canPerformGestures`等） |

---

## 六、合规与风险说明

- 本工具仅供 **个人合法用途**；可能违反部分应用用户协议或触发风控，请自行评估。
- **无法保证**「完全不被检测」；类人化仅降低机械规律性。

---

## 七、常见问题

- **无障碍已开但仍提示未连接**：尝试在系统设置里关闭再开启该无障碍服务，或重启应用。
- **Android 14+ 通知**：需授予 **通知权限**；悬浮球依赖 **前台服务**（`specialUse` 类型已在清单中声明）。
- **点击位置不准**：检查坐标是否包含状态栏/导航栏；部分机型分辨率与逻辑像素需自行校准。
