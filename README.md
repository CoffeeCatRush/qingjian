# 轻减（QingJian）

给肥胖人群的日常减重管理工具：记体重、算热量、拍照/文字让 AI 估算一餐热量、看热量缺口、给当日建议，并提醒吃药 / 维 C / 喝水 / 称重。

提供两种形态：**Android App** 和 **单文件网页版**。数据全部存在本机，无账号、无广告、无统计 SDK。

> ⚠️ 本项目只做生活习惯管理，不构成医疗建议；用药与剂量请遵医嘱。

## 功能

- **首次引导**：昵称、性别、年龄、身高、当前体重、目标体重、活动水平；不预置任何示例数据
- **今日首页**：每日热量预算、已摄入 / 运动消耗 / 热量缺口、饮食记录列表、饮水打卡、今日建议
- **记一餐**
  - 拍照识别：拍照后由 AI（通义千问 VL）估算菜名、份量、热量与三大营养素，可调份量再入账
  - 文字识别：忘拍照时直接输入描述（如「一碗牛肉面加蛋」），热量同样由 AI 估算，不需手填
  - 所有饮食记录（名称 / 时间 / 热量 / 碳水 / 蛋白质 / 脂肪）可修改、可删除
- **体重趋势**：BMR / TDEE、体重曲线与趋势、近 8 周热量缺口；历史体重可修改、可删除
- **提醒**：用药、维生素、喝水、称重等每日定时提醒（Android 用本地通知；网页版用系统通知 / 站内提醒），可增删改时间
- **我的**：档案编辑（含当前体重）、AI 服务设置（Key / Base URL / 模型，可一键测试连接）、数据导出
- **数据修正**：今日饮水、今日运动消耗、填错的体重/饮食都可改

## 快速开始

### 网页版（电脑上直接用）

任选其一：

- 双击 `start-qingjian-web.bat`（需要 Node.js；没有 Node 时会直接尝试打开 html）
- 或执行 `node serve-qingjian.js`，然后访问 http://127.0.0.1:8765/
- 也可以直接双击 `qingjian-web.html`（存储为浏览器 localStorage）

首次打开会先让你填个人信息，之后到「我的」填百炼 API Key 并点「测试连接」。

### Android 版

1. 安装 `QingJian-0.1.2-debug.apk`（或在 Releases 下载）
2. 首次启动完成引导页；然后到「我的 → 拍照识别设置」填百炼 API Key 和模型，点「测试连接」再保存
3. 需要授予相机 / 通知 / 精确闹钟等权限（用于拍照识别与定时提醒）
4. 更新：进入「我的 → 关于」点「检查更新」，发现新版本会从 GitHub Releases 下载并调起系统安装（首次会请求「允许安装未知应用」权限）。以后发布新版本，旧版 App 内直接升级即可，无需重新传安装包

## AI 配置

默认走阿里云百炼的 OpenAI 兼容接口：

| 项 | 值 |
|---|---|
| Base URL | `https://dashscope.aliyuncs.com/compatible-mode/v1` |
| 模型 | `qwen3-vl-flash`（快、便宜），可换 `qwen3-vl-plus`（更准） |
| API Key | 在阿里云百炼控制台 → API-KEY 创建；只保存在本机 |

> 必须使用国内站 `dashscope.aliyuncs.com`，国际站预设不可用。Key 不保存在仓库里，请勿把自己的 Key 提交上来。

## 自行构建 Android 版

环境要求：

- JDK 17 及以上（工程 Kotlin 工具链为 17，JDK 21 可编）
- Android SDK：compileSdk 37，build-tools 37.0.0
- Gradle 9.9.4（本仓库未带 wrapper，需自备）
- 仓库源已配置阿里云 / 腾讯镜像，国内可直接拉依赖

构建：

```bash
cd fatloss-android
gradle :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

本仓库 `rebuild-qingjian-apk.bat` 是一键脚本，但里面写死了开发机上的工具链路径（`D:/android-tools/...`），换机器请先改成自己的 JDK / Gradle / SDK 路径。

## 目录结构

```
qingjian-web.html            网页版（单文件，HTML + CSS + JS，localStorage）
serve-qingjian.js            网页版本地静态服务器（默认端口 8765）
start-qingjian-web.bat       网页版一键启动（Windows）
fatloss-app-prototype.html   早期 UI 原型（仅供对照设计）
fatloss-android/             Android 工程（Kotlin + Jetpack Compose）
  app/src/main/java/com/jarvis/fatloss/
    MainActivity.kt          入口与导航、拍照/文字记餐流程
    Onboarding.kt            首次使用引导
    HomeScreen.kt            首页（预算、缺口、饮食、饮水、建议）
    TrendScreen.kt           体重趋势、BMR/TDEE、缺口柱状图
    RemindScreen.kt          提醒列表与编辑
    MeScreen.kt              档案、AI 设置、导出
    CaptureOverlay.kt        拍照/选图/结果确认/文字记餐弹窗
    Ai.kt                    百炼接口调用与结果解析
    State.kt                 本地状态模型、序列化与持久化
    Reminders.kt             闹钟调度与通知接收
    Update.kt                检查更新（读 GitHub 最新 Release、下载 APK）
    UpdateDialog.kt          更新弹窗（版本说明、下载进度、安装权限）
    Ui.kt                    主题与通用组件
QingJian-0.1.2-debug.apk     当前调试构建产物
```

## 数据与隐私

- 档案、体重、饮食、偏好只保存在本机（Android：应用私有 SharedPreferences；网页：浏览器 localStorage）
- 拍照或文字识别的请求会发往你自己配置的 AI 服务（默认阿里云百炼），照片压缩后上传，不落盘保存
- 提醒全部为本地通知，不联网推送
- 无广告、无埋点

## 版本说明

- **v0.1.2**：应用内检查更新
  - 「我的 → 关于」新增「检查更新」：读取 GitHub 仓库最新 Release，对比版本号；有新版可显示更新说明、下载 APK 并直接调起系统安装
  - 进入「我的」页会自动静默检查一次，发现新版本在「关于」卡片显示提示标签
  - 首次安装需要授予「允许安装未知应用」权限，授权返回后自动继续；升级不清除本机数据
- **v0.1.1**：修复提醒
  - Android：任意提醒点开即可改名称 / 图标 / 多个时间 / 备注（系统时间选择器，可增删多个时间）；新增通知权限与「精准闹钟」状态提示及一键去开启；新增提醒后即时重新排程
  - 网页版：提醒改为弹窗内可视化时间选择（添加 / 删除多个时间）；到点检测改为时间窗补发，后台标签页被浏览器节流也不再错过整分钟；明确提示网页需保持打开
- **v0.1.0**：首个可用版本。Android + 网页版双端，支持拍照/文字 AI 算热量、体重趋势、热量缺口、饮水、提醒、数据修改、API 连接测试
- `QingJian-0.1.2-debug.apk` 为 debug 签名，适合自用和测试；长期分发请自行用正式签名构建 release

## 许可

本项目基于 [MIT License](LICENSE) 开源，可自由使用、修改与分发，请保留版权声明。
