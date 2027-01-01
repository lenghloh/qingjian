import {execFileSync} from 'node:child_process'
import {randomUUID,createHash} from 'node:crypto'
import {writeFileSync,unlinkSync} from 'node:fs'
import path from 'node:path'
export function parseReceipt(text){
 const s=text.replace(/[ \t\r]/g,'').replaceAll('：',':').replaceAll('·','.').replaceAll('．','.').replaceAll('￥','¥')
 if(!/支付成功|付款成功|交易成功|已支付|已付款|支付凭证/.test(s)||/待付款|退款|还款|充值|转账|收款成功|失败|取消|优惠|未支付|外币|美元|日元|港币|余额|汇率|待支付/.test(s))return
 const amounts=[...s.matchAll(/(?:¥|(?:实付金额|支付金额|付款金额):?)[-−]?(\d{1,8}\.\d{2})(?![\d,.])|(?<![.\d,])(\d{1,8}\.\d{2})元/g)]
 if(amounts.length!==1)return
 const amount=amounts[0][1]||amounts[0][2]
 if(Number(amount)<=0)return
 const dates=[...s.matchAll(/(20\d\d)[一年月./-](\d{1,2})[一月./-](\d{1,2})日?\n?(\d{1,2}):(\d\d)(?::(\d\d))?/g)]
 if(dates.length!==1)return
 const [,y,m,d,h,min,sec]=dates[0],pad=x=>x.padStart(2,'0')
 const date=[y,pad(m),pad(d)].join('-'),time=[pad(h),min,sec].filter(Boolean).join(':')
 const dt=new Date(date+'T'+time)
 if(isNaN(dt)||dt.getDate()!==+d||dt>Date.now()+86400000)return
 const merchant=s.match(/(?:^|\n)(?:商户名称|商家名称|商户|商家|收款方|商家全称):?\n?([^\n]{1,40})(?:\n|$)/)?.[1]
 if(!merchant||/[0-9]{6}|时间|订单|金额|支付方式|[<>]/.test(merchant))return
 const category=[['餐饮',/咖啡|奶茶|外卖|餐厅|饭店|瑞幸|蜜雪|肯德基/],['交通',/地铁|公交|滴滴|铁路/],['购物',/超市|便利店/],['Cosplay',/假发|妆造/],['医疗',/医院|药房/]].find(([,re])=>re.test(merchant))?.[0]||'待分类'
 return {date,time,merchant,amount,category,channel:'手机截图',note:'青简截图识别'}
}
export function receipt(payload,add){
 const image=Buffer.isBuffer(payload)?payload:JSON.parse(payload).image
 if((!Buffer.isBuffer(image)&&typeof image!=='string')||image.length>8500000)throw Error()
 const bytes=Buffer.isBuffer(image)?image:Buffer.from(image,'base64')
 if(bytes.readUInt16BE(0)!==0xffd8&&bytes.readUInt32BE(0)!==0x89504e47)throw Error()
 const file=path.resolve('.private',randomUUID()+'.tmp')
 writeFileSync(file,bytes,{flag:'wx'})
 try{
 const raw=execFileSync(path.resolve('.build/Receipt.exe'),[file],{timeout:18000,windowsHide:true,stdio:['ignore','pipe','pipe'],encoding:'utf8'})
 const item=parseReceipt(raw)
 if(!item)return {state:'核对截图'}
 item.ref='screenshot-'+createHash('sha256').update(bytes).digest('hex')
 const [result]=add([item])
 if(!result.id)return {state:'疑似重复',...item}
 return {...item,state:'已同步',id:result.id}
 }finally{unlinkSync(file)}
}
