import {createHash,randomBytes} from 'node:crypto'
import fs from 'node:fs'
import {spawnSync} from 'node:child_process'
process.chdir(import.meta.dirname+'/..')
const pair=JSON.parse(fs.readFileSync('青简配对.pair.json'))
const hosts=pair.hosts.filter(h=>/^\d{1,3}(?:\.\d{1,3}){3}$/.test(h))
if(!hosts.length)throw Error('未找到电脑地址，请先启动电脑同步服务')
const test=process.argv.includes('--test')
const pin=createHash('sha256').update(Buffer.from(pair.cert,'base64')).digest('hex')
const ticket=randomBytes(24).toString('hex')
if(!test){
 const tmp='.private/invite-'+randomBytes(8).toString('hex')
 fs.writeFileSync(tmp,JSON.stringify({expire:Date.now()+86400000,hash:createHash('sha256').update(ticket).digest('hex')}),{flag:'wx'})
 fs.renameSync(tmp,'.private/invite.json')
}
const payload=(process.argv.includes('--legacy')?['QJ7',hosts.join(','),pin,ticket]:['QJ8',hosts.join(','),pin,ticket,pair.cert]).join('~')
const expire=Date.now()+300000
const java=process.env.JAVA_HOME?process.env.JAVA_HOME+'/bin/java.exe':fs.existsSync('.build/ocr/jbr/bin/java.exe')?'.build/ocr/jbr/bin/java.exe':'java.exe'
const r=spawnSync(java,['-cp','.build;.build/zxing.jar','PairCode',...(test?['--test']:[]),String(expire)],{input:payload+'\n',stdio:['pipe','inherit','inherit']})
if(r.status!==0)throw Error('二维码生成失败')
