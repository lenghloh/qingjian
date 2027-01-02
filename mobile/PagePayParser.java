package cn.qingjian.book;

import java.util.*;
import java.util.regex.*;

// No Android dependencies. Null means reject the page. An empty amount permits one OCR retry.
final class PagePayParser {
 static final String SUCCESS="(?:支付成功|付款成功|支付完成|付款完成|交易成功)";
 static final String PAID="(?:实际支付|实付金额|实付|付款金额|支付金额|已支付)";
 static final String WHO="(?:商户名称|商家名称|收款方|商户|商家|支付给|付款给)";
 static final Pattern BAD=Pattern.compile("聊天|输入消息|消息记录|发消息|发送消息|按住说话|群聊|输入密码|支付密码|验证码|待付|待支付|未支付|未付款|等待支付|确认付款|确认支付|立即支付|支付中|失败|交易关闭|已关闭|取消支付|退款|退回|撤销|转账|红包(?!抵扣)|收款码|付款码|收款成功|账单列表|账单明细|交易记录|交易列表|支付记录|本月支出|本月收入|美元|港币|日元|欧元|韩元");
 static final Pattern NOISE=Pattern.compile("优惠|立减|满减|积分|余额|额度|原价|抵扣|折扣|广告|返现|补贴|折后省|已省|折抵|领取|奖励|红包|推荐|限时|福利|可用|送你|最高|代金券|到账|赚取|订单金额");
 static final Pattern MONEY=Pattern.compile("^(?:"+SUCCESS+"|"+PAID+")?[：:]?(?:人民币)?([¥￥]?)([0-9]{1,8}(?:\\.[0-9]{1,2})?)(元?)$");
 static String clean(String v){return v==null?"":v.replaceAll("[\\s　]+","");}
 static boolean heading(String line){return clean(line).matches(SUCCESS+"[！!]?(?:[：:]?[¥￥][0-9]+(?:\\.[0-9]{1,2})?元?)?");}
 static boolean merchant(String v){
  return v.length()>=2&&v.length()<=38&&v.matches(".*[\\p{IsHan}A-Za-z].*")&&!NOISE.matcher(v).find()
   &&!v.matches(".*("+SUCCESS+"|"+PAID+"|"+WHO+"|付款|支付|交易|明细|完成|详情|订单|单号|编号|返回|查看|时间|方式|银行卡|零钱|银行|钱包|按钮|服务|更多|首页|[¥￥]|[0-9]{6,}).*");
 }
 static boolean noiseLabel(String line){
  return NOISE.matcher(line).find()&&!line.matches(".*[0-9].*");
 }
 static String[] parse(String channel,List<String> lines){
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
   boolean paid=v.matches(PAID+".*")||prev.matches(PAID+"[：:]?");
   if(!paid&&(noiseLabel(prev)||prev.matches("[¥￥]")&&i>1&&noiseLabel(a.get(i-2))))continue;
   Matcher m=MONEY.matcher(v);
   if(!m.matches()||Double.parseDouble(m.group(2))<=0)continue;
   boolean adjacent=i==title+1||prev.matches("[¥￥]")&&i==title+2;
   boolean currency=!m.group(1).isEmpty()||!m.group(3).isEmpty()||prev.matches("[¥￥]");
   if(!currency&&!paid&&(!adjacent||!v.matches("[0-9]{1,5}(?:\\.[0-9]{1,2})?")))continue;
   if(!paid&&Math.abs(i-title)>5)continue;
   int score=paid?4:i==title||adjacent?3:2;
   if(score>rank){rank=score;pos=i;amount=m.group(2);ambiguous=false;}
   else if(score==rank&&Double.parseDouble(amount)!=Double.parseDouble(m.group(2)))ambiguous=true;
  }
  if(ambiguous)return null;
  if(name.isEmpty()&&pos>=0)for(int j:new int[]{pos+1,pos-1,pos+2,pos-2}){
   if(j>=0&&j<a.size()&&merchant(a.get(j))&&!channel.equals(a.get(j))&&(j==0||!NOISE.matcher(a.get(j-1)).find())){
    name=a.get(j);break;
   }
  }
  return new String[]{amount,name,Journal.classify(name)};
 }
}
