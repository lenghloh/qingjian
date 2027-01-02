import { DatabaseSync } from 'node:sqlite'
import { readFileSync, writeFileSync, renameSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { createHash } from 'node:crypto'
const home=dirname(fileURLToPath(import.meta.url))
const file=name=>join(home,name)
const cmd=process.argv[2]||'list'
const db=new DatabaseSync(file('账本.sqlite'))
db.exec(`PRAGMA busy_timeout=5000;
CREATE TABLE IF NOT EXISTS items(id INTEGER PRIMARY KEY, data TEXT NOT NULL, removed INTEGER DEFAULT 0);
CREATE TABLE IF NOT EXISTS history(at TEXT DEFAULT CURRENT_TIMESTAMP, action TEXT, id INTEGER, previous TEXT);`)
const all=()=>db.prepare('SELECT id,data FROM items WHERE removed=0 ORDER BY id DESC').all().map(r=>({id:r.id,...JSON.parse(r.data)}))
function check(ok,msg){if(!ok) throw Error(msg)}
function clean(obj){
 const {date,time='',merchant,category,amount,type='支出',project='',channel='',note='',ref=''}=obj
 const d=new Date(date+'T00:00:00Z')
 check(/^\d{4}-\d\d-\d\d$/.test(date)&&isFinite(d)&&d.toISOString().slice(0,10)===date,'日期无效')
 check(!time||/^([01]\d|2[0-3]):[0-5]\d(:[0-5]\d)?$/.test(time),'时间无效')
 check([category,time,project,channel,ref].every(s=>typeof s==='string'&&s.length<=200)&&category.trim(),'字段无效')
 // Manual bills can also use their full note as the payee. Reject oversized
 // input rather than acknowledging a silently shortened mobile note.
 check([merchant,note].every(s=>typeof s==='string'&&s.length<=512)&&merchant.trim(),'商户或备注无效')
 check(['支出','收入','退款','转账','还款','垫付','收回'].includes(type),'交易类型无效')
 check(/^\d{1,9}(\.\d{1,2})?$/.test(amount)&&Number(amount)>0,'金额无效')
 return {date,time,reimbursable:type==='支出'&&obj.reimbursable===true,merchant:merchant.trim(),category:category.trim(),cents:Math.round(Number(amount)*100),type,project,channel,note,ref:ref?createHash('sha256').update(ref.trim()).digest('hex'):''}
}
const results=[]
db.exec('BEGIN IMMEDIATE')
try{
 if(cmd!=='list'){
 const input=JSON.parse(readFileSync(0,'utf8').replace(/^\uFEFF/,''))
 for(const obj of Array.isArray(input)?input:[input]){
  const rows=all(), old=cmd!=="add"&&rows.find(x=>x.id===obj.id)
  check(['add','edit','remove'].includes(cmd),'未知操作')
  // A retry after a lost acknowledgement must not create a second history entry.
  if(cmd==='remove'&&!old&&Number.isSafeInteger(obj.id)&&db.prepare('SELECT 1 FROM items WHERE id=? AND removed=1').get(obj.id)){
   results.push({status:cmd,id:obj.id});continue
  }
  if(cmd!=='add') check(old,'未找到记录')
  let id=obj.id
  if(cmd==='remove') db.prepare('UPDATE items SET removed=1 WHERE id=?').run(id)
  else{
   const x=clean(old?{...old,amount:old.cents/100,ref:'',...obj}:obj)
   if(old&&obj.ref===undefined)x.ref=old.ref
   // 已有记录通过 id 定位。相似金额、商户和时间只用于检查新增，编辑仍校验唯一来源。
   const dup=(x.ref&&rows.find(y=>y.id!==old?.id&&x.ref===y.ref))||rows.find(y=>y.id!==old?.id&&x.type===y.type&&((x.ref&&x.ref===y.ref)||(!old&&!obj.confirmDistinct&&x.date===y.date&&x.cents===y.cents&&(!x.time||!y.time||Math.abs(Number(x.time.slice(0,2))*60+Number(x.time.slice(3,5))-Number(y.time.slice(0,2))*60-Number(y.time.slice(3,5)))<=3||x.merchant===y.merchant))))
   if(dup&&x.ref&&dup.ref===x.ref){results.push({status:"已接收",id:dup.id});continue}
   if(dup){results.push({status:'疑似重复，未写入',existing:dup.id,merchant:x.merchant});continue}
   // 网络中断后同一修改可能重发，避免重复追加历史。
   if(old&&Object.keys(x).every(k=>x[k]===old[k])){results.push({status:cmd,id});continue}
   if(old)db.prepare('UPDATE items SET data=? WHERE id=?').run(JSON.stringify(x),id)
   else id=db.prepare('INSERT INTO items(data) VALUES(?)').run(JSON.stringify(x)).lastInsertRowid
  }
  db.prepare('INSERT INTO history(action,id,previous) VALUES(?,?,?)').run(cmd,id,old?JSON.stringify(old):null)
  results.push({status:cmd,id})
 }
 }
 db.exec('COMMIT')
 db.exec('BEGIN IMMEDIATE')
 const current=all().map(({ref,...x})=>x)
 writeFileSync(file('view-'+process.pid+'.tmp'),'window.updateLedger('+JSON.stringify(current)+')')
 renameSync(file('view-'+process.pid+'.tmp'),file('账目.js'))
 db.exec('COMMIT')
 console.log(JSON.stringify(cmd==='list'?current:results))
} finally {db.close()}
