#define AppName "湖工商期末复习（本机审核版）"
#define AppVersion "1.0.0"
#define AppExe "HutbStudyReview.exe"
[Setup]
AppId={{BB49D044-047D-4CA7-A42C-83FB8AE04324}
AppName={#AppName}
AppVersion={#AppVersion}
AppPublisher=个人复习工具（未经学校认证）
DefaultDirName={code:GetDefaultDir}
DefaultGroupName=湖工商期末复习-本机审核版
DisableProgramGroupPage=yes
OutputDir=..\release-review\installer
OutputBaseFilename=HutbStudyReview-Setup-1.0.0
SetupIconFile=assets\app.ico
UninstallDisplayIcon={app}\{#AppExe}
UninstallDisplayName={#AppName}
Compression=lzma2/normal
SolidCompression=yes
WizardStyle=modern
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
UsePreviousAppDir=yes
CloseApplications=no
RestartApplications=no
CreateUninstallRegKey=yes
[Languages]
Name: "chinesesimp"; MessagesFile: "ChineseSimplified.isl"
[Tasks]
Name: "desktopicon"; Description: "创建本机审核版桌面快捷方式"; GroupDescription: "附加选项："; Flags: unchecked
[Files]
Source: "..\release-review\publish\{#AppExe}"; DestDir: "{app}"; Flags: ignoreversion
Source: "..\release-review\notices\*"; DestDir: "{app}\notices"; Flags: ignoreversion recursesubdirs
[Icons]
Name: "{group}\湖工商期末复习-本机审核版"; Filename: "{app}\{#AppExe}"; WorkingDir: "{app}"
Name: "{autodesktop}\湖工商期末复习-本机审核版"; Filename: "{app}\{#AppExe}"; WorkingDir: "{app}"; Tasks: desktopicon
[Code]
function GetDefaultDir(Param: String): String;
begin
  if DirExists('E:\') then Result := 'E:\ShirohaQuiz\HUTB本机审核版'
  else if DirExists('D:\') then Result := 'D:\ShirohaQuiz\HUTB本机审核版'
  else Result := ExpandConstant('{localappdata}\Programs\HutbStudyReview');
end;