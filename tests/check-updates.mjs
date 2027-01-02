import {mkdtempSync, readFileSync, writeFileSync, readdirSync, rmSync} from 'node:fs'
import {tmpdir} from 'node:os'
import {join} from 'node:path'
import assert from 'node:assert/strict'
import {createHash} from 'node:crypto'
import {prepare} from '../scripts/prepare-updates.mjs'

const tmp=mkdtempSync(join(tmpdir(),'qingjian-pages-'))
try {
  const hash=bytes=>createHash('sha256').update(bytes).digest('hex')
  const tag='v1.3.50', apk=Buffer.from('sample'), sha=hash(apk)
  const sum=Buffer.from(sha+'  Qingjian.apk\n')
  const file=(name,bytes)=>({name,state:'uploaded',size:bytes.length,digest:'sha256:'+hash(bytes)})
  const assets=[file('Qingjian.apk',apk),file('SHA256SUMS.txt',sum)]
  const release={tag_name:tag,draft:false,prerelease:false,assets,body:'do not publish'}
  const json=patch=>writeFileSync(join(tmp,'release.json'),JSON.stringify({...release,...patch}))
  const output=join(tmp,'site')
  writeFileSync(join(tmp,'Qingjian.apk'),apk)
  writeFileSync(join(tmp,'SHA256SUMS.txt'),sum)
  writeFileSync(join(tmp,'other'), 'exclude')
  for(const patch of [{draft:true},{prerelease:true},{tag_name:'../other'},{tag_name:'v1.3.51-beta'},
    {assets:[{...assets[0],state:'new'},assets[1]]},{assets:[assets[0],{...assets[1],digest:null}]},
    {assets:[{...assets[0],size:apk.length+1},assets[1]]},{assets:[...assets,file('other',apk)]},
    {assets:[{...assets[0],digest:'sha256:'+hash(sum)},assets[1]]}]) {
    json(patch)
    assert.throws(()=>prepare(tmp,output))
  }
  const badSum=Buffer.from(hash(sum)+'  Qingjian.apk\n')
  json({assets:[assets[0],file('SHA256SUMS.txt',badSum)]})
  writeFileSync(join(tmp,'SHA256SUMS.txt'),badSum)
  assert.throws(()=>prepare(tmp,output))
  json({})
  writeFileSync(join(tmp,'SHA256SUMS.txt'),sum)
  prepare(tmp,output)
  assert.deepEqual(readdirSync(output).sort(),['index.html','latest.json',tag])
  assert.deepEqual(readdirSync(join(output,tag)).sort(),['Qingjian.apk','SHA256SUMS.txt'])
  assert.deepEqual(JSON.parse(readFileSync(join(output,'latest.json'))),{name:'1.3.50',sha256:sha,size:apk.length})
  assert.deepEqual(readFileSync(join(output,tag,'Qingjian.apk')),apk)
  // A delayed Pages job cannot mix the existing manifest with a newer binary.
  json({tag_name:'v1.3.51'})
  assert.throws(()=>prepare(tmp,output))
  assert.equal(JSON.parse(readFileSync(join(output,'latest.json'))).name,'1.3.50')
  assert.equal(prepare(tmp,join(tmp,'next')).name,'1.3.51')
  const index=readFileSync(join(output,'index.html'),'utf8')
  assert.ok(index.includes('./'+tag+'/Qingjian.apk') && !index.includes(release.body))
  console.log('Static updates: manifest, strict file list, checksum, release gating and APK OK')
}finally{
  rmSync(tmp,{recursive:true,force:true})
}
