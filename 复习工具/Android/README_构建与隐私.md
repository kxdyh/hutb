# 商大期末整卷练习 · Android 本机审核版

## 当前交付状态
- 只供用户本机审阅。题目和原始资料的著作权、来源及隐私信息尚待复核，严禁自行提交、发布、分享私有 APK、原件或 private-assets。
- 冻结母本：统一题库_本机审核版.json，SHA-256 1ca703c7029bb1f5d9b0e334ce431e3d2e0567f142e2be9ebb3f3039f801b956。6314 题，28 个交互课库，130 个独立资料入口（78 上游、52 本地）。
- 保留自制图标以及原四栏题库、错题、收藏、进度；新增课程、原卷、客观题/主观题快捷筛选。原卷和练习题不是同一覆盖率，不可靠的答案不自动判分。
- APK 未装入全量原卷：资料总 435892287 字节（416 MiB），其中一份 PDF 约 328 MB，避免重复打包。
- 支持 Android 6+（API 23），目标 36。Android 无 INTERNET、READ_EXTERNAL_STORAGE、MANAGE_EXTERNAL_STORAGE 权限。获取公开原卷时只转交用户明确点击的上游浏览器链接。打开原卷需要系统文件选择器，只读 URI；SHA-256 一致才交给相应的 PDF、图片或 Office 查看器。用户可取消资料文件夹关联。
- 所有作答、收藏与练习进度保存在手机本地 WebView DOM 存储。无上传接口。
- APK 使用本地签名且具有独立包名 org.hutbstudy.papers.local，私钥绝不能纳入投稿。安装后不要清除应用数据，否则本机记录会丢失。

## 源文件和离线构建
app 是不含待审题目与原件的基础源码；private-assets 为仅本机审核的构建输入，不纳入源码投稿。android 包含原生壳、资源、清单及纯 Android SDK/JDK 构建脚本。
在 PowerShell 运行：
    .\prepare-private.ps1 -Manifest 'E:\HUTB投稿构建_20261224\统一题库_本机审核版.json'
    .\android\build.ps1 -AssetDir .\private-assets -OutputApk .\release\HUTB_期末整卷练习_仅本机审核.apk -Sdk 'D:\android sdk' -Jdk 'C:\Program Files\Java\jdk-23'
使用 AAPT2、javac、D8、zipalign、apksigner；不依赖网络下载、Gradle、第三方 SDK。Android 原生设备没有实际连入时只做编译、签名、浏览器/VM 回归，不能声称已真机安装试玩。

## 原卷选装资料
可选执行：
    .\prepare-private.ps1 -Manifest 'E:\HUTB投稿构建_20261224\统一题库_本机审核版.json' -CreatePapers -UpstreamRoot 'E:\codex\HUTB期末资料投稿_20261224' -LocalRoot 'E:\HUTB投稿构建_20261224\待审投稿目录_v2' -PaperDir 'E:\商大本机审核离线原卷'
将生成仅自用的原卷文件夹，分为 上游仓库/ 与 本地补充/ 两个相对路径根。每一个文件在复制前后进行SHA-256核验。脚本不会把原件放入APK。
把此目录自行复制到手机后，在「题库 → 整卷资料库 → 关联资料文件夹」选择目录根，然后按课程/原卷打开。也可以单独选择正确原件，或用系统浏览器访问上游公开来源。
如果仅使用上游原仓库目录，而没有分根，允许回退到原相对路径。没有匹配原件时打开系统文件选择器。未安装 PDF / Office / 图片查看器时，需要用户另行安装可用查看器，不会伪装转换成功。

## 许可情况
此版本复用用户先前委托制作的移动端定制 UI (E:\ShirohaQuiz\mobile_20261222\assets) 与用户指定的自制书页图标，保持视觉一致。图标 SHA-256 9D80636F11E360F0138709B5D9CC6EE0589F0549C794621A4085B7FD6C33296C。
原生 WebView 壳复用先前本机复习工具定制代码。当前应用未链接 Shiroha 原 Web 应用的库（无 npm 依赖），但其历史来源及复用代码的确切授权未完成核查，任何公开源码/二进制发布须先明确许可、保留相应版权通知，并遵守可能适用 GPL 等再分发义务。这里不擅自声称 MIT/GPL 或其他许可。
上游学校资料公开浏览不等于允许二次分发，无明确许可的全文题目、图片、PDF、Word 与私人资料不可纳入公开发行版；只可引导用户查看公开链接。所有本机文献出处在数据内保留。

## 验证
tests/ui-result.json：真实本地 Chrome DOM 23/23（四栏、课程/卷目录、只读/练习分流、打开回调、原卷前后导航、原资料答案判分、参考/未知答案不自动判分及收藏/进度；系统文件选择器以回调模拟，非真机操作）。
tests/persistence-result.json：独立 VM 4/4（实际存储方法写入、跨运行重读、恢复同一题/答案、完整数据量）。
tests/type-filter-result.json：实际数据独立 VM 13/13（科目、原卷与按科目过滤收藏/错题的客观/主观分类）。
全部 130 原件均已按真实源文件完整 SHA-256 核验。
