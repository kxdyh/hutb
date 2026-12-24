# Windows 原生复习工具：构建说明（不含题库）

该目录是源码审阅副本，只有项目源文件、构建脚本、原图标和许可核查文件，不含用户题库、原始试卷或学习进度。应用使用 WPF / .NET 10 x64。

## 审核版构建

1. 准备经批准作为本机审核的数据清单，JSON 对象中包含 banks 数组与 papers 数组。
2. 在源码目录上一级新建 release-review。运行 Python：

   python prepare_data.py "<本机审核清单.json>" "..\release-review\payload" --scope review --expected-sha "<冻结清单SHA256>"

3. 从源码目录内运行（把输入路径替换为真实绝对路径）：

   dotnet publish HutbStudy.csproj -c Release -r win-x64 --self-contained true -p:AssemblyName=HutbStudyReview "-p:BanksResource=<payload>\banks.json.gz" "-p:PapersResource=<payload>\papers.json.gz" -p:IncludeNativeLibrariesForSelfExtract=true -p:PublishSingleFile=true -p:EnableCompressionInSingleFile=true -o "..\release-review\publish"

4. 在 release-review/notices 放置运行时许可文件及本目录 notices 内容后，用 Inno Setup 6 编译 setup_review.iss。检查新安装 AppId（BB49D044-047D-4CA7-A42C-83FB8AE04324），与旧期末复习软件完全分开。
5. 运行 EXE --self-test 和 --qa，查看相同目录的自检文件。设置 HUTB_QA_OFFLINE_ROOT 与 HUTB_QA_LOCAL_ROOT 为真实原件资料根才能做原件 SHA256 验收。

## 公开版须单独审批

prepare_data.py --scope public 默认拒绝结构化题库，除非输入是已经逐项审核明确获准公开的清单，并显式提供 --public-approved。只含上游公开来源链接的入口可单独构建；不得用本机审核清单加一个开关冒充许可。公开版 AssemblyName 使用 HutbStudy，并制作不同安装标识；不使用本机审核包安装脚本。此构建脚本的路径、ID校验不是完整隐私审查。代码发布许可也须另行核对。

## 使用及测试

- 保留绿/米白的自主设计、书页图标、习题卡、收藏、错题本、本机进度、顺序与随机刷题。
- 整卷资料页面按科目/标题检索，原件的 SHA256 不匹配、Git LFS 仅为指针、路径遍历及非法后缀一律拒绝打开；公开来源链接限制为指定 GitHub 仓库文件。
- 原卷阅读通过系统文件查看器，按上下卷切换；仅有原卷、未录入题目时不制造题目。
- 参考答案和缺答案不自动判对错；可靠来源客观题才自动判，模拟考试也只允许此类题。
- 专用本机审核进度在 LocalAppData/HutbStudyReview/Progress。旧版本和未来公开版均分开。
- 本次没有执行安装，也没有自动发布。安装器不携带大体积原始文档。