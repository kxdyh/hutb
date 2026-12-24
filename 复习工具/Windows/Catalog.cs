
using System.Diagnostics;
using System.IO;
using System.Reflection;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;

public sealed class PaperEntry
{
    public string PaperId { get; set; } = "";
    public string Origin { get; set; } = "";
    public string Course { get; set; } = "";
    public string Title { get; set; } = "";
    public string Path { get; set; } = "";
    public string LocalSourcePath { get; set; } = "";
    public string Source { get; set; } = "";
    public string ShareStatus { get; set; } = "";
    public string Format { get; set; } = "";
    public string Sha256 { get; set; } = "";
    public int? Pages { get; set; }
}

public partial class MainWindow
{
    // A deliberately separate read-only view of whole original papers.
    List<PaperEntry> papers = new();
    string paperCourse = "", paperSearch = "", offlineRoot = "", reviewRoot = "", paperMode="all";
    PaperEntry? selectedPaper;
    int paperPage = 0;
    const int PapersPerPage = 18;
    static readonly HashSet<string> PaperExt = new(StringComparer.OrdinalIgnoreCase)
        {".pdf", ".doc", ".docx", ".jpg", ".jpeg", ".png", ".bmp", ".gif", ".webp", ".tiff", ".tif", ".txt", ".md"};

    void LoadCatalog()
    {
        using var stream = Assembly.GetExecutingAssembly().GetManifestResourceStream("papers.json.gz");
        if (stream != null)
        {
            using var gz = new System.IO.Compression.GZipStream(stream, System.IO.Compression.CompressionMode.Decompress);
            papers = JsonSerializer.Deserialize<List<PaperEntry>>(gz, App.Json) ?? new();
        }
        papers = papers.Where(p => !string.IsNullOrWhiteSpace(p.PaperId) && !string.IsNullOrWhiteSpace(p.Title))
                       .DistinctBy(p => p.PaperId).ToList();
        if (!qa)
        {
            var settings = Path.Combine(Path.GetDirectoryName(path)!, "离线资料目录.txt");
            try { if (File.Exists(settings)) offlineRoot = File.ReadAllText(settings).Trim(); var reviewSetting=Path.Combine(Path.GetDirectoryName(path)!, "本机待审资料目录.txt"); if(File.Exists(reviewSetting)) reviewRoot=File.ReadAllText(reviewSetting).Trim(); } catch { offlineRoot = ""; reviewRoot=""; }
        }
    }

    static bool IsUpstreamLink(string s, out Uri? uri)
    {
        return Uri.TryCreate(s, UriKind.Absolute, out uri)
            && uri.Scheme == Uri.UriSchemeHttps && uri.Host.Equals("github.com", StringComparison.OrdinalIgnoreCase)
            && uri.IsDefaultPort && string.IsNullOrEmpty(uri.UserInfo)
            && uri.AbsolutePath.StartsWith("/Xunguoyeqiaoxi/hutb/blob/", StringComparison.OrdinalIgnoreCase);
    }

    static bool RelativePaperPath(string relative)
    {
        if (string.IsNullOrWhiteSpace(relative) || Path.IsPathRooted(relative) || relative.Contains(':')) return false;
        var components = relative.Replace('\\','/').Split('/');
        return components.All(s => s.Length != 0 && s != "." && s != ".." && !s.EndsWith(' ') && !s.EndsWith('.'))
            && PaperExt.Contains(Path.GetExtension(relative));
    }

    static string? ResolveOffline(PaperEntry paper, string root, bool verify, out string failure)
    {
        failure = "尚未选择离线资料包。";
        if (string.IsNullOrWhiteSpace(root) || !Directory.Exists(root)) return null;
        string rel = string.IsNullOrWhiteSpace(paper.LocalSourcePath) ? paper.Path : paper.LocalSourcePath;
        if (!RelativePaperPath(rel)) { failure = "该原卷未提供安全的资料包相对路径。"; return null; }
        try
        {
            root = Path.GetFullPath(root);
            string rootPrefix = root.TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar) + Path.DirectorySeparatorChar;
            string candidate = Path.GetFullPath(Path.Combine(root, rel.Replace('/', Path.DirectorySeparatorChar)));
            if (!candidate.StartsWith(rootPrefix, StringComparison.OrdinalIgnoreCase)) { failure = "原卷路径超出资料包。"; return null; }
            // Do not dereference junctions or symlinks to arbitrary files outside the pack.
            string cursor = root;
            foreach (var component in rel.Replace('\\','/').Split('/'))
            {
                cursor = Path.Combine(cursor, component);
                if ((File.GetAttributes(cursor) & FileAttributes.ReparsePoint) != 0) { failure = "原卷路径包含重解析点。"; return null; }
            }
            if (!File.Exists(candidate)) { failure = "此原卷不在已选资料包内。"; return null; }
            if (!verify) { failure = ""; return candidate; }
            using var input = File.OpenRead(candidate);
            byte[] header = new byte[128];
            int read = input.Read(header, 0, header.Length);
            if (Encoding.ASCII.GetString(header, 0, read).StartsWith("version https://git-lfs.github.com/spec/v1", StringComparison.Ordinal))
            { failure = "仅存在 Git LFS 指针，未下载真正原卷，请使用完整资料包或原来源。"; return null; }
            if (paper.Sha256.Length != 64 || !paper.Sha256.Equals(Convert.ToHexString(SHA256.HashData(inputAfterRewind(input))), StringComparison.OrdinalIgnoreCase))
            { failure = "原卷内容与清单的校验值不符，未打开。请核对资料包版本。"; return null; }
            failure = "";
            return candidate;
        }
        catch (Exception e) { failure = "无法读取原卷：" + e.Message; return null; }
    }
    static Stream inputAfterRewind(Stream input) { input.Position=0; return input; }

    bool HasReviewCatalog()=>papers.Any(p=>!IsUpstreamLink(p.Source,out _));
    string RootFor(PaperEntry paper)=>paper.Origin=="local-contribution"?reviewRoot:offlineRoot;
    void SelectOfflineRoot()=>SelectRoot(false);
    void SelectReviewRoot()=>SelectRoot(true);
    void SelectRoot(bool review)
    {
        var folder = new Microsoft.Win32.OpenFolderDialog { Title = review?"选择本机待审资料根目录":"选择上游仓库或其离线资料根目录" };
        var old=review?reviewRoot:offlineRoot;if (Directory.Exists(old)) folder.InitialDirectory = old;
        if (folder.ShowDialog(this) != true) return;
        if(review)reviewRoot=folder.FolderName;else offlineRoot = folder.FolderName;
        try { File.WriteAllText(Path.Combine(Path.GetDirectoryName(path)!, review?"本机待审资料目录.txt":"离线资料目录.txt"), folder.FolderName, Encoding.UTF8); }
        catch { MessageBox.Show("本次可以使用资料包，但无法保存资料目录设置。", "资料阅读"); }
        Go(view);
    }

    List<PaperEntry> FilterPapers() => papers.Where(p => (paperCourse=="" || p.Course==paperCourse)
        && (paperSearch=="" || (p.Title+" "+p.Course+" "+p.Path).Contains(paperSearch,StringComparison.OrdinalIgnoreCase))).ToList();

    // Only exact paper identifiers/path identifiers are linked to exercises; never invent a question for a raw paper.
    List<string> PaperQuestionIds(PaperEntry p) => banks.SelectMany(b=>b.Questions)
        .Where(q=>q.PaperId==p.PaperId || (q.PaperId=="" && q.ChapterId==p.PaperId)
            || (q.PaperId=="" && q.SourcePath!="" && q.SourcePath.Replace('\\','/')==p.Path.Replace('\\','/')))
        .Select(q=>q.Id).Distinct().ToList();

    void PaperList()
    {
        Heading("HUTB / ORIGINAL DOCUMENTS","整卷资料库",$"{papers.Count} 份原始资料 · 独立于可刷题题库 · 原卷未授权再分发时仅提供来源入口");
        var info=V();
        Add(info,T("可选离线资料包",16,true),T(Directory.Exists(offlineRoot)?"已关联本机资料目录；打开时核对原文件。":"安装器不内置原始 PDF、Word 或图片；可关联原卷资料所在文件夹，或打开公开来源。",13,false,Muted));
        info.Children.Add(Btn("选择上游离线资料包",SelectOfflineRoot,false));if(HasReviewCatalog())info.Children.Add(Btn(Directory.Exists(reviewRoot)?"更换本机待审资料目录":"选择本机待审资料目录",SelectReviewRoot,false));
        surface.Children.Add(Box(info));
        var course = new ComboBox{Height=38,Margin=new Thickness(0,0,0,8),ItemsSource=new[]{"全部课程"}.Concat(papers.Select(p=>p.Course).Distinct().OrderBy(s=>s)).ToList()};
        course.SelectedItem=paperCourse==""?"全部课程":paperCourse;
        course.SelectionChanged+=(s,e)=>{paperCourse=course.SelectedIndex<=0?"":course.SelectedItem?.ToString()??"";paperPage=0;Go("papers");};
        surface.Children.Add(course);
        var searchBox=new TextBox{Text=paperSearch,Height=38,FontSize=15,Padding=new Thickness(8),MinWidth=180,Margin=new Thickness(0,0,10,0)};
        var searchRow=H();Add(searchRow,searchBox,Btn("查找原卷",()=>{paperSearch=searchBox.Text.Trim();paperPage=0;Go("papers");},false),Btn("清除搜索",()=>{paperSearch="";paperPage=0;Go("papers");},false));surface.Children.Add(searchRow);
        searchBox.KeyDown+=(s,e)=>{if(e.Key==Key.Enter){paperSearch=searchBox.Text.Trim();paperPage=0;Go("papers");e.Handled=true;}};
        var list=FilterPapers();
        paperPage=Math.Clamp(paperPage,0,Math.Max(0,(list.Count-1)/PapersPerPage));
        surface.Children.Add(T($"原卷入口 {list.Count} 份  ·  选中后阅读原件或开始本卷已录入题目",13,false,Muted));
        if(list.Count==0) surface.Children.Add(Box(T("当前没有符合条件的原卷。",16,false,Muted)));
        foreach(var p in list.Skip(paperPage*PapersPerPage).Take(PapersPerPage))
        {
            var count=PaperQuestionIds(p).Count;
            var panel=V();
            Add(panel,T(p.Course+"  /  "+p.Format.ToUpperInvariant()+(p.Pages is > 0?$"  ·  {p.Pages} 页":""),12,true,Green),
                T(p.Title,18,true,Ink,new Thickness(0,4,0,4)),
                T(count>0?$"{count} 道已录入题目 · 原卷可独立阅读":"仅原卷阅读（未转为可刷题）",13,false,Muted));
            var c=Box(panel);c.Cursor=Cursors.Hand;c.MouseLeftButtonUp+=(s,e)=>{selectedPaper=p;Go("paper");};surface.Children.Add(c);
        }
        if(list.Count>PapersPerPage)
        {
            var row=H();var prev=Btn("上一页",()=>{paperPage--;Go("papers");},false);prev.IsEnabled=paperPage>0;
            var next=Btn("下一页",()=>{paperPage++;Go("papers");},false);next.IsEnabled=(paperPage+1)*PapersPerPage<list.Count;
            Add(row,prev,T($"{paperPage+1} / {(list.Count+PapersPerPage-1)/PapersPerPage}",14,true),next);surface.Children.Add(row);
        }
    }

    void PaperDetail()
    {
        if(selectedPaper==null){Go("papers");return;}
        var p=selectedPaper;var list=FilterPapers();int ix=list.FindIndex(x=>x.PaperId==p.PaperId);var ids=PaperQuestionIds(p);
        var top=H();Add(top,Btn("‹ 返回整卷资料",()=>Go("papers"),false));
        var prev=Btn("← 上一份",()=>{selectedPaper=list[ix-1];Go("paper");},false);prev.IsEnabled=ix>0;
        var next=Btn("下一份 →",()=>{selectedPaper=list[ix+1];Go("paper");},false);next.IsEnabled=ix>=0&&ix+1<list.Count;
        Add(top,prev,next);surface.Children.Add(top);
        Heading(p.Course+" / ORIGINAL DOCUMENT",p.Title,$"{p.Format.ToUpperInvariant()}"+(p.Pages is >0?$" · {p.Pages} 页":"")+(ix>=0?$" · 第 {ix+1}/{list.Count} 份":""));
        var local=ResolveOffline(p,RootFor(p),false,out var reason);
        var details=V();
        Add(details,T("原卷阅读",20,true),
            T(local!=null?"本机原卷已找到。打开时自动核验 SHA-256。":"离线原件未关联或不可用；可选择资料包，或者阅读公开来源。",14,false,Muted),
            T(string.IsNullOrWhiteSpace(p.ShareStatus)?"资料权限以来源为准。":p.ShareStatus,12,false,Muted));
        var open=Btn("打开本机原卷",()=>OpenOriginal(p));open.IsEnabled=local!=null;
        var online=Btn("打开上游来源 ↗",()=>OpenSource(p),false);online.IsEnabled=IsUpstreamLink(p.Source,out _);
        var actions=H();Add(actions,open,online,Btn("选择资料包",p.Origin=="local-contribution"?SelectReviewRoot:SelectOfflineRoot,false));details.Children.Add(actions);
        surface.Children.Add(Box(details));
        var practice=V();Add(practice,T("按原卷刷题",20,true),T(ids.Count>0?$"{ids.Count} 道题可使用原刷题功能；原卷其他内容请从上方阅读。":"暂无可靠的结构化题目。本卷仅供阅读，不将文档页面虚构成题目。",14,false,Muted));
        var filters=H();foreach(var pair in TypeFilters()){var key=pair.Item1;filters.Children.Add(Btn(pair.Item2,()=>{paperMode=key;Go("paper");},paperMode==key));}practice.Children.Add(filters);var filtered=ids.Where(id=>MatchQuestionType(items[id].q,paperMode)).ToList();practice.Children.Add(T($"当前筛选 {filtered.Count} / {ids.Count} 题",13,false,Muted));var start=Btn("按原卷顺序开始",()=>Start(filtered,"practice",p.Title));start.IsEnabled=filtered.Count>0;practice.Children.Add(start);
        surface.Children.Add(Box(practice));
        if(RelativePaperPath(p.Path)) surface.Children.Add(T("原目录："+p.Path,12,false,Muted));
    }

    void OpenOriginal(PaperEntry p)
    {
        var file=ResolveOffline(p,RootFor(p),true,out var reason);
        if(file==null){MessageBox.Show(reason,"原卷阅读");return;}
        try { Process.Start(new ProcessStartInfo{FileName=file,UseShellExecute=true}); }
        catch(Exception e){MessageBox.Show("无法打开原卷，请检查系统默认 PDF / Word / 图片查看器。\n"+e.Message,"原卷阅读");}
    }
    void OpenSource(PaperEntry p)
    {
        if(!IsUpstreamLink(p.Source,out var uri)){MessageBox.Show("没有可核对的公开原卷来源。","原卷阅读");return;}
        try{Process.Start(new ProcessStartInfo{FileName=uri!.AbsoluteUri,UseShellExecute=true});}
        catch(Exception){MessageBox.Show("无法打开浏览器，请稍后重试。","原卷阅读");}
    }
}
