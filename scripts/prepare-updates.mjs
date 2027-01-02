// Node 20+. Never copy a checkout, runner credentials or raw release metadata to Pages.
import {createHash} from 'node:crypto'
import {mkdirSync, readFileSync, writeFileSync} from 'node:fs'
import {join} from 'node:path'
import {pathToFileURL} from 'node:url'
import assert from 'node:assert/strict'

const sha256 = bytes => createHash('sha256').update(bytes).digest('hex')
export function prepare(source, output) {
  const release = JSON.parse(readFileSync(join(source,'release.json'),'utf8'))
  const tag = release.tag_name
  assert.equal(release.draft,false)
  assert.equal(release.prerelease,false)
  assert.match(tag,/^v\d{1,6}\.\d{1,6}\.\d{1,6}$/)
  assert.deepEqual(release.assets.map(a=>a.name).sort(),['Qingjian.apk','SHA256SUMS.txt'])
  const files = new Map()
  for (const asset of release.assets) {
    const data = readFileSync(join(source,asset.name))
    assert.equal(asset.state,'uploaded')
    assert.ok(data.length > 0 && data.length <= 64*1024*1024 && data.length === asset.size)
    assert.equal(asset.digest,'sha256:'+sha256(data))
    files.set(asset.name,data)
  }
  const apk = files.get('Qingjian.apk')
  const digest = sha256(apk)
  assert.equal(files.get('SHA256SUMS.txt').toString().trim(),digest+'  Qingjian.apk')
  const manifest = {name:tag.slice(1),sha256:digest,size:apk.length}
  // A fresh directory prevents unrelated files from entering the artifact.
  mkdirSync(output)
  mkdirSync(join(output,tag))
  for (const [name,data] of files) writeFileSync(join(output,tag,name),data)
  writeFileSync(join(output,'latest.json'),JSON.stringify(manifest)+'\n')
  writeFileSync(join(output,'index.html'),`<!doctype html>
<html lang="zh-CN">
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="referrer" content="no-referrer">
<title>青简记账 · Android 下载</title>
<style>
*{box-sizing:border-box}body{margin:0;color:#163b35;background:#f4f7f5;font:16px/1.7 system-ui,sans-serif}
main{width:min(92%,32rem);margin:10vh auto;padding:clamp(1.4rem,6vw,2.5rem);background:white;border:1px solid #dce9e4;border-radius:24px}
h1{margin:.9rem 0 .15rem}p{margin:0 0 1.5rem;color:#48655e}a{color:#0d6b5d}small{font-size:.85rem}
.download{display:block;padding:.85rem;text-align:center;background:#0d6b5d;border-radius:15px;color:white;text-decoration:none;font-weight:600;margin-bottom:1.4rem}
code{display:block;overflow-wrap:anywhere;color:#47645b;font-size:.8rem}details{margin:1.2rem 0}summary{cursor:pointer}
</style>
<main>
<svg width="60" height="60" viewBox="0 0 60 60" aria-hidden="true"><rect width="60" height="60" fill="#0d6b5d" rx="17"/><path fill="none" stroke="white" stroke-width="3" stroke-linecap="round" d="M41 38V19q0-3-3-3H22q-4 0-4 4v20q0 4 4 4h19M18 39q0-3 4-3h19M25 24h9"/><path stroke="#d4fba8" stroke-width="3" stroke-linecap="round" d="M25 30h5"/></svg>
<h1>青简记账</h1>
<p>Android · ${tag} · ${(apk.length/1048576).toFixed(1)} MB</p>
<a class="download" href="./${tag}/Qingjian.apk" download="Qingjian.apk">下载正式版 APK</a>
<p>已安装青简？直接打开下载的 APK，按系统提示覆盖安装。请勿卸载旧版或清除应用数据。</p>
<details><summary>核对 SHA-256</summary><code>${digest}</code><a href="./${tag}/SHA256SUMS.txt">下载校验文件</a></details>
<small><a href="https://github.com/lenghloh/qingjian/releases/tag/${tag}">查看本版更新记录</a></small>
</main></html>\n`)
  return manifest
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  console.log(prepare(process.argv[2], process.argv[3]))
}
