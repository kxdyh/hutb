[CmdletBinding()]
param(
 [Parameter(Mandatory)][string]$Manifest,
 [switch]$CreatePapers,
 [string]$UpstreamRoot,
 [string]$LocalRoot,
 [string]$PaperDir
)
$ErrorActionPreference='Stop'; $utf8=[Text.UTF8Encoding]::new($false)
$expected='1ca703c7029bb1f5d9b0e334ce431e3d2e0567f142e2be9ebb3f3039f801b956'
if((Get-FileHash -LiteralPath $Manifest -Algorithm SHA256).Hash.ToLower() -ne $expected){throw 'Not the frozen private manifest. Review before changing the accepted digest.'}
$d=Get-Content -LiteralPath $Manifest -Raw -Encoding UTF8|ConvertFrom-Json
if($d.papers.Count -ne 130 -or $d.banks.Count -ne 28 -or @($d.banks.questions).Count -ne 6314){throw 'Unexpected dataset counts'}
$dest=Join-Path $PSScriptRoot 'private-assets'
[void][IO.Directory]::CreateDirectory($dest)
foreach($f in 'index.html','mobile.css','mobile.js','icon.png'){Copy-Item -LiteralPath (Join-Path $PSScriptRoot "app\$f") -Destination (Join-Path $dest $f) -Force}
$icon=[Convert]::ToBase64String([IO.File]::ReadAllBytes((Join-Path $dest 'icon.png')))
$f=Join-Path $dest 'mobile.js';[IO.File]::WriteAllText($f,[IO.File]::ReadAllText($f).Replace('src="icon.png"','src="data:image/png;base64,'+$icon+'"'),$utf8)
$p=@(foreach($doc in $d.papers){
 $prefix=if($doc.origin -eq 'upstream'){'上游仓库'}else{'本地补充'}
 $row=$doc|Select course,paperId,path,title,source,shareStatus,format,pages,sha256,relatedSources,practiceQuestions,review
 Add-Member -InputObject $row -NotePropertyName offlinePath -NotePropertyValue ($prefix+'/'+$doc.localSourcePath) -Force
 if($row.path -like '*Python程序设计*年份待核*扫描件.pdf'){$row.title='编程练习与作答（扫描件，年份待核）'}
 $row
})
$j=ConvertTo-Json -InputObject $p -Depth 15 -Compress
[IO.File]::WriteAllText((Join-Path $dest 'papers.json'),$j,$utf8)
[IO.File]::WriteAllText((Join-Path $dest 'papers.js'),"window.PAPERS="+$j+";",$utf8)
[IO.File]::WriteAllText((Join-Path $dest 'banks.js'),"window.BANKS="+(ConvertTo-Json -InputObject @($d.banks) -Depth 50 -Compress)+";",$utf8)
if($CreatePapers){
 if(!$PaperDir -or !$UpstreamRoot -or !$LocalRoot){throw 'Specify PaperDir and both original roots.'}
 $up=(Resolve-Path -LiteralPath $UpstreamRoot).Path
 $lo=(Resolve-Path -LiteralPath $LocalRoot).Path
 $out=[IO.Path]::GetFullPath($PaperDir).TrimEnd('\')+'\'
 if(Test-Path -LiteralPath $out){if(@(Get-ChildItem -LiteralPath $out -Force).Count){throw 'PaperDir must be empty.'}}
 $items=@(foreach($r in $p){
  $base=if($r.offlinePath.StartsWith('上游仓库/')){$up}else{$lo}
  $root=[IO.Path]::GetFullPath($base).TrimEnd('\')+'\'
  $source=[IO.Path]::GetFullPath((Join-Path $root $r.path))
  $target=[IO.Path]::GetFullPath((Join-Path $out $r.offlinePath))
  if(!$source.StartsWith($root,[StringComparison]::OrdinalIgnoreCase) -or !$target.StartsWith($out,[StringComparison]::OrdinalIgnoreCase)){throw 'Unsafe path'}
  if((Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash -ne $r.sha256){throw "Wrong source file: $($r.paperId)"}
  [pscustomobject]@{Source=$source;Target=$target;Hash=$r.sha256}
 })
 foreach($item in $items){
  [void][IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($item.Target))
  Copy-Item -LiteralPath $item.Source -Destination $item.Target
  if((Get-FileHash -LiteralPath $item.Target -Algorithm SHA256).Hash -ne $item.Hash){throw 'Copied hash mismatch'}
 }
 Write-Host "Private offline-original folder: $out ($($items.Count) files)"
}
Write-Host "Private build data ready: $dest"
