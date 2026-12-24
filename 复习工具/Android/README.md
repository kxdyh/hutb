# 商大期末整卷练习 Android · 源码审阅

这是独立 Android WebView 客户端的可审阅源码。保留自制图标、原有定制 UI、四栏导航、课程/原卷、客观题和主观题筛选、错题、收藏及进度。

当前仅含源码，不附待审核题库、原始试卷或签名材料。默认 app/banks.js、app/papers.js、app/papers.json 为纯空数组占位，待资料授权确认后才能接入可分发数据。空壳仅用于审阅代码和构建，不代表已有可公开发行题库。

## 环境与构建
- JDK 17 或更新版本。
- Android SDK 平台 36，Build Tools 36.0.0。
- 使用 Android SDK 提供的 AAPT2、javac、D8、zipalign、apksigner；无需下载第三方应用依赖。
- 安装 SDK 并配置 ANDROID_HOME / JAVA_HOME 后，在 PowerShell 运行：
    .\android\build.ps1 -AssetDir .\app -OutputApk .\release\HUTB-Study.apk -Sdk $env:ANDROID_HOME -Jdk $env:JAVA_HOME
  本地签名产生的 .signing 与 build 目录由 .gitignore 排除，绝不可提交。未配置环境变量时可显式传入本机 SDK 和 JDK 目录。

## 接入资料与权限
- banks.js 设置 window.BANKS，数组元素是课程题库，含 id、name、chapters、questions；每题使用稳定 id、paperId、question、type、options、answer、answerStatus、source、autoGradeAllowed 等字段。原资料答案与非官方参考、待核答案必须分别标示。
- papers.js 设置 window.PAPERS；papers.json 为同一原卷索引，以原卷 paperId、课程、标题、相对路径、来源、文件格式及 SHA-256 对齐。不要在资料索引中填入私人本机绝对路径。
- 文件权限仅通过系统文件选择器授予只读 URI，按 SHA-256 校验后由系统查看器打开。无需网络或广泛存储权限。公开链接仅在用户明确点击后交由系统浏览器打开。
- 原卷、真题、答案和图片的分发资格需要分别核对；无授权内容不附 APK 或公开数据。

## 验证
已保留原 UI 布局、控件、样式和图标；本轮仅精简23处非必要说明。已验证 Java 编译、离线签名、APK 权限以及 VM 的文案、判分、存档、题型筛选回归；手机实机仍须另行验证。
许可状态详见 LICENSE_CHECK.md，未完成确认之前不应宣称开放许可或发布含未授权素材的版本。