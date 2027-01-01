// Offline Android vector resources. Tabler Icons 3.34.1 (MIT, see mobile/res/raw/tabler_license.txt)
// and original Qingjian designs. Resource names are persisted, never their generated integer IDs.
import fs from 'node:fs'
import path from 'node:path'
const dir=process.argv[2]
if(!/^\.build\/runs\/[\da-f-]{36}\/vectors$/.test(dir))throw Error('Invalid build output')
const art=JSON.parse(fs.readFileSync('mobile/artwork.json','utf8'))
const drawable=path.join(dir,'res/drawable')
fs.mkdirSync(drawable,{recursive:true})
const keys=new Set(),shapes=new Set(),rows=[]
for(const [label,icons] of Object.entries(art)){
 const group=[]
 for(const [name,data] of Object.entries(icons)){
  if(!/^[a-z0-9_]+$/.test(name)||!/^M[0-9.mMlLhHvVcCsSqQtTaAzZ,\s-]+$/.test(data)||keys.has(name)||shapes.has(data))throw Error(name)
  keys.add(name);shapes.add(data);group.push(name)
  fs.writeFileSync(path.join(drawable,'qj_'+name+'.xml'),
    '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">'+
    '<path android:strokeColor="#ff000000" android:strokeWidth="1.8" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="'+data+'"/></vector>')
 }
 if(group.length<3)throw Error('Too few variants for '+label)
 rows.push('  {'+group.map(k=>JSON.stringify(k)).join(',')+'}')
}
fs.writeFileSync(path.join(dir,'IconCatalog.java'),
 'package cn.qingjian.book;\nfinal class IconCatalog{\n static final String[] GROUPS={'+Object.keys(art).map(g=>JSON.stringify(g)).join(',')+'};\n static final String[][] KEYS={\n'+rows.join(',\n')+'\n };\n}\n')
console.log(keys.size+' offline icons / '+rows.length+' groups')
