param([string]$VersionName='', [switch]$WithSync)
$offline = !$WithSync
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
Set-Location $PSScriptRoot
$j=if($env:JAVA_HOME){"$env:JAVA_HOME/bin"}elseif(Test-Path '.build/ocr/jbr/bin/javac.exe'){"$PWD/.build/ocr/jbr/bin"}else{Split-Path (Get-Command javac.exe).Source}
$buildid=[guid]::NewGuid()
$b='.build/android-15'
$api='.build/android-35/android.jar'
# 每次构建自动递增 versionCode，手机端据此发现并安装新版
$edition=if($offline){'Qingjian-Android'}else{'Qingjian'}
$manifest=if($offline){Resolve-Path 'mobile/offline/AndroidManifest.xml'}else{Resolve-Path 'mobile/AndroidManifest.xml'}
$work=".build/runs/$buildid"
New-Item -ItemType Directory -Force $work | Out-Null
$xml=[IO.File]::ReadAllText($manifest)
$code=[int]([regex]::Match($xml,'versionCode="(\d+)"').Groups[1].Value)+1
$xml=[regex]::Replace($xml,'versionCode="\d+"',"versionCode=`"$code`"")
if($VersionName){$xml=[regex]::Replace($xml,'versionName="[^"]+"',"versionName=`"$VersionName`"")}
[IO.File]::WriteAllText("$PWD/$work/AndroidManifest.xml",$xml,[Text.UTF8Encoding]::new($false))
$version=([regex]::Match($xml,'versionName="([^"]+)"')).Groups[1].Value
Write-Output "$edition 构建版本 $version ($code)"
function Invoke-Checked($exe){ & $exe @args; if($LASTEXITCODE){throw "$exe failed"} }
New-Item -ItemType Directory -Force "$work/classes",'.private',"$work/assets",'.build/lib/arm64-v8a' | Out-Null
# 两种安装包都不包含电脑地址、证书或配对数据。首次配对由本机二维码提供证书。
Copy-Item '.build/ocr/rapidocr_onnxruntime/models/ch_PP-OCRv4_det_infer.onnx' "$work/assets/det.onnx" -Force
Copy-Item '.build/ocr/rapidocr_onnxruntime/models/ch_PP-OCRv4_rec_infer.onnx' "$work/assets/rec.onnx" -Force
Copy-Item '.build/ocr/jni/arm64-v8a/libonnxruntime.so' '.build/lib/arm64-v8a/libonnxruntime.so' -Force
Copy-Item '.build/ocr/jni/arm64-v8a/libonnxruntime4j_jni.so' '.build/lib/arm64-v8a/libonnxruntime4j_jni.so' -Force
if(!$offline){Invoke-Checked "$j/javac.exe" -encoding UTF-8 -cp .build/zxing.jar -d .build desktop/PairCode.java}
$vectors="$work/vectors"
Invoke-Checked node scripts/prepare-icons.mjs $vectors
Invoke-Checked "$b/aapt2.exe" compile --dir "$vectors/res" -o "$vectors/icons.zip"
Invoke-Checked "$b/aapt2.exe" compile --dir mobile/res -o "$work/res.zip"
Invoke-Checked "$b/aapt2.exe" link --java "$work/generated" -A "$work/assets" -I $api --manifest "$work/AndroidManifest.xml" -o "$work/app.apk" "$work/res.zip" "$vectors/icons.zip"
$sources=@(Get-ChildItem mobile/*.java | Where-Object {
 !$offline -or $_.Name -notin @("Main.java","Store.java","Scan.java","Mesh.java","Sync.java","Inbox.java","QuickWidget.java","TodayWidget.java","WidgetTheme.java","WidgetConfigActivity.java","ReleaseUpdates.java","SyncIssues.java")
} | ForEach-Object {$_.FullName})
$libs=@(".build/ocr/classes.jar")
$native=@("lib/arm64-v8a/libonnxruntime.so","lib/arm64-v8a/libonnxruntime4j_jni.so")
if($offline){
 $sources+=@(Get-ChildItem mobile/offline/*.java | ForEach-Object {$_.FullName})
}else{
 $libs+=".build/zxing.jar"
 $native+="lib/arm64-v8a/libqingmesh.so"
}
$sources+=(Resolve-Path "$vectors/IconCatalog.java").Path
if(!$offline){$sources+=(Resolve-Path "$work/generated/cn/qingjian/book/R.java").Path}
Invoke-Checked "$j/javac.exe" -encoding UTF-8 -source 8 -target 8 -classpath ($libs -join ";") -bootclasspath "$api;$b/core-lambda-stubs.jar" -d "$work/classes" @sources
[IO.Compression.ZipFile]::CreateFromDirectory((Resolve-Path "$work/classes").Path, "$PWD/$work/classes.jar")
Invoke-Checked "$j/java.exe" -cp "$b/lib/d8.jar" com.android.tools.r8.D8 --min-api 26 --lib $api --output $work "$work/classes.jar" @libs
$nativeRoot="$PWD/.build"
foreach($lib in $native){
 New-Item -ItemType Directory -Force "$work/lib/arm64-v8a" | Out-Null
 Copy-Item "$nativeRoot/$lib" "$work/$lib"
}
Push-Location $work
try{
 $dexs=@(Get-ChildItem 'classes*.dex' | ForEach-Object {$_.Name})
 Invoke-Checked ../../android-15/aapt.exe add app.apk @dexs @native
}finally{Pop-Location}
Invoke-Checked "$b/zipalign.exe" -f 4 "$work/app.apk" "$work/aligned.apk"
if(!(Test-Path .private/mobile.p12)){
if(!(Test-Path .private/mobile.pass)){node -e "require('fs').writeFileSync('.private/mobile.pass',require('crypto').randomBytes(24).toString('hex'),{flag:'wx'})"}
Invoke-Checked "$j/keytool.exe" -genkeypair -keyalg RSA -keysize 3072 -validity 10000 -keystore .private/mobile.p12 "-storepass:file" .private/mobile.pass -alias mobile -dname CN=QingjianAndroid
}
Invoke-Checked "$j/java.exe" -jar "$b/lib/apksigner.jar" sign --ks .private/mobile.p12 --ks-pass file:.private/mobile.pass --out "$work/verified.apk" "$work/aligned.apk"
Invoke-Checked "$j/java.exe" -jar "$b/lib/apksigner.jar" verify --verbose "$work/verified.apk"
$zip=[IO.Compression.ZipFile]::OpenRead("$PWD/$work/verified.apk")
try{
 if($offline -and ($zip.GetEntry('assets/desktop.cer') -or $zip.GetEntry('lib/arm64-v8a/libqingmesh.so'))){throw '离线包包含同步资源'}
 foreach($entry in $zip.Entries){
  if($entry.FullName.StartsWith('assets/') -and $entry.FullName -cnotin @('assets/det.onnx','assets/rec.onnx')){throw '安装包中发现未批准的资源'}
 }
}finally{$zip.Dispose()}
# 只发布已通过签名与资源检查的包，默认产物与同步服务使用的安装包分别保存。
[IO.File]::WriteAllText($manifest,$xml,[Text.UTF8Encoding]::new($false))
$target="$PWD/$edition.apk"
if(Test-Path -LiteralPath $target){[IO.File]::Replace("$PWD/$work/verified.apk",$target,"$PWD/$work/previous.apk")}
else{[IO.File]::Move("$PWD/$work/verified.apk",$target)}
if(Test-Path "$work/verified.apk.idsig"){Copy-Item "$work/verified.apk.idsig" "$target.idsig" -Force}
$archive=if($edition -eq 'Qingjian'){'releases/versions'}else{'releases/legacy'}
New-Item -ItemType Directory -Force $archive | Out-Null
$versioned=Join-Path $archive "$edition-$version.apk"
if(Test-Path -LiteralPath $versioned){$versioned=Join-Path $archive "$edition-$version-$code.apk"}
Copy-Item -LiteralPath $target -Destination $versioned
Get-Item -LiteralPath $target | Select-Object Name,Length
