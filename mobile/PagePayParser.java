package cn.qingjian.book;

import java.util.*;
import java.util.regex.*;

// No Android dependencies. Null means reject the page. An empty amount permits one OCR retry.
final class PagePayParser {
 static final String SUCCESS="(?:支付成功|付款成功|支付完成|付款完成|交易成功)";
 static final String PAID="(?:实际支付|实付金额|实付|付款金额|支付金额|已支付)";
 static final String WHO="(?:商户名称|商家名称|收款方|商户|商家|支付给|付款给)";
 static final Pattern BAD=Pattern.compile("聊天|输入消息|已收钱|已收款|成功收款|收钱成功|确认收钱|领取转账|对方向你|向你转账|转入|收到转账|待你收款|立即转账|确认转账|发起转账|请输入|输入金额|确认收款按钮|重新转账|再转一笔确认|消息记录|发消息|发送消息|按住说话|群聊|输入密码|支付密码|验证码|待付|待支付|未支付|未付款|等待支付|确认付款|确认支付|立即支付|支付中|失败|交易关闭|已关闭|取消支付|退款|退回|撤销|红包(?!抵扣)|收款码|付款码|收款成功|账单列表|账单明细|交易记录|交易列表|支付记录|本月支出|本月收入|美元|港币|日元|欧元|韩元");
 static final Pattern NOISE=Pattern.compile("优惠|立减|满减|积分|余额|额度|原价|抵扣|折扣|广告|返现|补贴|折后省|已省|折抵|领取|奖励|红包|推荐|限时|福利|可用|送你|最高|代金券|到账|赚取|订单金额");
 static final Pattern NUMBER_LABEL=Pattern.compile("取餐[号码]|排队[号码]|尾号|订单[号码]|单号|交易号|流水号|编号|卡号|桌号");
 static final Pattern REFERENCE=Pattern.compile("(交易单号|交易号|商户订单号|订单编号|订单号|付款单号|流水号)\\s*[：:]?\\s*([a-zA-Z0-9_-]{6,80})(?![a-zA-Z0-9_*…•●·-]|\\.\\.)");
 // Keep the kind of reference, never the original order number.
 static String fingerprint(String value){
  return UUID.nameUUIDFromBytes(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
 }
 static String[] identify(String[] fields,String text){
  Matcher m=REFERENCE.matcher(text);
  if(!m.find())return fields;
  String label=m.group(1),number=m.group(2);
  if(number.matches("(?i).*(?:x{3,}|_{3,}|-{3,}).*"))return fields;
  String kind=label.startsWith("交易")?"trade":label.startsWith("订单")?"order":
    label.startsWith("商户")?"merchant":label.startsWith("流水")?"serial":"payment";
  String[] result=Arrays.copyOf(fields,5);
  if(result[3]==null)result[3]="";
  result[4]=kind+":"+fingerprint(number);return result;
 }
 static String reference(String[] fields){return fields.length>4&&fields[4]!=null?fields[4]:"";}
 static boolean sameReference(String a,String b){
  if(a.isEmpty()||b.isEmpty())return false;
  // Existing 1.3.52 receipts have an unprefixed fingerprint.
  if(a.indexOf(':')<0||b.indexOf(':')<0)return a.substring(a.indexOf(':')+1).equals(b.substring(b.indexOf(':')+1));
  return a.equals(b);
 }
 static boolean distinctReferences(String a,String b){
  if(a.isEmpty()||b.isEmpty()||a.equals(b))return false;
  int p=a.indexOf(':'),q=b.indexOf(':');
  return p==q&&(p<0||a.regionMatches(0,b,0,p));
 }
 static final Pattern MONEY=Pattern.compile("^(?:"+SUCCESS+"|"+PAID+")?[：:]?(?:人民币)?([¥￥]?)([0-9]{1,8}(?:\\.[0-9]{1,2})?)(元?)$");
 static String clean(String v){return v==null?"":v.replaceAll("[\\s　]+","");}
 static final String TRANSFER="(?:转账成功|已转出|待对方收款|已转账|转账完成|转账已提交)";
 static boolean heading(String line){return clean(line).matches("待.{1,32}确认收款")||clean(line).matches("(?:"+TRANSFER+"|"+SUCCESS+")"+"[！!]?(?:[：:]?[¥￥][0-9]+(?:\\.[0-9]{1,2})?元?)?");}
 static boolean merchant(String v){
  return v.length()>=2&&v.length()<=38&&v.matches(".*[\\p{IsHan}A-Za-z].*")&&!NOISE.matcher(v).find()&&!NUMBER_LABEL.matcher(v).find()
   &&!v.matches(".*("+SUCCESS+"|"+PAID+"|"+WHO+"|付款|支付|交易|明细|完成|详情|订单|单号|编号|返回|查看|时间|方式|银行卡|零钱|银行|钱包|按钮|服务|更多|首页|[¥￥]|[0-9]{6,}).*");
 }
 static boolean noiseLabel(String line){
  return (NOISE.matcher(line).find()||NUMBER_LABEL.matcher(line).find())&&!line.matches(".*[0-9].*");
 }
 static boolean transfer(String[] f){return f!=null&&f.length>3&&"个人转账".equals(f[3]);}
 static String[] parse(String channel,List<String> lines){return parse(channel,lines,false);}
 static String[] parse(String channel,List<String> lines,boolean result){
  boolean transfer=result,confirmed=false,ordinary=false,mention=false;
  String recipient="";List<String> normalized=new ArrayList<>();
  for(String line:lines){
   String v=clean(line);
   if(BAD.matcher(v).find())return null;
   if(v.contains("转账"))mention=true;
   if(v.matches("转账金额[：:]?.*"))transfer=true;
   if(heading(v)&&v.matches(TRANSFER+".*")){
    confirmed=true;transfer=true;
    v=v.replaceFirst("^"+TRANSFER,"支付成功");
   }else if(heading(v))ordinary=true;
   Matcher who=Pattern.compile("^(?:向(.{1,32})转账|待(.{1,32})确认收款|转账给[：:]?(.{1,32})|收款人[：:]?(.{1,32}))$").matcher(v);
   if(who.matches()){
    for(int i=1;i<=4;i++)if(who.group(i)!=null)recipient=who.group(i);
    if(v.startsWith("待"))confirmed=true;
    transfer=true;v="收款方："+recipient;
   }
   normalized.add(v.replaceFirst("^转账金额","付款金额"));
  }
  if(!transfer)return mention?null:payment(channel,lines);
  if(!("微信支付".equals(channel)||"支付宝".equals(channel))||!confirmed&&!ordinary)return null;
  // A result can show both a payment title and a second pending-collection status.
  boolean seen=false;
  for(int i=0;i<normalized.size();i++){
   String v=normalized.get(i);if(!heading(v))continue;
   String rest=v.replaceFirst("^"+SUCCESS+"[！!]?[：:]?","");
   normalized.set(i,(seen?"":"支付成功")+rest);seen=true;
  }
  if(!seen)normalized.add(0,"支付成功");
  String[] f=payment(channel,normalized);
  if(f==null)return null;
  if(!recipient.isEmpty()&&!recipient.matches(".*[0-9]{6,}.*"))f[1]=recipient;
  if(f[1].matches(".*(转账|转出|对方收款|收款时间|24小时).*"))f[1]="";
  return identify(new String[]{f[0],f[1],"待分类","个人转账"},String.join("\n",lines));
 }
 static String[] payment(String channel,List<String> lines){
  List<String> a=new ArrayList<>();int title=-1;
  for(String raw:lines){
   String v=clean(raw).replaceFirst("^("+SUCCESS+")[！!]","$1");
   if(v.isEmpty())continue;
   if(BAD.matcher(v).find())return null;
   if(heading(v)){
    if(title>=0&& !a.get(title).equals(v))return null;
    if(title>=0)continue;
    title=a.size();
   }
   a.add(v);
  }
  if(title<0||title>5)return null;
  int rank=0,pos=-1;String name="",amount="";boolean ambiguous=false;
  for(int i=0;i<a.size();i++){
   String v=a.get(i),prev=i>0?a.get(i-1):"";
   if(v.matches(WHO+".*")){
    String n=v.replaceFirst("^"+WHO+"[：:]?","");
    if(n.isEmpty()&&i+1<a.size())n=a.get(i+1);
    if(merchant(n))name=n;
   }
   if(NOISE.matcher(v).find())continue;
   String label=prev.matches("[¥￥]")&&i>1?a.get(i-2):prev;
   boolean paid=v.matches(PAID+".*")||label.matches(PAID+"[：:]?[¥￥]?");
   if(!paid&&(noiseLabel(prev)||prev.matches("[¥￥]")&&i>1&&noiseLabel(a.get(i-2))))continue;
   Matcher m=MONEY.matcher(v);
   if(!m.matches())continue;
   if(Double.parseDouble(m.group(2))<=0){if(paid)return null;continue;}
   boolean currency=!m.group(1).isEmpty()||!m.group(3).isEmpty()||prev.matches("[¥￥]")||
      v.startsWith("人民币")||(i+1<a.size()&&"元".equals(a.get(i+1)));
   // A bare integer near a success title can be a pickup code. Equally
   // credible amounts that disagree must not be resolved by proximity.
   if(!currency&&!paid&&!(i==title+1&&v.matches("[0-9]{1,5}\\.[0-9]{2}")))continue;
   if(!paid&&Math.abs(i-title)>(currency?8:2))continue;
   int score=paid?3:currency?2:1;
   if(score>rank){rank=score;pos=i;amount=m.group(2);ambiguous=false;}
   else if(score==rank&&Double.parseDouble(amount)!=Double.parseDouble(m.group(2)))ambiguous=true;
  }
  if(ambiguous)return null;
  if(name.isEmpty()&&pos>=0)for(int j:new int[]{pos+1,pos-1,pos+2,pos-2}){
   if(j>=0&&j<a.size()&&merchant(a.get(j))&&!channel.equals(a.get(j))&&(j==0||!NOISE.matcher(a.get(j-1)).find())){
    name=a.get(j);break;
   }
  }
  return identify(new String[]{amount,name,Journal.classify(name)},String.join("\n",a));
 }
}
