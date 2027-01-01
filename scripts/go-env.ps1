$root=Split-Path -Parent $PSScriptRoot
$env:GOPATH="$root\.build\gopath"
$env:GOCACHE="$root\.build\gocache"
$env:GOPROXY='https://goproxy.cn,https://proxy.golang.org'
$env:GOSUMDB='sum.golang.org https://goproxy.cn/sumdb/sum.golang.org'
$env:GOOS='android'
$env:GOARCH='arm64'
$env:CGO_ENABLED='1'
$ndk=if($env:ANDROID_NDK_HOME){$env:ANDROID_NDK_HOME}else{"$root\.build\android-ndk-r27d"}
$env:PATH="$root\.build\go\bin;$ndk\toolchains\llvm\prebuilt\windows-x86_64\bin;$env:PATH"
$env:CC='clang.exe --target=aarch64-linux-android27'
Set-Location "$root/bridge"
