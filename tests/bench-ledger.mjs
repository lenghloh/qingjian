// Synthetic rows only. Measure the blocking CLI used by sync.mjs, including
// opening SQLite, exporting the dashboard cache and starting a fresh process.
import { DatabaseSync } from 'node:sqlite'
import { execFileSync } from 'node:child_process'
import { mkdtempSync, writeFileSync, copyFileSync, rmSync, readFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { performance } from 'node:perf_hooks'
import { strict as assert } from 'node:assert'
const cwd=mkdtempSync(join(tmpdir(),'qingjian-bench-'))
const file=name=>join(cwd,name)
const record={date:'2028-02-29',time:'12:15:00',type:'支出',merchant:'示例商户',category:'餐饮/午饭',channel:'手动记账',project:'',reimbursable:false,note:'示例',ref:'',cents:1700}
const median=values=>values.sort((a,b)=>a-b)[1]
try{
 copyFileSync(new URL('../ledger.mjs',import.meta.url),file('ledger.mjs'))
 writeFileSync(file('measure.mjs'),"import { writeFileSync } from 'node:fs'; process.once('exit',()=>writeFileSync('peak.txt',String(process.resourceUsage().maxRSS)))")
 for(const count of [1000,10000]){
  const db=new DatabaseSync(file('seed.sqlite'))
  db.exec('DROP TABLE IF EXISTS items; CREATE TABLE items(id INTEGER PRIMARY KEY, data TEXT NOT NULL, removed INTEGER DEFAULT 0); BEGIN')
  const add=db.prepare('INSERT INTO items(data) VALUES(?)')
  for(let i=0;i<count;i++)add.run(JSON.stringify({...record,ref:i.toString(16).padStart(64,'0'),cents:i+1}))
  db.exec('COMMIT')
  db.close()
  for(const cmd of ['list','add']){
   const input=JSON.stringify(Array.from({length:30},(_,i)=>({...record,ref:`00000000-0000-4000-8000-${String(i).padStart(12,'0')}`,amount:'17.00',confirmDistinct:true})))
   const ms=[],peak=[]
   for(let i=0;i<3;i++){
    copyFileSync(file('seed.sqlite'),file('账本.sqlite'))
    const start=performance.now()
    const out=execFileSync(process.execPath,['--import','./measure.mjs','ledger.mjs',cmd],{cwd,input,maxBuffer:16<<20,windowsHide:true})
    ms.push(Math.round(performance.now()-start))
    peak.push(+(Number(readFileSync(file('peak.txt')))/1024).toFixed(1))
    assert.equal(JSON.parse(out).length,cmd==='add'?30:count)
    const check=new DatabaseSync(file('账本.sqlite'),{readOnly:true})
    assert.equal(check.prepare('SELECT COUNT(*) AS n FROM items WHERE removed=0').get().n,count+(cmd==='add'?30:0))
    check.close()
   }
   console.log(JSON.stringify({node:process.version,count,cmd,medianBlockedMs:median(ms),medianPeakMiB:median(peak),ms,peak}))
  }
 }
}finally{rmSync(cwd,{recursive:true,force:true})}
