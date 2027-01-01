# 从源码构建青简

建议使用 Windows x64、PowerShell 7、JDK 21、带 node:sqlite 的 Node.js 24 或更高版本。将 JAVA_HOME 指向 JDK，将 ANDROID_HOME 指向已安装 Platform 35 和 Build Tools 35.0.0 的 Android SDK。

在干净目录中构建。不要把正在使用的账本放进源码目录。编译输出保存在本机，构建不会向 GitHub 发布。

## 1. 准备依赖

下载以下原始归档。无需解压，scripts/prepare-build.ps1 会校验 SHA-256 并提取需要的文件。

| 归档 | 用途 |
| --- | --- |
| [ONNX Runtime Android 1.22.0](https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/1.22.0/onnxruntime-android-1.22.0.aar) | ARM64 推理运行时 |
| [RapidOCR 1.4.4 的 Python wheel](https://pypi.org/project/rapidocr-onnxruntime/1.4.4/#files) | PP-OCRv4 检测与识别模型，选择 .whl 文件 |
| [ZXing Core 3.5.3](https://repo.maven.apache.org/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar) | 可选的扫码配对依赖 |

在项目根目录执行下列命令，把路径替换为实际下载位置。默认构建无需传入 -Zxing。

    ./scripts/prepare-build.ps1 -Ort ../onnxruntime-android-1.22.0.aar -Rapid ../rapidocr_onnxruntime-1.4.4-py3-none-any.whl -Zxing ../core-3.5.3.jar

## 2. 构建青简记账

    ./build.ps1

得到 Qingjian-Android.apk。默认构建不需要 Go、NDK、扫码配对或网络服务。

## 3. 可选扩展 · 编译电脑同步功能

另需安装 bridge/go.mod 指定的 Go 工具链，将 Go 加入 PATH，并将 ANDROID_NDK_HOME 指向 Android NDK r27d。首次编译桥接库需要下载 Go 模块。

    ./scripts/build-mesh.ps1
    ./build.ps1 -WithSync

得到带可选电脑同步和 GitHub 更新入口的 Qingjian.apk，公开发布使用此构建。需要使用 Windows 端旧版截图识别接口时，可另外运行 ./scripts/build-ocr.ps1。手机端 OCR 不需要该接口。

所有命令均从项目根目录执行。构建过程写入 .build/runs/<构建编号>/。统一版的当前安装包保留在根目录，带版本号的副本在 releases/versions/。这些文件不提交到 Git。

每次成功构建会递增相应版本的 versionCode。使用 -VersionName 可指定显示版本。首次构建会在 .private 下生成本地签名材料。请离线备份并妥善保管，勿提交至仓库。

## 4. 检查

    node tests/check-local.mjs

该测试在内存中检查账本升级、查询、编辑、导出及同步分批。tests 目录包含 Android 15 的 Robolectric 回归测试，覆盖离线记账和同步流程。运行时使用 JUnit 4 和 Robolectric 4.14.1，同步测试需要测试目录中独立生成的 X.509 测试证书 desktop.cer。请勿使用或提交真实配对文件。

## 5. 本地运行

参见 [使用说明](../README.md)。首次配对所用的地址和证书由本机二维码提供，构建无需读取电脑配对信息。旧版手机尚未升级时可以运行 node desktop/pair.mjs --legacy 生成旧格式配对码。

## 可选的 Windows 账本

使用 -WithSync 构建后，在项目目录运行以下命令。首次请在已连接可信局域网或 Tailscale 的电脑上操作。

```powershell
node sync.mjs --pair
node sync.mjs
```

保留服务窗口，在另一个窗口执行 `node desktop/pair.mjs`。在手机「我的 → 将账单同步到电脑」扫码，核对电脑地址后确认。请只扫描自己生成的二维码，不要转发二维码或配对文件。生成新邀请会替换未使用的邀请。首次同步激活新的手机后，旧手机的配对权限会失效。

- 服务使用 HTTPS 和 TCP 28473。无需将此端口映射到公网。确认系统允许受信任设备连接，或使用同一 Tailscale 私网。
- 同步包含新增、编辑和删除。已同步的删除也会传到另一端，请另外保留独立备份。
- 用浏览器在本机打开 `我的账本.html` 查看电脑账本。首次写入后会生成本机看板数据。
- 查看配置用 `node sync.mjs --status`，停止本地服务用 `node sync.mjs --stop`。

