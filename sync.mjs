import {watchFile} from 'node:fs'
import {receipt} from './desktop/receipt.mjs'
import {createHash} from 'node:crypto'
import {DatabaseSync} from 'node:sqlite'
import {readFileSync as read,appendFileSync,unlinkSync,createReadStream,writeFileSync as write,statSync,existsSync,mkdirSync} from 'node:fs'
import {execFileSync} from 'node:child_process'
import {randomBytes} from 'node:crypto'
import {networkInterfaces} from 'node:os'
import https from 'node:https'
import {fileURLToPath} from 'node:url'
import path from 'node:path'
process.chdir(path.dirname(fileURLToPath(import.meta.url)))
const test=process.argv.includes('--test')
// 正式服务绑定 0.0.0.0:28473（IP 变化、网卡改名都能连）；自检实例用独立端口避免与正式服务冲突
const PORT=test?28474:28473
if(test&&!process.cwd().includes('ledger-check-'))throw Error('仅在临时目录测试')
const available=()=>test?['127.0.0.1']:Object.entries(networkInterfaces()).filter(([name])=>/^(WLAN|以太网|Wi-Fi|Ethernet|Tailscale)$/i.test(name)).flatMap(([,v])=>v.filter(x=>x.family==='IPv4'&&/^(192\.168\.|10\.|172\.(1[6-9]|2\d|3[01])\.|100\.(6[4-9]|[7-9]\d|1[01]\d|12[0-7])\.)/.test(x.address)).map(x=>x.address)).sort()
const pinned=!test&&existsSync('青简配对.pair.json')&&!process.argv.includes('--pair')
const ipList=pinned?JSON.parse(read('青简配对.pair.json','utf8')).hosts:available()
if(!ipList.length||ipList.some(h=>!/^\d{1,3}(?:\.\d{1,3}){3}$/.test(h)))throw Error('请先连接家庭 Wi-Fi 或 Tailscale')
mkdirSync('.private',{recursive:true})
const pfx='.private/server-'+ipList.join('-')+'.p12', config='青简配对.pair.json', secret='.private/password'
if(!existsSync(secret))write(secret,randomBytes(24).toString('hex'),{flag:'wx'})
const passphrase=read(secret,'utf8')
const keytool=process.env.JAVA_HOME?process.env.JAVA_HOME+'/bin/keytool.exe':existsSync('.build/ocr/jbr/bin/keytool.exe')?'.build/ocr/jbr/bin/keytool.exe':'keytool.exe'
const run=(...args)=>execFileSync(keytool,[...args,'-keystore',pfx,'-storetype','PKCS12','-storepass:file',secret,'-alias','sync'],{windowsHide:true})
if(!existsSync(pfx))run('-genkeypair','-keyalg','RSA','-keysize','3072','-dname','CN=Qingjian','-validity','3650','-ext','SAN=IP:127.0.0.1'+ipList.filter(i=>i!=='127.0.0.1').map(i=>',IP:'+i).join(''))
const cert=run('-exportcert').toString('base64')
const tokenFile='.private/token'
const rotate=process.argv.includes('--rotate-shared')||process.argv.includes('--revoke')
if(!existsSync(tokenFile)||rotate)write(tokenFile,randomBytes(32).toString('hex'))
const token=read(tokenFile,'utf8')
if(!pinned||rotate)write(config,JSON.stringify({hosts:ipList,cert,token}))
if(process.argv.includes('--pair'))process.exit(0)
function ledger(cmd,input){
 const out=JSON.parse(execFileSync(process.execPath,['ledger.mjs',cmd],{input:JSON.stringify(input),encoding:'utf8',timeout:10000,stdio:['pipe','pipe','pipe'],windowsHide:true}))
 return Array.isArray(out)&&cmd!=='list'?out:[out]
}
const add=input=>ledger('add',input)
let release
function latest(){
 if(!existsSync('Qingjian.apk'))return null
 const stamp=statSync('Qingjian.apk').mtimeMs
 if(release?.stamp!==stamp){
  // 构建脚本总是先写 manifest 再打包，直接读 manifest 即可，避免在服务进程里再拉起子进程
  const apk=read('Qingjian.apk')
  const xml=read('mobile/AndroidManifest.xml','utf8')
  release={stamp,version:Number(xml.match(/versionCode="(\d+)"/)[1]),name:xml.match(/versionName="([^"]+)"/)[1],sha256:createHash('sha256').update(apk).digest('hex')}
 }
 return release
}
function summary(){
 let rows=[]
 if(existsSync('账本.sqlite')){
 const db=new DatabaseSync('账本.sqlite',{readOnly:true})
 try{
 rows=db.prepare("SELECT id,data FROM items WHERE removed=0 ORDER BY json_extract(data,'$.date') DESC,id DESC LIMIT 80").all().map(({id,data})=>{
 const {date,time,merchant,category,type,cents}=JSON.parse(data)
 return {id,date,time,merchant,category,type,cents}
 })
 }finally{db.close()}
 }
 return {rows,update:latest()}
}
function changes(start){
 if(!Number.isSafeInteger(start)||start<0)throw Error()
 const update=latest()
 if(!existsSync('账本.sqlite'))return {rows:[],update,next:0,more:false}
 const db=new DatabaseSync('账本.sqlite',{readOnly:true})
 try{
 const events=db.prepare("SELECT h.rowid seq,i.id,i.removed,i.data FROM history h JOIN items i ON i.id=h.id WHERE h.rowid>? ORDER BY h.rowid LIMIT 33").all(start)
 const rows=events.slice(0,32).map(({id,removed,data})=>{
 if(removed)return {id,removed:true}
 const {ref,...item}=JSON.parse(data)
 return {id,...item}
 })
 return {rows,update,next:events[Math.min(31,events.length-1)]?.seq??start,more:events.length>32}
 }finally{db.close()}
}
const pending=new Set()
watchFile('Qingjian.apk',{persistent:false,interval:2500},()=>{
 if(!pending.size)return
 try{const x=latest();if(x)for(const cb of pending)cb(x.version)}catch{}
})
const digest=x=>createHash('sha256').update(x).digest('hex')
// 防火墙：Windows 默认 BlockInbound，没有放行规则时手机会连不上（“有时同步不上”的常见原因）
const FIREWALL_RULE='QingjianSync28473'
function firewallAllowed(){
 try{return execFileSync('netsh',['advfirewall','firewall','show','rule','name='+FIREWALL_RULE],{encoding:'utf8',windowsHide:true}).includes(FIREWALL_RULE)}catch{return false}
}
if(process.argv.includes('--status')){
 console.log('port',PORT,'bind 0.0.0.0')
 console.log('hosts',ipList.join(' '))
 console.log('cert-bytes',cert.length,'token-bytes',token.length)
 const rel=latest();console.log('latest-apk',rel?rel.name+' r'+rel.version:'none')
 let rows=0
 if(existsSync('账本.sqlite'))try{rows=new DatabaseSync('账本.sqlite',{readOnly:true}).prepare('SELECT count(*) c FROM items WHERE removed=0').get().c}catch{}
 console.log('ledger-rows',rows)
 console.log('firewall-rule',firewallAllowed()?'yes':'no')
 process.exit(0)
}
// 保持系统防火墙设置不变。短时诊断只保存操作类型和结果，不保存地址、账单或凭证。
const traceUntil=process.argv.includes('--diagnose')?Date.now()+15*60*1000:0
const trace=[]
function record(route,result,remote){
 if(Date.now()>traceUntil)return
 trace.push([new Date().toISOString(),remote?.includes('100.')?'mesh':'local',route,result].join(' '))
 if(trace.length>32)trace.shift()
 try{write('.private/sync-status.log',trace.join('\n')+'\n')}catch{}
}
const inviteFile='.private/invite.json',phoneFile='.private/phone.json'
if(process.argv.includes('--revoke'))for(const f of [inviteFile,phoneFile,'.private/pair-once'])if(existsSync(f))unlinkSync(f)
if(process.argv.includes('--rotate-shared'))process.exit(0)
function phoneAuth(auth){
 if(!/^Bearer [a-f0-9]{64}$/.test(auth)||!existsSync(phoneFile))return false
 try{return JSON.parse(read(phoneFile)).hash===digest(auth.slice(7))}catch{return false}
}
function serve(req,res){
 if(traceUntil>Date.now()&&['/activate','/append','/changes','/edit','/watch','/apk'].includes(req.url)){
  const ip=req.socket.remoteAddress
  record(req.url,'start',ip)
  res.once('close',()=>record(req.url,res.writableFinished?res.statusCode:'aborted',ip))
 }
 const end=(code,data)=>{res.writeHead(code,{'Content-Type':'application/json'});res.end(JSON.stringify(data))}
 const logErr=e=>{try{appendFileSync('.private/last-error.txt',new Date().toISOString()+' '+req.url+' '+(e&&e.stack||e)+'\n')}catch{}}
 const authHeader=req.headers.authorization||''
 if(req.method==='POST'&&req.url==='/activate'){
  if(!/^Bearer [a-f0-9]{64}$/.test(authHeader))return end(403,{})
  let body=''
  req.setEncoding('utf8')
  req.on('data',s=>{body+=s;if(body.length>256)req.destroy()})
  req.on('end',()=>{
   try{
    if(phoneAuth(authHeader))return end(200,{ok:true})
    if(!existsSync(inviteFile))return end(200,{ok:false})
    const current=JSON.parse(read(inviteFile))
    const code=JSON.parse(body).code
    if(current.expire<=Date.now()||!/^([a-f0-9]{48})$/.test(code)||digest(code)!==current.hash)return end(200,{ok:false})
    write(phoneFile,JSON.stringify({hash:digest(authHeader.slice(7))}))
    unlinkSync(inviteFile)
    return end(200,{ok:true})
   }catch{return end(400,{})}
  })
  return
 }
 if(req.method!=='POST'||!['/append','/summary','/receipt','/apk','/changes','/image','/watch','/edit'].includes(req.url)||(authHeader!=='Bearer '+token&&!phoneAuth(authHeader)))return end(403,{})
 if(req.url==='/watch'){
  if(pending.size>=12)return end(429,{})
  const version=Number(req.headers['x-installed'])
  if(!Number.isSafeInteger(version))return end(400,{})
  try{
   const current=latest()?.version||0
   if(current>version)return end(200,{version:current})
  }catch(e){logErr(e);return end(503,{})}
  const fn=n=>{if(!n||n>version){pending.delete(fn);end(200,{version:n})}}
  const timer=setTimeout(()=>fn(0),50000)
  pending.add(fn)
  res.on('close',()=>{clearTimeout(timer);pending.delete(fn)})
  return
 }
 if(req.url==='/image'){
  const buf=[];let n=0
  req.on('data',part=>{n+=part.length;if(n>6000000)req.destroy();else buf.push(part)})
  req.on('end',()=>{try{end(200,receipt(Buffer.concat(buf),add))}catch{end(400,{})}})
  return
 }
 if(req.url==='/summary'){try{return end(200,summary())}catch(e){logErr(e);return end(503,{})}}
 if(req.url==='/apk'){
 try{const apk=statSync('Qingjian.apk');res.writeHead(200,{'Content-Type':'application/vnd.android.package-archive','Content-Length':apk.size});return createReadStream('Qingjian.apk').on('error',()=>res.destroy()).pipe(res)}catch{return end(404,{})}}
 let s='';req.setEncoding('utf8');req.on('data',chunk=>{s+=chunk;if(s.length>(req.url==='/receipt'?8600000:65536))req.destroy()})
 req.on('end',()=>{
 try{
 if(req.url==='/changes')return end(200,changes(JSON.parse(s).after))
 if(req.url==='/receipt')return end(200,receipt(s,add))
 if(req.url==='/edit'){
  const b=JSON.parse(s)
  if(!Number.isSafeInteger(b.id)||b.id<=0||!['edit','remove'].includes(b.op||'edit'))throw Error()
  if(b.op==='remove'){const [r]=ledger('remove',{id:b.id});return end(200,{ok:true,result:r})}
  const input={id:b.id}
  for(const k of ['date','time','merchant','category','type','project','channel','note','amount'])if(b[k]!==undefined&&b[k]!==null)input[k]=String(b[k])
  const [r]=ledger('edit',input)
  return end(200,r&&r.status==='edit'?{ok:true,result:r}:{ok:false,result:r||null})
 }
 const batch=JSON.parse(s)
 if(!Array.isArray(batch)||batch.length>30)throw Error()
 const input=batch.map(({ref,date,time,merchant,category,type,channel,amount,note,project,confirmDistinct})=>{
 if(typeof ref!=='string'||!/^[a-f0-9-]{36}$/.test(ref))throw Error()
 return {ref,date,time,merchant,category,type:type||'支出',channel,amount,note:typeof note==='string'?note.slice(0,200):'手机记账',project:typeof project==='string'?project:'',confirmDistinct:confirmDistinct===true}
 })
 if(!input.length)return end(200,[])
 const result=add(input)
 end(200,result.map(r=>r.id&&(r.status==='add'||r.status==='已接收')?{r:'ok',id:r.id}:{r:'check'}))
 }catch{end(400,{})}
 })
}
const servers=new Map()
function listen(){
 const key='*'
 if(servers.has(key))return
 const server=https.createServer({pfx:read(pfx),passphrase,minVersion:'TLSv1.2',requestTimeout:30000},serve)
 server.on('error',e=>{servers.delete(key);if(e.code==='EADDRINUSE')process.exit(0);console.error('启动失败',e.code)})
 server.on('tlsClientError',(err,socket)=>record('tls',err.code||'error',socket.remoteAddress))
 server.listen(PORT,test?'127.0.0.1':'0.0.0.0',()=>console.log('青简同步已开启 0.0.0.0:'+PORT))
 servers.set(key,server)
}
listen()
if(!test)setInterval(listen,30000)
if(!test){
 const signal='.private/stop'
 if(process.argv.includes('--stop')){write(signal,randomBytes(16).toString('hex'));process.exit(0)}
 const startValue=existsSync(signal)?read(signal,'utf8'):''
 setInterval(()=>{if(existsSync(signal)&&read(signal,'utf8')!==startValue)process.exit(0)},2500)
}
