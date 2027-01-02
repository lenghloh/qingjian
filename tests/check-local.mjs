import {DatabaseSync} from 'node:sqlite'
import {readFileSync} from 'node:fs'
import assert from 'node:assert/strict'
import {runInNewContext} from 'node:vm'
process.chdir(import.meta.dirname+'/..')
// Exercise only the dashboard's pure project helpers, without executing its file loader.
const html=readFileSync('我的账本.html','utf8')
const start=html.indexOf('function projectParts('),end=html.indexOf('function filterRows(',start)
assert.ok(start>=0&&end>start)
const {projectOptions,matchesProject}=runInNewContext(html.slice(start,end)+'\n;({projectOptions,matchesProject})')
const topics=['CP10 · 昔涟','CP2 · 昔涟','CP2','昔涟','  CP2 ·   遐蝶  ','昔涟外拍','A·B',null,'',undefined]
const names=Array.from(projectOptions(topics.map(project=>({project}))))
assert.deepEqual(names,['CP10','CP2','昔涟','遐蝶','昔涟外拍','A·B'].sort((a,b)=>a.localeCompare(b,'zh-CN',{numeric:true})))
assert.equal(topics.filter(v=>matchesProject(v,'昔涟')).length,3)
assert.equal(topics.filter(v=>matchesProject(v,'CP2')).length,3)
assert.equal(topics.filter(v=>matchesProject(v,'')).length,topics.length)
assert.equal(matchesProject('CP2 · 昔涟','CP'),false)
assert.equal(matchesProject('A·B','A'),false)
console.log('Project options + exact activity and role filters OK')
const read=name=>readFileSync('mobile/'+name+'.java','utf8')
const store=read('LocalStore')+read('Store'), screen=read('Screen'), sync=read('Sync')
const active=store.match(/LOCAL_ROWS="([^"]+)"/)[1]
const resolve=src=>src.replaceAll('"+Store.LOCAL_ROWS+"',active)
const sql=(src,start)=>resolve(src).split('"').find(x=>x.startsWith(start))
const exp=read('LedgerExport').split('String QUERY=')[1].split(';')[0].trim().replace(/Store\.LOCAL_ROWS/gu,JSON.stringify(active))
const all=Array.from(exp.matchAll(/"([^"]+)"/g),m=>m[1]).join('')
const list=sql(screen,'SELECT id,data FROM entries')
// Execute the Android snapshot SQL verbatim for both new and upgraded ledgers.
const unionExpression=read('LedgerRows').split('final String SQL=')[1].split(';')[0]
 .replace('Screen.LOCAL_RANGE',JSON.stringify(list))
const snapshot=Array.from(unionExpression.matchAll(/"([^"]+)"/g),m=>m[1]).join('')
const upload=sql(sync,'SELECT id,data FROM entries')
const schema=Array.from(store.matchAll(/execSQL\("(CREATE [^"]+)"/g),m=>m[1])
for(const upgrade of [true,false]){
 const db=new DatabaseSync(':memory:')
 const record={date:'2020-12-31',time:'12:00:00',type:'支出',cents:1230,note:'测试项目'}
 if(upgrade){
  db.exec('CREATE TABLE mirror(id INTEGER PRIMARY KEY,day TEXT,clock TEXT,merchant TEXT,category TEXT,kind TEXT,cents INTEGER,channel TEXT,project TEXT,memo TEXT)')
  db.exec("INSERT INTO mirror(id,kind,cents) VALUES(5,'支出',100)")
  db.exec(sql(store,'ALTER TABLE mirror'))
  assert.equal(db.prepare('SELECT reimbursable FROM mirror WHERE id=5').get().reimbursable,0)
  db.exec('DELETE FROM mirror')
  db.exec('CREATE TABLE entries(id TEXT PRIMARY KEY,stamp INTEGER, data TEXT,state TEXT)')
  db.prepare('INSERT INTO entries VALUES(?,?,?,?)').run('old',0,JSON.stringify(record),'待同步')
 }
 for(const create of schema)if(!create.includes('localday'))db.exec(create)
 if(upgrade){
  db.exec(sql(store,'ALTER TABLE entries'))
  for(const item of db.prepare(sql(store,'SELECT id,data FROM entries WHERE day IS NULL')).all())
   db.prepare(sql(store,'UPDATE entries SET day=')).run(JSON.parse(item.data).date,item.id)
 }
 db.exec(schema.find(s=>s.includes('localday')))
 const select=()=>db.prepare(list).all('2020-12-01','2020-12-31')
 assert.equal(select().length,Number(upgrade))
 if(upgrade)assert.deepEqual(JSON.parse(select()[0].data),record)
 const ins=db.prepare(sql(store,'INSERT OR REPLACE INTO entries'))
 for(let i=0;i<75;i++)ins.run('id'+i,i+1,JSON.stringify(record),'本机',record.date)
 const notice=db.prepare(sql(store,'INSERT OR IGNORE INTO entries'))
 notice.run('missing',81,'{}','缺金额',record.date)
 notice.run('notice',82,JSON.stringify(record),'本机',record.date)
 // A cancelled upload is neither an expense nor a fresh append candidate.
 ins.run('cancel',0,JSON.stringify({ref:'test',_withdraw:true}),'撤回中',record.date)
 assert.equal(db.prepare(sql(sync,"SELECT id,data FROM entries WHERE state='撤回中'")).get().id,'cancel')
 assert.equal(db.prepare(upload).all().some(row=>row.id==='cancel'),false)
 db.exec("INSERT INTO mirror VALUES(11,'2020-10-01','14:20:00','商户','购物','支出',200,'微信支付','','已在手机保存',1)")
 assert.equal(select().length,76+Number(upgrade))
 const edited={...record,category:'学习科研/AI/Gemini',project:'20270202 · 测试角色',date:'2021-01-01',note:'新备注'}
 db.prepare(sql(store,'UPDATE entries SET data=')).run(JSON.stringify(edited),90,edited.date,'id1')
 db.prepare(sql(store,'DELETE FROM entries WHERE id=')).run('id2')
 assert.equal(select().length,74+Number(upgrade))
 const exported=db.prepare(all).all()
 assert.equal(exported.length,76+Number(upgrade))
 assert.deepEqual(JSON.parse(exported[0].data),edited)
 assert.equal(exported.at(-1).reimbursable,1)
 assert.equal(exported.at(-1).memo,'已在手机保存')
 const readBoth=(lo,hi)=>db.prepare(snapshot).all(lo,hi,lo,hi)
 const combinedLedgerRows=readBoth('0000-00-00','9999-99-99')
 assert.equal(combinedLedgerRows.length,exported.length)
 assert.equal(combinedLedgerRows.filter(v=>v.id===11&&v.reimbursable===1).length,1)
 assert.deepEqual(readBoth(edited.date,edited.date).map(v=>v.id),['id1'])
 assert.ok(!combinedLedgerRows.some(v=>['cancel','missing','id2'].includes(v.id)))
 // A partial batch edit reads the old project, kind, day and category from the same mirror row.
 const source=db.prepare(sql(screen,'SELECT project,kind,day,category FROM mirror WHERE id=')).get(11)
 assert.equal(source.kind,'支出')
 assert.equal(source.category,'购物')
 assert.equal(source.project,'')
 assert.equal(source.day,exported.at(-1).day)
 const combined=db.prepare(sql(read('Topics'),'SELECT data FROM entries WHERE')).all(' · ')
 assert.equal(combined.length,1)
 assert.deepEqual(JSON.parse(combined[0].data),edited)
 let batches=[]
 for(;;){
  const batch=db.prepare(upload).all()
  if(!batch.length)break
  batches.push(batch.length)
  for(const row of batch)if(row.id==='id1'){
   const data=JSON.parse(row.data)
   assert.equal(data.category,'学习科研/AI/Gemini')
   assert.equal(data.project,'20270202 · 测试角色')
  }
  for(const row of batch)db.prepare(sql(store,'DELETE FROM entries WHERE id=')).run(row.id)
 }
 assert.deepEqual(batches,[30,30,15+Number(upgrade)])
 const withdraw=db.prepare(sql(sync,"DELETE FROM entries WHERE id=? AND state='撤回中'"))
 assert.equal(withdraw.run('missing').changes,0)
 assert.equal(withdraw.run('cancel').changes,1)
 assert.equal(db.prepare('SELECT count(*) AS n FROM entries').get().n,1)
 console.log(upgrade?'Upgrade from 0.7':'New local book','OK. Month query, edit, delete, notification, export and later sync batches',batches)
 db.close()
}
