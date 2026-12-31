package cn.qingjian.book;
import java.util.regex.*;
final class Parse {
 static final Pattern amount=Pattern.compile("(?:[¥￥]\\s*([0-9]+(?:\\.[0-9]{1,2})?)(?![0-9.])|(?<![0-9.,])([0-9]+(?:\\.[0-9]{1,2})?)\\s*元)");
 static String[] read(String title,String body){
  String s=(title+" "+body).trim().replace("人民币","");
  if(s.matches(".*(待付款|未支付|未付款|预计|待扣款|待确认|将于|即将|未成功).*"))return null;
  if(!title.matches("(?:微信支付|支付宝|支付宝支付|支付成功|付款成功|消费提醒|支付凭证|付款凭证|交易提醒|微信支付凭证)(?:[ ：:].*)?"))return null;
  if(!s.matches(".*(支付成功|付款成功|成功付款|成功支付|已支付|已付款|支付凭证|付款凭证|支出|消费成功|消费人民币|消费[ ：:¥￥0-9]|扣款成功).*")||s.matches(".*(退款|退回|验证码|失败|撤销|收款成功|转账|红包|还款|充值|待支付|美元|日元|港币|优惠券|英镑|欧元|新加坡元|韩元|港元|澳元|测试消息|[0-9],[0-9]).*"))return null;
  Matcher m=amount.matcher(s);
  if(!m.find())return null;
  if(s.substring(0,m.start()).matches(".*(余额|可用额度|优惠|积分|可用金额)[：: ]*$"))return null;
  String a=m.group(1)==null?m.group(2):m.group(1);
  if(m.find()||a.length()>10||Double.parseDouble(a)<=0)return null;
  Matcher who=Pattern.compile("(?:商户名称|商家名称|商户|商家|收款方|付款给|支付给|向)[：: ]*([^，。；,;¥￥|]{1,35}?)(?=已?支付|已?付款|消费|[，。；,;¥￥|]|$)").matcher(s);
  String name=who.find()?who.group(1).trim():"";
  if(name.matches(".*[0-9]{6,}.*"))name="";
  String[][] rules={{"咖啡|奶茶|瑞幸|蜜雪|餐厅|面馆|外卖|肯德基|麦当劳","餐饮"},{"滴滴|地铁|公交|出行|铁路","交通"},{"超市|便利店|商场","购物"},{"药房|医院","医疗"},{"快递|顺丰","物流"},{"假发|妆造","Cosplay"}};
  String cat="待分类";
  for(String[] r:rules)if(name.matches(".*("+r[0]+").*")){cat=r[1];break;}
  return new String[]{a,name,cat};
 }
}
