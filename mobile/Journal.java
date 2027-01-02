package cn.qingjian.book;
import java.util.*;
import java.util.regex.*;
import java.time.*;

final class Journal {
 // 分类顺序即记账页宫格顺序：名称、图标、自动分类关键词
 static final String[][] categories={
  {"餐饮","🍜","午饭|晚饭|早饭|早餐|午餐|晚餐|夜宵|奶茶|咖啡|美式|拿铁|摩卡|果茶|柠檬茶|麦当劳|肯德基|瑞幸|美团|外卖|饿了么|餐厅|饭店|面馆|小吃|火锅|烧烤|熟食|水果|吃饭|零食|饮料|餐饮|蜜雪|霸王茶姬|星巴克|螺蛳粉|麻辣烫|汉堡|食堂|快餐|烘焙|面包|蛋糕|冰淇淋|雪糕|饮品|聚餐|请客吃饭|便利蜂|罗森|全家|水饺|饺子|米线|拌面|盖饭|炒饭|煎饼|包子|麻辣香锅|冒菜|烤肉|寿司|披萨|茶百道|喜茶|古茗|一点点|塔斯汀|华莱士|沙县"},
  {"交通","🚕","滴滴|打车|地铁|公交|出行|铁路|车票|高铁|火车|飞机|机票|单车|停车|加油|出租车|交通|高速|过路费|哈啰|曹操|T3出行|ETC|航空"},
  {"购物","🛍","淘宝|天猫|京东|超市|便利店|拼多多|购物|衣服|鞋子|零售|商城|唯品会|山姆|盒马|永辉|沃尔玛|屈臣氏|名创优品|日用|百货|优衣库|无印良品|小米之家"},
  {"妆造","💄","约妆|定妆|妆造|妆娘|跟妆|约庄|定庄|庄娘|化妆师|妆费|妆师|卸妆|cos妆|试妆|妆面|庄费|庄尾款|定庄款|工作日妆|漫展妆|日常妆|古风妆|汉服妆|约妆娘|盘发|造型师"},
  {"Cosplay","🎀","cos服|cosplay|假发|毛娘|道具|漫展|服装定制|毛坯|造型费|出角|coser|c服|美瞳|发网|发胶|假睫毛|角色扮演|c服|场贩|谷子|吧唧|亚克力立牌"},
  {"摄影","📷","摄影|约拍|棚费|影棚|拍摄|修图|后期|摄像|镜头|相机|胶卷|写真|返图|场照|正片|灯光|场地费|修片|约摄影师"},
  {"居家","🏠","水费|电费|水电|房租|房贷|燃气|家具|物业|日用品|居家|取暖|保洁|家政|维修|宜家|纸巾|洗衣液|垃圾袋"},
  {"娱乐","🎮","游戏|电影|演唱会|周边|音乐|ktv|娱乐|充值|点券|steam|switch|视频会员|剧本杀|密室|桌游|livehouse|门票|爱奇艺|腾讯视频|哔哩哔哩|B站大会员|网易云|QQ音乐|电影票"},
  {"美妆","🧴","口红|护肤|美妆|美容|理发|美甲|化妆品|面膜|粉底|眼影|香水|精华|乳液|防晒|洗面奶|卸妆水|tony|剪发|烫发|染发|散粉|腮红|遮瑕|眉笔|睫毛膏"},
  {"数码","💻","硬盘|手机壳|耳机|电脑|键盘|鼠标|显卡|数码|数据线|充电器|充电宝|平板|显示器|内存|固态|贴膜|移动电源|智能手表|手环"},
  {"软件","🤖","chatgpt|openai|gpt|claude|订阅|算力|服务器|软件|api|deepseek|cursor|midjourney|sora|gemini|云盘|网盘|域名|vpn|会员费|chat|额度|token"},
  {"学习科研","📚","学习|科研|文具|学费|论文|培训|课程|教材|书店|打印|资料|考试|报名费|网课|知网|实验|版面费|文献|专利|复印|四六级|雅思|托福"},
  {"医疗","💊","药房|医院|医疗|挂号|药店|买药|诊所|体检|牙科|看牙|眼科|医药|感冒药|维生素|门诊|消炎药|创可贴"},
  {"旅行","✈","酒店|住宿|民宿|旅行|景区|景点|度假|青旅|客栈|旅游|携程|去哪儿|飞猪|住店"},
  {"人情","🎁","礼物|礼金|红包|随份子|人情|聚会|份子钱|生日|结婚|探病|孝敬|给爸妈|转账给|请客|伴手礼"},
  {"通讯","📱","话费|流量包|中国移动|中国电信|中国联通|通讯|充话费|手机费|电话费"},
  {"物流","📦","运费|快递|顺丰|寄件|邮费|物流|菜鸟|中通|圆通|申通|韵达|京东物流|邮政|极兔|德邦"},
  {"自媒体","🎬","剪辑|自媒体|推广费|投流|视频素材|拍摄道具|流量投放|dou+|千川|素材|剪辑软件|剪映"},
  {"宠物","🐾","猫粮|狗粮|宠物|猫砂|猫条|猫罐头|逗猫棒|铲屎|宠物医院|驱虫|疫苗|猫抓板"},
  {"其他","📌","^其他$"}
 };
 static final String[][] incomeCats={{"收入","💰"},{"生活费","🎒"},{"工资","💼"},{"退款","↩️"},{"红包","🧧"},{"其他收入","🪙"}};
 static final String INCOME_KEYS="工资|薪水|薪资|入账|收入|奖学金|生活费|收款成功|报销|返现|到账|利息|分红|卖掉|闲鱼|稿费|奖金|红包收入";
 static String icon(String group){
  for(String[] c:categories)if(c[0].equals(group))return c[1];
  for(String[] c:incomeCats)if(c[0].equals(group))return c[1];
  if(group!=null&&group.contains("/"))return icon(group.split("/",2)[0]);
  return "❔";
 }
 static int index(String group){
  if(group!=null&&group.contains("/"))group=group.split("/",2)[0];
  for(int i=0;i<categories.length;i++)if(categories[i][0].equals(group))return i;
  for(int i=0;i<incomeCats.length;i++)if(incomeCats[i][0].equals(group))return categories.length+i;
  return -1;
 }
 static String classify(String s){
  s=s.toLowerCase(Locale.ROOT);
  for(int i:new int[]{3,4,5,10,11,12,13,15,16,17,18,0,1,6,7,8,9,14,2,19})
   for(String k:categories[i][2].split("\\|"))if(s.contains(k))return categories[i][0];
  if(s.matches(".*(定金|订金|尾款|庄).*"))return "妆造";
  return "待分类";
 }
 static class Item{
  boolean reimbursable;
  String title="",cat="",project="",memo="",amount="",kind="支出",date=LocalDate.now().toString(),time="";
  boolean selected=true,warning=false;
  long cents(){return new java.math.BigDecimal(amount).movePointRight(2).longValueExact();}
 }
 static final Pattern date=Pattern.compile("(?<![0-9])(?:(20[0-9]{2})[-年/.] ?(0?[1-9]|1[012])[-月/.] ?(0?[1-9]|[12][0-9]|3[01])日?|(0?[1-9]|1[012])[月/\\-](0?[1-9]|[12][0-9]|3[01])日?)(?![0-9])");
 static final Pattern clock=Pattern.compile("(?<![0-9])([01]?[0-9]|2[0-3]):([0-5][0-9])(?::([0-5][0-9]))?");
 static final String number="[0-9]{1,2}|[零〇一二两三四五六七八九十]{1,3}";
 static final Pattern spoken=Pattern.compile("(?<![0-9])(凌晨|早上|上午|中午|下午|傍晚|晚上|夜里)?[ \\t]*("+number+")[ \\t]*(?:[:：][ \\t]*([0-9]{1,2})(?::([0-9]{2}))?(?![0-9])|[点时](?!点|间)(?:[ \\t]*(半|一刻|三刻|(?:"+number+")分|[0-5][0-9](?![0-9元块.])))?)");
 static int numeral(String token){
  if(token==null)return 0;
  if(token.equals("半"))return 30;
  if(token.equals("一刻"))return 15;
  if(token.equals("三刻"))return 45;
  token=token.replace("分","").replace('两','二').replace('〇','零');
  if(token.matches("[0-9]+"))return Integer.parseInt(token);
  int ten=token.indexOf('十');
  if(ten>=0)return (ten==0?1:numeral(token.substring(0,ten)))*10+(ten+1==token.length()?0:numeral(token.substring(ten+1)));
  int n=0;
  for(char c:token.toCharArray())n=n*10+"零一二三四五六七八九".indexOf(c);
  return n;
 }
 static String normalizeTimes(String input){
  String raw=input.replaceAll("(?<=\\d)[ \\t]*(年|月)[ \\t]*","$1").replaceAll("(?<=\\d)[ \\t]*日","日 ").replaceAll("(?<=\\d)[ \\t]*:[ \\t]*(?=\\d)",":");
  Matcher m=spoken.matcher(raw);StringBuffer result=new StringBuffer();
  while(m.find()){
   String phase=m.group(1)==null?"":m.group(1);
   int hour=numeral(m.group(2)),minute=numeral(m.group(3)!=null?m.group(3):m.group(5)),second=numeral(m.group(4));
   if(hour==12&&phase.matches("凌晨|早上|上午|夜里|晚上"))hour=0;
   else if(hour<12&&(phase.matches("下午|傍晚|晚上|夜里")||phase.equals("中午")&&hour<=5))hour+=12;
   String value=hour>23||minute>59||second>59?" ":String.format(Locale.US," %02d:%02d:%02d ",hour,minute,second);
   m.appendReplacement(result,value);
  }
  m.appendTail(result);return result.toString();
 }
 static long notificationTime(String text,long posted){
  try{
   String s=normalizeTimes(java.text.Normalizer.normalize(text,java.text.Normalizer.Form.NFKC));
   Matcher ct=clock.matcher(s);
   if(!ct.find())return posted;
   ZoneId zone=ZoneId.systemDefault();LocalDate day=Instant.ofEpochMilli(posted).atZone(zone).toLocalDate();
   LocalTime t=LocalTime.parse(ct.group().length()==8?ct.group():String.format(Locale.US,"%02d:%s:00",Integer.parseInt(ct.group(1)),ct.group(2)));
   Matcher dt=date.matcher(s);
   if(dt.find()){
    boolean full=dt.group(1)!=null;
    day=LocalDate.of(full?Integer.parseInt(dt.group(1)):day.getYear(),Integer.parseInt(dt.group(full?2:4)),Integer.parseInt(dt.group(full?3:5)));
    if(!full&&day.isAfter(Instant.ofEpochMilli(posted).atZone(zone).toLocalDate().plusDays(1)))day=day.minusYears(1);
   }else if(day.atTime(t).atZone(zone).toInstant().toEpochMilli()>posted+43200000L)day=day.minusDays(1);
   long timestamp=day.atTime(t).atZone(zone).toInstant().toEpochMilli();
   return timestamp>posted+300000L?posted:timestamp;
  }catch(Exception ignored){return posted;}
 }
 static final Pattern cash=Pattern.compile("(?<![0-9.])([+\\-])?\\s*[¥￥]?\\s*([0-9]{1,9}(?:\\.[0-9]{1,2})?)\\s*(?:元|块钱|块|rmb)?(?![0-9.])",Pattern.CASE_INSENSITIVE);
 static boolean skip(String x){return x.matches(".*(总计|合计|总支出|总收入|本月支出|本月收入|余额|可用额度|订单编号|订单号|流水号|交易单号|手续费|优惠券|支付失败|未付款|未支付|已关闭|待付款|取消支付|验证码|总金额|美元|美金|日元|港币|USD|HKD|本月账单|当前状态|交易关闭|账单分类|收款方全称|立得|好友必得|满减|去使用|立即领取|已省|抽奖|邀请|拼单|配送费|包装费|起送).*")||x.matches(".*(共|实付|应付|已付)[\\s:：]*$");}
 static String clean(String s){return s.replaceAll("(商户名称|商家名称|商家全称|商户|商家|收款方|支付成功|付款成功|成功付款|交易成功|支付凭证|交易时间|付款时间|收款时间|支付时间|支付金额|实付金额|实际付款|人民币|已支付|已付款|支出|花费|消费了|花了|一共|共计|金额|账单详情|交易详情|付款给|付款方式|支付方式|商品说明|商品|交易对象|对方账户|交易状态|当前状态|全部账单|详情|更多|收起|展开)"," ").replaceAll("^[\\s:：,，、.。|\\-]+|[\\s:：,，、.。|\\-]+$","").trim();}
 static ArrayList<Item> parse(String raw,boolean image){
  ArrayList<Item> out=new ArrayList<>();
  if(raw==null)return out;
  String norm=java.text.Normalizer.normalize(raw,java.text.Normalizer.Form.NFKC).replace('−','-').replace('—','-').replaceAll("(?<=\\d)[·。](?=\\d{2}\\b)",".").replaceAll("(?<=\\d),(?=\\d{3}(?:\\.|元|\\b))","");
  norm=normalizeTimes(norm);
  String day=LocalDate.now().toString(),tm="",pending="";
  // 同一行多笔带时间的文字，在第二个时刻前分开。
  ArrayList<String> lines=new ArrayList<>();
  for(String rawLine:norm.split("[\\r\\n,;；、。]+")){
   int start=0;Matcher marks=clock.matcher(rawLine);
   if(marks.find()){
    int lastEnd=marks.end();
    while(marks.find()){
     int cut=marks.start();
     Matcher nextDate=date.matcher(rawLine).region(lastEnd,cut);
     if(nextDate.find()&&rawLine.substring(nextDate.end(),cut).trim().isEmpty())cut=nextDate.start();
     lines.add(rawLine.substring(start,cut));start=cut;lastEnd=marks.end();
    }
   }
   lines.add(rawLine.substring(start));
  }
  boolean knownDay=false;
  for(String line:lines){
   String s=line.trim();
   if(s.isEmpty()||skip(s))continue;
   if(s.contains("昨天")||s.contains("今天")||s.contains("前天")){tm="";day=LocalDate.now().minusDays(s.contains("昨天")?1:s.contains("前天")?2:0).toString();knownDay=true;s=s.replaceAll("今天|昨天|前天","");}
   Matcher dt=date.matcher(s);boolean dated=dt.find();
   if(dated)try{
    tm="";
    boolean full=dt.group(1)!=null;
    LocalDate d=LocalDate.of(full?Integer.parseInt(dt.group(1)):LocalDate.now().getYear(),Integer.parseInt(full?dt.group(2):dt.group(4)),Integer.parseInt(full?dt.group(3):dt.group(5)));
    if(!full&&d.isAfter(LocalDate.now().plusDays(1)))d=d.minusYears(1);
    day=d.toString();knownDay=true;s=dt.replaceFirst(" ");
   }catch(Exception e){continue;}
   Matcher ct=clock.matcher(s);
   boolean timed=ct.find();
   if(timed){tm=String.format(Locale.US,"%02d:%s:%s",Integer.parseInt(ct.group(1)),ct.group(2),ct.group(3)==null?"00":ct.group(3));s=ct.replaceFirst(" ");}
   s=s.replaceAll("\\d+\\s*(?:笔|条|人份|单|件|次|张|杯|份|折|%)"," ").replaceAll("尾号\\s*\\d{4}","").trim();
   if(image&&timed&&out.isEmpty()&&!dated&&s.trim().isEmpty()&&!knownDay&&pending.isEmpty()){
    // 首行孤立时间通常来自状态栏。
    tm="";continue;
   }
   if(image&&timed&&!out.isEmpty()&&clean(s).isEmpty()){
    Item previous=out.get(out.size()-1);
    if((previous.time.isEmpty()&&pending.isEmpty())||line.contains("时间")){
     previous.time=tm;if(dated)previous.date=day;
     tm="";continue;
    }
   }
   if(s.isEmpty())continue;
   Matcher m=cash.matcher(s);int prev=0,added=0;
   while(m.find()){
    String mark=m.group().trim(),num=m.group(2);
    if(num.matches("0+(\\.0+)?"))continue;
    if(num.length()>12)continue;
    boolean explicit=mark.matches(".*[¥元块+\\-].*")||num.contains(".");
    if(image&&!explicit)continue;
    String before=clean(s.substring(prev,m.start())),after=clean(s.substring(m.end()));
    prev=m.end();
    String title=before;
    if(title.isEmpty()&&!pending.isEmpty())title=pending;
    if(title.isEmpty()&&after.length()>0&&!after.matches(".*[0-9].*"))title=after;
    if(!explicit&&title.isEmpty())continue;
    if(title.matches(".*(优惠|折扣|原价|减免|立减|积分|满减|余额).*"))continue;
    Item x=new Item();x.date=day;if(!tm.isEmpty())x.time=tm;
    x.amount=num;
    x.kind=title.contains("退款")?"退款":title.matches(".*("+INCOME_KEYS+").*")||"+".equals(m.group(1))?"收入":title.contains("转账")?"转账":title.contains("还款")?"还款":"支出";
    x.title=title.length()>80?title.substring(0,80):title;
    x.cat=classify(title);if(x.kind.equals("收入")&&x.cat.equals("待分类"))x.cat="收入";if(x.kind.equals("退款")&&x.cat.equals("待分类"))x.cat="退款";
    if(!image||title.matches(".*(定金|订金|尾款|押金|午饭|晚饭|早饭).*"))x.memo=x.title;
    x.warning=title.isEmpty()||image&&!knownDay;
    if(title.isEmpty())x.title="未标明商户";
    if(x.kind.equals("转账")||x.kind.equals("还款"))x.selected=false;
    out.add(x);added++;pending="";tm="";
   }
   if(added==0&&prev==0&&!s.matches(".*(微信支付|支付宝|支付方式|交易状态|银行卡|支付时间|交易时间|服务通知|交易详情|账单详情|付款方式).*")){
    String fragment=clean(s);
    if(!fragment.isEmpty()&&fragment.length()<80)pending=fragment;
   }
  }
  if(image&&out.size()==1){
   Item x=out.get(0);
   if(knownDay)x.date=day;if(x.time.isEmpty()&&!tm.isEmpty())x.time=tm;
   Matcher business=Pattern.compile("(?:商户名称|商家名称|商家全称|商户|商家|收款方|交易对象)[:：\\s]*([^\\n\\r]{1,48})").matcher(norm);
   if(business.find()){String name=business.group(1).trim();if(!name.isEmpty()){x.title=name;x.cat=classify(x.title);}}
   x.warning=!knownDay||x.title.equals("未标明商户");
  }
  return out;
 }
}
