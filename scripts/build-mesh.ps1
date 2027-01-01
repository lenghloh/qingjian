. "$PSScriptRoot/go-env.ps1"
New-Item -ItemType Directory -Force ../.build/lib/arm64-v8a | Out-Null
gofmt -w main.go
go build -buildmode=c-shared -trimpath -ldflags="-s -w -extldflags=-Wl,-z,max-page-size=16384" -o ../.build/lib/arm64-v8a/libqingmesh.so .
if($LASTEXITCODE){throw "build failed"}
llvm-readelf.exe --dyn-syms ../.build/lib/arm64-v8a/libqingmesh.so | Select-String Java_cn
Set-Location (Split-Path -Parent $PSScriptRoot)
