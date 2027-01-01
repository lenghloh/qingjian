# PowerShell 7. 使用官方依赖归档离线准备 Android 构建目录。
param(
 [string]$Sdk=$env:ANDROID_HOME,
 [Parameter(Mandatory)][string]$Ort,
 [Parameter(Mandatory)][string]$Rapid,
 [string]$Zxing
)
$ErrorActionPreference='Stop'
if(!$Sdk){throw '请传入 -Sdk 或设置 ANDROID_HOME'}
function Get-CheckedArchive([string]$file,[string]$digest){
 $p=(Resolve-Path -LiteralPath $file).Path
 if((Get-FileHash -LiteralPath $p -Algorithm SHA256).Hash -ne $digest){throw "依赖校验失败 $file"}
 return $p
}
$Sdk=(Resolve-Path -LiteralPath $Sdk).Path
$Ort=Get-CheckedArchive $Ort '04A4617A9C797CF49225595E45B5546081CB34C86AC817581141577D3B7DBFE2'
$Rapid=Get-CheckedArchive $Rapid '971D7D5F223A7A808662229DF1EF69893809D8457D834E6373D3854BC1782CBF'
if($Zxing){$Zxing=Get-CheckedArchive $Zxing '8D8064C1636FDAEF7189DD9055C7D59950A8940A12F2293956446EC3C109FD82'}
Set-Location (Split-Path -Parent $PSScriptRoot)
function Copy-BuildDependency([string]$inputPath,[string]$outputPath){
 if(!(Test-Path -LiteralPath $inputPath)){throw "未找到 $inputPath"}
 New-Item -ItemType Directory -Force (Split-Path $outputPath) | Out-Null
 if([IO.Path]::GetFullPath($inputPath) -ne [IO.Path]::GetFullPath($outputPath,$PWD.Path)){
  Copy-Item -LiteralPath $inputPath -Destination $outputPath -Force
 }
}
function Expand-BuildEntries([string]$archive,[string[]]$names){
 $zip=[IO.Compression.ZipFile]::OpenRead($archive)
 try{
  foreach($name in $names){
   $dest="$PWD/.build/ocr/$name"
   New-Item -ItemType Directory -Force (Split-Path $dest) | Out-Null
   [IO.Compression.ZipFileExtensions]::ExtractToFile($zip.GetEntry($name),$dest,$true)
  }
 }finally{$zip.Dispose()}
}
Copy-BuildDependency "$Sdk/platforms/android-35/android.jar" '.build/android-35/android.jar'
foreach($name in 'aapt.exe','aapt2.exe','zipalign.exe','libwinpthread-1.dll','core-lambda-stubs.jar','lib/d8.jar','lib/apksigner.jar'){
 Copy-BuildDependency "$Sdk/build-tools/35.0.0/$name" ".build/android-15/$name"
}
if($Zxing){Copy-BuildDependency $Zxing '.build/zxing.jar'}
Expand-BuildEntries $Ort @('classes.jar','jni/arm64-v8a/libonnxruntime.so','jni/arm64-v8a/libonnxruntime4j_jni.so')
Expand-BuildEntries $Rapid @('rapidocr_onnxruntime/models/ch_PP-OCRv4_det_infer.onnx','rapidocr_onnxruntime/models/ch_PP-OCRv4_rec_infer.onnx')
