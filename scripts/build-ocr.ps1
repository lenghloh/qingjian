Set-Location (Split-Path -Parent $PSScriptRoot)
New-Item -ItemType Directory -Force .build | Out-Null
$meta="$env:windir/System32/WinMetadata"
$refs=@('Media','Storage','Graphics','Foundation','Globalization')|ForEach-Object {"/reference:$meta/Windows.$_.winmd"}
$framework="$env:windir/Microsoft.NET/Framework64/v4.0.30319"
& "$framework/csc.exe" /nologo /out:.build/Receipt.exe "/reference:$framework/System.Runtime.WindowsRuntime.dll" "/reference:$env:windir/Microsoft.NET/assembly/GAC_MSIL/System.Runtime/v4.0_4.0.0.0__b03f5f7f11d50a3a/System.Runtime.dll" @refs desktop/Receipt.cs
