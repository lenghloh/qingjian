import crypto,{X509Certificate as awaitlessCert} from 'node:crypto'
import fs from 'node:fs'
import os from 'node:os'
import path from 'node:path'
import https from 'node:https'
import {spawn,execFileSync} from 'node:child_process'
import {once} from 'node:events'
import assert from 'node:assert/strict'
process.chdir(import.meta.dirname+'/..')
const cwd=fs.mkdtempSync(path.join(os.tmpdir(),'ledger-check-'))
for(const f of ['sync.mjs','ledger.mjs'])fs.copyFileSync(f,path.join(cwd,f))
// Public source trees have no test screenshot or Windows OCR binary.
const testOcr=!process.argv.includes('--no-ocr')
for(const name of testOcr?['.build/Receipt.exe','desktop/receipt.mjs']:['desktop/receipt.mjs']){
 fs.mkdirSync(path.dirname(path.join(cwd,name)),{recursive:true})
 fs.copyFileSync(name,path.join(cwd,name))
}
if(!process.env.JAVA_HOME&&fs.existsSync('.build/ocr/jbr/bin/keytool.exe'))process.env.JAVA_HOME=path.resolve('.build/ocr/jbr')
const p=spawn(process.execPath,['sync.mjs','--test'],{cwd,stdio:['ignore','pipe','inherit']})
const timer=setTimeout(()=>p.kill(),65000)
try{
 await Promise.race([once(p.stdout,'data'),once(p,'exit').then(()=>{throw Error('server stopped')})])
 const pair=JSON.parse(fs.readFileSync(path.join(cwd,'青简配对.pair.json')))
 function post(batch,key=pair.token,route='/append',v=3){return new Promise((resolve,reject)=>{
 const req=https.request({hostname:'127.0.0.1',port:28474,method:'POST',path:route,ca:new (awaitlessCert)(Buffer.from(pair.cert,'base64')).toString(),headers:{'x-installed':String(v),authorization:'Bearer '+key}},r=>{let s=[];r.on('data',d=>s.push(d));r.on('end',()=>resolve([r.statusCode,route==='/apk'?Buffer.concat(s):JSON.parse(Buffer.concat(s))]))});req.on('error',reject);req.end(Buffer.isBuffer(batch)?batch:JSON.stringify(batch))})}
 for(const route of ['/watch','/apk'])assert.equal((await post([],pair.token,route))[0],403)
 console.log('desktop update endpoints removed')
 const phone=crypto.randomBytes(32).toString('hex'),second=crypto.randomBytes(32).toString('hex')
 const code4=crypto.randomBytes(24).toString('hex')
 const invite=expire=>fs.writeFileSync(path.join(cwd,'.private','invite.json'),JSON.stringify({expire,hash:crypto.createHash('sha256').update(code4).digest('hex')}))
 const activate=key=>post({code:code4},key,'/activate')
 assert.equal((await post([],phone,'/summary'))[0],403)
 invite(Date.now()-1)
 assert.equal((await activate(phone))[1].ok,false)
 invite(Date.now()+10000)
 assert.equal((await activate(phone))[1].ok,true)
 assert.equal((await activate(phone))[1].ok,true)
 assert.equal((await activate(second))[1].ok,false)
 assert.equal((await post([],phone,'/summary'))[0],200)
 assert.equal((await post([],second,'/summary'))[0],403)
 console.log('offline invitation + private activation + retry + replay OK')
 const item={date:'2026-12-31',time:'09:10:11',ref:crypto.randomUUID(),merchant:'咖啡店',category:'餐饮',amount:'10.01',channel:'微信支付'}
 assert.equal((await post([item],'bad'))[0],403)
 const ack=(await post([item]))[1]
 assert.equal(ack.length,1);assert.equal(ack[0].r,'ok');assert.equal(ack[0].id,1)
 const ack2=(await post([item,{...item,ref:crypto.randomUUID()}]))[1]
 assert.equal(ack2[0].r,'ok');assert.equal(ack2[0].id,1);assert.equal(ack2[1].r,'check')
 const list=JSON.parse(execFileSync(process.execPath,['ledger.mjs','list'],{cwd}))
 assert.equal(list.length,1);assert.equal(list[0].cents,1001);console.log('HTTPS + dedup + id ack OK')
 for(const route of ['/receipt','/summary','/apk'])assert.equal((await post([], 'bad',route))[0],403)
 assert.equal((await post([],pair.token,'/pair'))[0],403)
 if(testOcr){
 const pic={image:fs.readFileSync('.build/example.png').toString('base64')}
 const [code,r]=await post(pic,pair.token,'/receipt')
 assert.equal(code,200);assert.equal(r.amount,'28.50');assert.equal(r.category,'餐饮');assert.equal(r.state,'已同步')
 assert.equal((await post(pic,pair.token,'/receipt'))[1].id,r.id)
 assert.equal((await post(fs.readFileSync('.build/example.png'),pair.token,'/image'))[1].id,r.id)
 }else{
  const extra=(await post([{...item,ref:crypto.randomUUID(),amount:'28.50'}]))[1]
  assert.equal(extra[0].r,'ok')
  console.log('Local-only OCR fixture tests skipped by --no-ocr')
 }
 const changes=async after=>(await post({after},pair.token,'/changes'))[1]
 const first=await changes(0)
 assert.equal(first.rows.length,2)
 assert.equal((await changes(first.next)).rows.length,0)
 console.log('QR, replay, expiry, incremental OK')
 const [status,summary]=await post([],pair.token,'/summary')
 assert.equal(status,200);assert.equal(summary.rows.length,2);assert.equal(summary.update,undefined)
 assert.equal(first.update,undefined)
 assert(!fs.readdirSync(path.join(cwd,'.private')).some(x=>x.endsWith('.tmp')))
 const edit=(cmd,input)=>execFileSync(process.execPath,['ledger.mjs',cmd],{cwd,input:JSON.stringify(input)})
 edit('add',Array.from({length:100},(_,i)=>({...item,ref:crypto.randomUUID(),amount:30+i})))
 let n=0,after=first.next
 for(;;){const a=await changes(after);n+=a.rows.length;after=a.next;if(!a.more)break}
 assert.equal(n,100)
 edit('edit',{id:1,merchant:'更新商户'})
 edit('remove',{id:2})
 const delta=await changes(after)
 assert.equal(delta.rows[0].merchant,'更新商户')
 assert(delta.rows[1].removed)
 console.log('100 rows + edit + deletion OK')
 const phoneItem={reimbursable:true,date:'2026-12-30',time:'20:00:00',ref:crypto.randomUUID(),merchant:'约妆',category:'妆造',type:'支出',amount:'100.00',note:'定庄定金',channel:'手动记账'}
 const pa=(await post([phoneItem],phone))[1];assert.equal(pa[0].r,'ok');const pcId=pa[0].id
 let d2=await changes(delta.next)
 assert.equal(d2.rows[0].reimbursable,true);assert.equal(d2.rows.length,1);assert.equal(d2.rows[0].note,'定庄定金');assert.equal(d2.rows[0].type,'支出');assert.equal(d2.rows[0].category,'妆造')
 const er=(await post({id:pcId,op:'edit',note:'庄尾款',category:'学习科研/AI/Gemini',project:'20270202 · 测试角色',amount:'280.00',time:'15:08:00'},phone,'/edit'))[1]
 assert.equal(er.ok,true)
 const d3=await changes(d2.next)
 assert.equal(d3.rows[0].note,'庄尾款');assert.equal(d3.rows[0].cents,28000);assert.equal(d3.rows[0].time,'15:08:00')
 assert.equal(d3.rows[0].category,'学习科研/AI/Gemini');assert.equal(d3.rows[0].project,'20270202 · 测试角色')
 assert.equal(d3.rows[0].reimbursable,true)
 let cursor=d3.next
 for(const project of ['测试角色','20240229 · 测试角色','20240229']){
  assert.equal((await post({id:pcId,op:'edit',project},phone,'/edit'))[1].ok,true)
  const echo=await changes(cursor)
  assert.equal(echo.rows.length,1)
  assert.equal(echo.rows[0].project,project)
  assert.equal(echo.rows[0].category,'学习科研/AI/Gemini')
  assert.equal(echo.rows[0].reimbursable,true)
  cursor=echo.next
 }
 // Readable tier notes need no new protocol fields. Clearing the tier keeps the full category.
 for(const note of ['ChatGPT Pro · 月付','']){
  const category='学习科研/AI/ChatGPT',merchant=note||'ChatGPT'
  assert.equal((await post({id:pcId,op:'edit',merchant,category,note},phone,'/edit'))[1].ok,true)
  const echo=await changes(cursor)
  assert.equal(echo.rows[0].category,category)
  assert.equal(echo.rows[0].merchant,merchant)
  assert.equal(echo.rows[0].note,note)
  cursor=echo.next
 }
 // Changes to a Cos role and a date event round-trip separately, including a return to a plain category.
 for(const [category,project] of [['Cosplay/假发','20240229 · 测试角色'],['交通/公交','20240229']]){
  assert.equal((await post({id:pcId,op:'edit',project,category},phone,'/edit'))[1].ok,true)
  const echo=await changes(cursor)
  assert.equal(echo.rows.length,1)
  assert.equal(echo.rows[0].category,category)
  assert.equal(echo.rows[0].project,project)
  cursor=echo.next
 }
 assert.equal((await post({id:pcId,op:'edit',project:'',reimbursable:false},phone,'/edit'))[1].ok,true)
 const toggled=await changes(cursor)
 assert.equal(toggled.rows[0].project,'');assert.equal(toggled.rows[0].reimbursable,false)
 const rr=(await post({id:pcId,op:'remove'},pair.token,'/edit'))[1];assert.equal(rr.ok,true)
 assert.equal((await post({id:pcId,op:'remove'},pair.token,'/edit'))[1].ok,true) // replay after a lost response
 const d4=await changes(toggled.next)
 assert.equal(d4.rows[0].removed,true)
 assert.equal((await post({id:pcId,op:'edit',note:'x'},'bad','/edit'))[0],403)
 console.log('phone note/category/amount/time edit + remove via /edit OK')
 // 两笔已确认的同商户同额消费，修改其中一笔不能被新增时的防重规则拦截。
 const twins=[0,1].map(i=>({...phoneItem,ref:crypto.randomUUID(),confirmDistinct:true,note:'备注'+i}))
 const [one,two]=(await post(twins,phone))[1]
 assert.ok(one.id&&two.id&&one.id!==two.id)
 const change={id:two.id,op:'edit',note:'修改第二笔',category:'摄影'}
 for(let retry=0;retry<2;retry++)assert.equal((await post(change,phone,'/edit'))[1].ok,true,'同额账单应按 ID 修改')
 const now=(await changes(d4.next)).rows
 assert.ok(now.some(r=>r.id===one.id&&r.note==='备注0'&&r.category===phoneItem.category))
 assert.ok(now.some(r=>r.id===two.id&&r.note===change.note&&r.category===change.category))
 assert.equal((await post(twins,phone))[1][1].id,two.id)
 assert.equal((await post([{...phoneItem,ref:crypto.randomUUID()}],phone))[1][0].r,'check')
 console.log('distinct same-amount records: edit and retry by ID, add dedup OK')
 // An interrupted append may leave only the phone's ref available for deletion.
 const beforeCancel=await changes(d4.next)
 const cancel={op:'remove',ref:twins[0].ref}
 assert.equal((await post(cancel,'bad','/edit'))[0],403)
 assert.equal((await post({...cancel,ref:''},phone,'/edit'))[0],400)
 for(const ref of [cancel.ref,cancel.ref,crypto.randomUUID()])
  assert.equal((await post({op:'remove',ref},phone,'/edit'))[1].ok,true)
 assert.deepEqual((await changes(beforeCancel.next)).rows,[{id:one.id,removed:true}])
 assert.equal((await post([twins[1]],phone))[1][0].id,two.id)
 console.log('lost append acknowledgement: withdraw by ref + idempotent replay OK')
 const longNote='ChatGPT Pro · '+'续费'.repeat(130)
 const longItem={...twins[0],ref:crypto.randomUUID(),note:longNote,merchant:longNote}
 const [longAck]=(await post([longItem],phone))[1]
 assert.ok(longAck.id)
 const echoed=(await changes(beforeCancel.next)).rows.find(row=>row.id===longAck.id)
 assert.equal(echoed.note,longNote);assert.equal(echoed.merchant,longNote)
 assert.equal((await post([{...longItem,ref:crypto.randomUUID(),note:'长'.repeat(513)}],phone))[0],400)
 console.log('long manual note round trip and overflow rejection OK')
 // A desktop deletion must survive a client replay after the append reply was lost.
 const source={...twins[0],ref:crypto.randomUUID()}
 const initial=(await post([source],phone))[1][0]
 assert.equal(initial.r,'ok')
 edit('remove',{id:initial.id})
 const checkpoint=(await changes(beforeCancel.next)).next
 for(let i=0;i<2;i++)assert.deepEqual((await post([source],phone))[1],[{r:'removed',id:initial.id}])
 assert.deepEqual((await changes(checkpoint)).rows,[])
 const replacement=(await post([{...source,ref:crypto.randomUUID()}],phone))[1][0]
 assert.equal(replacement.r,'ok');assert.notEqual(replacement.id,initial.id)
 console.log('Desktop deletion survives two append replays, new ref accepted OK')
 const mixed=[{...source,ref:crypto.randomUUID(),note:'长'.repeat(513)},
  ...Array.from({length:29},()=>({...source,ref:crypto.randomUUID(),note:'字'.repeat(512)}))]
 const [mixedStatus,mixedAck]=await post(mixed,phone)
 assert.equal(mixedStatus,200)
 assert.equal(mixedAck[0].r,'invalid')
 assert.equal(mixedAck.length,30)
 assert.equal(new Set(mixedAck.slice(1).filter(x=>x.r==='ok').map(x=>x.id)).size,29)
 mixed[0].note='修正后'
 const repaired=(await post(mixed,phone))[1]
 assert.equal(repaired[0].r,'ok')
 assert.deepEqual(repaired.slice(1),mixedAck.slice(1))
 const batch={...source,ref:crypto.randomUUID()}
 const [a,b]=JSON.parse(edit('add',[batch,batch]))
 assert.equal(a.id,b.id)
 assert.equal(b.status,'已接收')
 edit('edit',[{id:a.id,note:'新备注'},{id:a.id,merchant:'新商家'}])
 const result=JSON.parse(execFileSync(process.execPath,['ledger.mjs','list'],{cwd})).find(row=>row.id===a.id)
 assert.equal(result.note,'新备注');assert.equal(result.merchant,'新商家')
 edit('remove',[{id:a.id},{id:a.id}])
 assert.equal(JSON.parse(edit('add',batch))[0].status,'已删除')
 console.log('Mixed append isolates invalid row; in-batch edits, replays and deletes OK')
 if(testOcr)console.log('OCR, replay, cleanup, snapshot, authentication OK')
}finally{clearTimeout(timer);p.kill()}
