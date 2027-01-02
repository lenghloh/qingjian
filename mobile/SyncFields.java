package cn.qingjian.book;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.regex.Pattern;
import org.json.JSONObject;

// Validate the final, composed fields (including AI tiers and the fallback
// merchant). Deliberately independent of Store, pairing and network access.
final class SyncFields {
 private SyncFields(){}
 static final String[] TEXT={"merchant","note","category","channel","project"};
 static final String[] LABELS={"商户","备注","分类","渠道","活动与角色"};
 static final String[] KINDS={"支出","收入","退款","转账","还款","垫付","收回"};
 private static final Pattern DAY=Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");
 private static final Pattern TIME=Pattern.compile("([01][0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9])?");
 private static final Pattern MONEY=Pattern.compile("[0-9]{1,9}(\\.[0-9]{1,2})?");
 static String error(JSONObject data){return error(data,false);}
 static String error(JSONObject data,boolean partial){
  if(data==null)return "账单内容无效";
  for(int i=0;i<TEXT.length;i++){
   String key=TEXT[i];
   if(partial&&!data.has(key))continue;
   if(data.has(key)&&!(data.opt(key) instanceof String))return LABELS[i]+"格式不正确";
   String value=data.optString(key);
   if(("category".equals(key)||"merchant".equals(key))&&value.trim().isEmpty())return "请填写"+LABELS[i];
   int max=i<2?512:200;
   if(value.length()>max)return LABELS[i]+"过长，请缩短至 "+max+" 字以内";
  }
  if(!partial||data.has("date")){
   String date=data.optString("date");
   if(!DAY.matcher(date).matches())return "请检查日期";
   try{LocalDate.parse(date);}catch(java.time.DateTimeException invalid){return "请检查日期";}
  }
  String time=data.optString("time");
  if(!time.isEmpty()&&!TIME.matcher(time).matches())return "请检查时间";
  if(!Arrays.asList(KINDS).contains(data.optString("type","支出")))return "请检查交易类型";
  if(data.has("amount")){
   String amount=data.optString("amount");
   if(!MONEY.matcher(amount).matches()||new BigDecimal(amount).signum()<=0)return "请检查金额，最多 9 位整数和 2 位小数";
  }else if(!partial||data.has("cents")){
   long cents=data.optLong("cents");
   if(cents<=0||cents>99999999999L)return "请检查金额，最多 9 位整数和 2 位小数";
  }
  return "";
 }
}
