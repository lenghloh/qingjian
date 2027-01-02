package cn.qingjian.book;
import android.app.*;
import android.app.job.*;
import android.os.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.widget.*;
import android.view.*;
import android.provider.Settings;
import android.database.*;
import java.io.File;
import java.io.InputStream;
import java.util.*;
import org.json.*;
// 两个安装包共用的本机账本与设置。发行版单独提供更新入口。
abstract class BookActivity extends Screen{
 boolean ocrBusy;
 abstract void editionSettings();
 abstract void editionRow(LinearLayout card);
 abstract void autoSend();
 void updateSection(){}
 boolean supportsScanReview(){return false;}
 boolean themedLauncher(){return false;}
 void onThemeChanged(){}
 String deletionWarning(boolean single){return "删除后不可恢复。";}
 protected void onCreate(Bundle b){
  super.onCreate(b);db=Store.get(this);AppTheme.apply(this);pad=(int)(16*getResources().getDisplayMetrics().density);
  if(b!=null)restoreState(b);
  else receiveIntent();
 }
 void receiveIntent(){
  if(Intent.ACTION_SEND.equals(getIntent().getAction())){
   String type=getIntent().getType();
   String sharedText=null;
   android.net.Uri sharedImage=null;
   boolean invalidImage=false;
   if(type!=null&&type.startsWith("text/")){
    CharSequence cs=getIntent().getCharSequenceExtra(Intent.EXTRA_TEXT);
    if(cs!=null&&cs.length()>0)sharedText=cs.toString();
   }else if(type!=null&&type.startsWith("image/")){
    Object stream=getIntent().getParcelableExtra(Intent.EXTRA_STREAM);
    if(stream instanceof android.net.Uri)sharedImage=(android.net.Uri)stream;
    else invalidImage=true;
   }
   getIntent().setAction(Intent.ACTION_MAIN);
   if(invalidImage){say("未收到有效图片");return;}
   if(sharedText==null&&sharedImage==null)return;
   final String text=sharedText;
   final android.net.Uri image=sharedImage;
   Runnable run=()->{
    if(text!=null){
     // onResume normally consumes this. Handles a share confirmed after resume too.
     pendingText=text;
     if(db.visible)getWindow().getDecorView().post(()->{
      if(!isDestroyed()&&db.visible&&pendingText==text)consumeSharedText();
     });
    }else receive(image);
   };
   if(hasModifiedDraft()){
    Sheet choice=Sheet.message(this,"当前账单还没保存","导入外部内容前将放弃正在编辑的内容。");
    choice.action("继续编辑",false,null);
    choice.action("放弃并导入",true,()->{hideSoft();resetDraftState();draw();run.run();});
    choice.dialog.show();
   }else run.run();
  }
 }
 String pendingText;
 protected void onStart(){super.onStart();db.visible=true;ReceiptFiles.resumeCleanup(db);}
 protected void onStop(){db.hiddenAt=SystemClock.elapsedRealtime();db.visible=false;super.onStop();}
 protected void onDestroy(){hideOcrLoading();super.onDestroy();}
 protected void onResume(){
  super.onResume();AppTheme.apply(this);draw();
  consumeSharedText();
 }
 void consumeSharedText(){
  if(pendingText!=null){String t=pendingText;pendingText=null;if(!t.trim().isEmpty())parseText(t);}
 }
 protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);receiveIntent();}
 void appearanceRows(LinearLayout card){}
 LinearLayout group(String title){
  space(col,16);txt(title,17);
  LinearLayout card=layout(false);
  card.setBackground(cardBg(20));elevate(card,1.5f);col.addView(card);
  return card;
 }
 TextView badge(String text,boolean highlight){
  TextView tag=num(label(text,12,highlight?GREEN:SUB,true));
  tag.setPadding(dp(10),dp(5),dp(10),dp(5));
  tag.setBackground(box(highlight?MINT:SUBTLE,99));return tag;
 }
 void fullDivider(LinearLayout card){
  View divider=new View(this);divider.setBackgroundColor(LINE);
  card.addView(divider,size(-1,Math.max(1,dp(1))));
 }
 void settings(){
  updateSection();
  LinearLayout automatic=group("自动记账");
  if(supportsScanReview()){
   boolean enabled=PayReview.enabled(db),ready=PayAssist.connected;
   LinearLayout line=layout(true);line.setPadding(pad,dp(12),pad,dp(10));
   sourceLabel(line,"支付页自动识别","推荐");
   line.addView(badge(!enabled?"已暂停":ready?"已开启":"待授权",enabled&&ready));space(line,8);
   TextView page=chip(!enabled?"开启":ready?"暂停":"授权",v->{
    if(enabled&&ready){db.prefs.edit().putBoolean(PayReview.PAGE,false).apply();draw();}
    else PayReview.explain(m());
   });
   page.setContentDescription(page.getText()+"支付页自动识别");page.setMinHeight(dp(42));
   line.addView(page);automatic.addView(line);fullDivider(automatic);
  }
  boolean auth=getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(new ComponentName(this,Listen.class));
  boolean active=db.prefs.getBoolean("active",false),live=active&&auth&&Listen.connected;
  LinearLayout header=layout(true);header.setPadding(pad,dp(12),pad,dp(10));
  sourceLabel(header,"支付通知识别","可选");
  header.addView(badge(!active?"已暂停":!auth?"等待授权":live?"已连接":"等待连接",live));
  space(header,8);
  TextView control=chip(active&&auth?"暂停":active?"授权":"开启",v->{
   if(active&&auth){
    db.prefs.edit().putBoolean("active",false).apply();
    draw();
   }else confirmNotifyAccess(auth);
  });
  control.setMinHeight(dp(42));
  control.setContentDescription(control.getText()+"支付通知识别");
  header.addView(control);automatic.addView(header);
  if(supportsScanReview())PayReview.settings(m(),automatic);
  else{
   long pending=PayReview.count(db);
   if(pending>0){fullDivider(automatic);settingsRowBadge(automatic,"待确认付款",pending+" 笔",true,v->PayReview.list(m()));}
  }

  LinearLayout data=group("账单与同步");
  long cents=db.prefs.getLong(Budget.KEY,0);
  String budget=cents>0?money(cents).replaceFirst("[.]00$","")+"/月":"未设置";
  settingsRowBadge(data,"月度预算",budget,false,v->Budget.edit(this));
  addCardDivider(data);
  boolean include=db.includeReimbursable();
  settingsRowBadge(data,"支出统计包含可报销",include?"已开启":"已关闭",include,v->{
   db.includeReimbursable(!db.includeReimbursable());draw();
  });
  addCardDivider(data);
  int shots=shotCount();
  settingsRowBadge(data,"未入账截图",shots+" 张",shots>0,v->openShots(false));
  addCardDivider(data);
  settingsRowBadge(data,"导出账单到手机","CSV",false,v->chooseExport());
  addCardDivider(data);editionRow(data);

  LinearLayout appearance=group("外观与体验");
  settingsRowBadge(appearance,"主题配色",AppTheme.labelOf(this),true,v->AppTheme.picker(this));
  appearanceRows(appearance);
  addCardDivider(appearance);
  settingsRow(appearance,"交互动效",v->openMotion());
 }
 void sourceLabel(LinearLayout row,String title,String hint){
  LinearLayout name=layout(false);name.addView(label(title,15,INK,true));
  name.addView(label(hint,11,MUTED,false));fill(row,name);
 }
 void confirmNotifyAccess(boolean auth){
  final Dialog[] dlg=new Dialog[1];
  LinearLayout root=layout(false);
  root.addView(sheetHeader("明细","允许处理支付通知？","可随时在系统设置撤销权限",v->dlg[0].dismiss()));
  LinearLayout body=layout(false);body.setPadding(dp(16),dp(2),dp(16),dp(16));
  LinearLayout info=layout(false);info.setBackground(box(SUBTLE,14));info.setPadding(dp(14),dp(12),dp(14),dp(12));
  TextView msg=label("系统通知使用权可读取其他应用通知。青简只处理微信支付、支付宝、云闪付和三星钱包等支付通知，仅保存提取的交易字段。通知可能误判，请定期核对。",13,SUB,false);
  msg.setLineSpacing(dp(4),1f);info.addView(msg);body.addView(info);
  space(body,14);
  LinearLayout btns=layout(true);
  TextView cancel=label("取消",15,SUB,true);cancel.setGravity(Gravity.CENTER);cancel.setPadding(0,dp(13),0,dp(13));
  cancel.setBackground(pressFillBg(SUBTLE,0x180d6b5d,14));cancel.setOnClickListener(v->dlg[0].dismiss());pressable(cancel);
  fill(btns,cancel);space(btns,10);
  TextView go=label(auth?"开启":"去授权",15,WHITE,true);go.setGravity(Gravity.CENTER);go.setPadding(0,dp(13),0,dp(13));
  go.setBackground(pressFillBg(GREEN,0x30ffffff,14));
  go.setOnClickListener(v->{
   dlg[0].dismiss();
   db.prefs.edit().putBoolean("active",true).apply();
   draw();
   if(!auth)try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}
   catch(ActivityNotFoundException ex){say("请在系统设置中允许青简读取通知");}
  });pressable(go);
  fill(btns,go);body.addView(btns);
  root.addView(body);
  dlg[0]=sheetDialog(root,true);
  dlg[0].show();
 }
 void addCardDivider(LinearLayout card){
  View divider=new View(this);divider.setBackgroundColor(SUBTLE);
  LinearLayout.LayoutParams lp=size(-1,Math.max(1,dp(1)));lp.leftMargin=pad;lp.rightMargin=pad;card.addView(divider,lp);
 }
 void settingsRow(LinearLayout card,String text,View.OnClickListener click){
  settingsRowBadge(card,text,null,false,click);
 }
 LinearLayout settingsRowBadge(LinearLayout card,String text,String badge,boolean highlight,View.OnClickListener click){
  LinearLayout line=layout(true);line.setPadding(pad,dp(14),pad,dp(14));line.setMinimumHeight(dp(54));
  line.setBackground(pressFillBg(0x00000000,0x140d6b5d,14));
  fill(line,label(text,15,INK,false));
  if(badge!=null&&!badge.isEmpty()){
   TextView tag=num(label(badge,11,highlight?GREEN:MUTED,highlight));
   if(highlight||text.equals("未入账截图")||text.equals("待确认付款")){tag.setPadding(dp(9),dp(4),dp(9),dp(4));tag.setBackground(box(highlight?MINT:SUBTLE,99));}
   line.addView(tag);space(line,8);
  }
  line.addView(label("›",20,MUTED,false));
  line.setOnClickListener(click);pressable(line);card.addView(line);return line;
 }
 LedgerExport.Request pendingExport;
 @Override protected void onSaveInstanceState(Bundle state){
  super.onSaveInstanceState(state);
  if(pendingExport!=null)pendingExport.save(state);
 }
 @Override protected void onRestoreInstanceState(Bundle state){
  super.onRestoreInstanceState(state);
  pendingExport=LedgerExport.Request.restore(state);
 }
 interface DatePick{void run(String day);}
 String monthStart(Calendar c){Calendar t=(Calendar)c.clone();t.set(Calendar.DAY_OF_MONTH,1);return fmt("yyyy-MM-dd",t.getTime());}
 String monthEnd(Calendar c){Calendar t=(Calendar)c.clone();t.set(Calendar.DAY_OF_MONTH,t.getActualMaximum(Calendar.DAY_OF_MONTH));return fmt("yyyy-MM-dd",t.getTime());}
 int daySpan(String a,String b){
  if(a==null||b==null)return 0;
  Calendar ca=calendarFor(a),cb=calendarFor(b);
  ca.set(Calendar.HOUR_OF_DAY,12);cb.set(Calendar.HOUR_OF_DAY,12);
  return Math.max(1,(int)Math.round((cb.getTimeInMillis()-ca.getTimeInMillis())/86400000.0)+1);
 }
 void chooseExport(){
  final Dialog[] dlg=new Dialog[1];
  Calendar now=Calendar.getInstance();
  final String today=fmt("yyyy-MM-dd",now.getTime());
  final LedgerExport.Summary allInfo=LedgerExport.summarize(db,null,null);
  final String[] range=new String[2];
  final int[] preset={0}; // 0=本月 1=上月 2=近3月 3=今年 4=全部 5=自定义
  range[0]=monthStart(now);range[1]=today;

  LinearLayout root=layout(false);
  root.addView(sheetHeader("明细","导出账单","UTF-8 CSV 表格 · Excel 与 WPS 可直接打开",v->dlg[0].dismiss()));

  LinearLayout body=layout(false);body.setPadding(dp(16),dp(2),dp(16),dp(16));

  // 快捷时间范围
  body.addView(label("时间范围",12,MUTED,true));space(body,8);
  String[] names={"本月","上月","近 3 月","今年","全部账单","自定义"};
  final TextView[] chips=new TextView[6];
  final Runnable[] refresh={null};
  for(int r=0;r<2;r++){
   LinearLayout row=layout(true);
   for(int c=0;c<3;c++){
    final int idx=r*3+c;
    TextView ch=label(names[idx],13,SUB,true);ch.setGravity(Gravity.CENTER);ch.setPadding(0,dp(10),0,dp(10));
    ch.setOnClickListener(v->{
     Calendar cur=Calendar.getInstance();
     preset[0]=idx;
     if(idx==0){range[0]=monthStart(cur);range[1]=fmt("yyyy-MM-dd",cur.getTime());}
     else if(idx==1){cur.add(Calendar.MONTH,-1);range[0]=monthStart(cur);range[1]=monthEnd(cur);}
     else if(idx==2){Calendar s=(Calendar)cur.clone();s.add(Calendar.MONTH,-2);range[0]=monthStart(s);range[1]=fmt("yyyy-MM-dd",cur.getTime());}
     else if(idx==3){Calendar s=(Calendar)cur.clone();s.set(Calendar.MONTH,0);s.set(Calendar.DAY_OF_MONTH,1);range[0]=fmt("yyyy-MM-dd",s.getTime());range[1]=fmt("yyyy-MM-dd",cur.getTime());}
     else if(idx==4){range[0]=null;range[1]=null;}
     else{
      if(range[0]==null)range[0]=allInfo.minDay!=null?allInfo.minDay:monthStart(cur);
      if(range[1]==null)range[1]=fmt("yyyy-MM-dd",cur.getTime());
     }
     refresh[0].run();
    });
    pressable(ch);chips[idx]=ch;
    row.addView(ch,new LinearLayout.LayoutParams(0,-2,1));
    if(c<2)space(row,8);
   }
   body.addView(row,size(-1,-2));
   if(r==0)space(body,8);
  }
  space(body,12);

  // 起止日期卡片（点击调出青简自绘日历选择器）
  LinearLayout dateCard=layout(true);dateCard.setBackground(cardBg(18));dateCard.setPadding(dp(10),dp(10),dp(10),dp(10));
  elevate(dateCard,1f);
  final TextView startVal=num(label("",15,INK,true)),endVal=num(label("",15,INK,true));
  for(int side=0;side<2;side++){
   final boolean isStart=side==0;
   LinearLayout tile=layout(false);tile.setPadding(dp(12),dp(10),dp(12),dp(10));
   tile.setBackground(pressFillBg(SUBTLE,0x180d6b5d,13));
   LinearLayout capRow=layout(true);
   capRow.addView(new Icons.Glyph(this,"日历",GREEN),size(dp(13),dp(13)));space(capRow,5);
   capRow.addView(label(isStart?"开始日期":"结束日期",11,MUTED,true));
   tile.addView(capRow);space(tile,5);
   TextView val=isStart?startVal:endVal;fit(val);tile.addView(val);
   tile.setOnClickListener(v->{
    String cur=isStart?(range[0]!=null?range[0]:(allInfo.minDay!=null?allInfo.minDay:today)):(range[1]!=null?range[1]:today);
    pickPrettyDate(isStart?"选择开始日期":"选择结束日期",cur,range[0],range[1],isStart,picked->{
     preset[0]=5;
     if(isStart){
      range[0]=picked;
      if(range[1]==null)range[1]=today;
      if(range[0].compareTo(range[1])>0){String tmp=range[0];range[0]=range[1];range[1]=tmp;}
     }else{
      range[1]=picked;
      if(range[0]==null)range[0]=allInfo.minDay!=null?allInfo.minDay:picked;
      if(range[0].compareTo(range[1])>0){String tmp=range[0];range[0]=range[1];range[1]=tmp;}
     }
     refresh[0].run();
    });
   });
   pressable(tile);
   dateCard.addView(tile,new LinearLayout.LayoutParams(0,-2,1));
   if(side==0){
    TextView arrow=label("→",15,MUTED,true);arrow.setGravity(Gravity.CENTER);arrow.setPadding(dp(8),0,dp(8),0);
    dateCard.addView(arrow);
   }
  }
  body.addView(dateCard,size(-1,-2));space(body,12);

  // 实时导出预览卡
  LinearLayout previewCard=layout(false);previewCard.setBackground(strokeBox(MINT,MINT_DEEP,1f,16));
  previewCard.setPadding(dp(14),dp(13),dp(14),dp(13));
  LinearLayout pTop=layout(true);
  final TextView countTxt=num(label("",15,INK,true));fill(pTop,countTxt);
  final TextView spanTag=num(label("",11,GREEN,true));spanTag.setPadding(dp(9),dp(3),dp(9),dp(3));spanTag.setBackground(box(WHITE,99));
  pTop.addView(spanTag);
  previewCard.addView(pTop);space(previewCard,10);

  final LinearLayout statsRow=layout(true);
  final TextView spentTxt=num(label("",15,SPENT_TEXT,true)),incomeTxt=num(label("",15,GREEN,true));
  for(int i=0;i<2;i++){
   LinearLayout boxItem=layout(false);boxItem.setBackground(box(WHITE,12));boxItem.setPadding(dp(12),dp(9),dp(12),dp(9));
   boxItem.addView(label(i==0?"净支出":"总收入",11,MUTED,false));space(boxItem,3);
   TextView tv=i==0?spentTxt:incomeTxt;fit(tv);boxItem.addView(tv);
   statsRow.addView(boxItem,new LinearLayout.LayoutParams(0,-2,1));
   if(i==0)space(statsRow,8);
  }
  previewCard.addView(statsRow);
  final TextView emptyHint=label("该时间段内暂无账单记录，可调整起止日期",12,MUTED,false);
  emptyHint.setVisibility(View.GONE);
  previewCard.addView(emptyHint);
  body.addView(previewCard,size(-1,-2));space(body,14);

  // 底部按钮
  LinearLayout footer=layout(true);
  TextView cancel=label("取消",15,SUB,true);cancel.setGravity(Gravity.CENTER);cancel.setMinHeight(dp(48));
  cancel.setBackground(pressFillBg(SUBTLE,0x180d6b5d,14));
  cancel.setOnClickListener(v->dlg[0].dismiss());pressable(cancel);
  footer.addView(cancel,new LinearLayout.LayoutParams(0,-2,0.85f));space(footer,10);

  final int[] lastCount={0};
  final TextView go=label("导出 CSV",15,WHITE,true);go.setGravity(Gravity.CENTER);go.setMinHeight(dp(48));
  go.setOnClickListener(v->{
   if(lastCount[0]<=0){say("该时间段内没有可导出的账单");return;}
   if(preset[0]!=4&&(range[0]==null||range[1]==null)){say("请重新选择导出日期");return;}
   dlg[0].dismiss();
   launchExportPicker(range[0],range[1]);
  });
  pressable(go);
  footer.addView(go,new LinearLayout.LayoutParams(0,-2,1.55f));
  body.addView(footer,size(-1,-2));
  root.addView(body);

  refresh[0]=()->{
   for(int i=0;i<6;i++){
    boolean on=preset[0]==i;
    chips[i].setTextColor(on?WHITE:SUB);
    chips[i].setBackground(on?pressFillBg(GREEN,0x30ffffff,99):pressCardBg(99));
   }
   startVal.setText(range[0]==null?"最早记录":range[0]);
   endVal.setText(range[1]==null?"至今":range[1]);
   LedgerExport.Summary s=LedgerExport.summarize(db,range[0],range[1]);
   lastCount[0]=s.count;
   countTxt.setText(s.count>0?"将导出 "+s.count+" 笔账单":"暂无可导出账单");
   spanTag.setText(range[0]==null&&range[1]==null?"全部记录":"共 "+daySpan(range[0],range[1])+" 天");
   if(s.count>0){
    statsRow.setVisibility(View.VISIBLE);emptyHint.setVisibility(View.GONE);
    spentTxt.setText(money(s.spentCents));incomeTxt.setText(money(s.incomeCents));
    go.setText("导出 CSV（"+s.count+" 笔）");go.setTextColor(WHITE);
    go.setBackground(pressFillBg(GREEN,0x30ffffff,14));elevate(go,1.5f);
   }else{
    statsRow.setVisibility(View.GONE);emptyHint.setVisibility(View.VISIBLE);
    go.setText("导出 CSV");go.setTextColor(MUTED);
    go.setBackground(box(SUBTLE,14));elevate(go,0f);
   }
  };
  refresh[0].run();

  dlg[0]=sheetDialog(root,true);
  dlg[0].show();
 }
 void launchExportPicker(String fromDay,String toDay){
  LedgerExport.Request request=LedgerExport.Request.begin(db,fromDay,toDay);
  if(request==null){say("无法确认导出范围，请重新选择");return;}
  pendingExport=request;
  String tag;
  if(fromDay==null&&toDay==null)tag="全部-"+fmt("yyyyMMdd",new Date());
  else if(fromDay!=null&&fromDay.equals(toDay))tag=fromDay.replace("-","");
  else tag=(fromDay==null?"起":fromDay.replace("-",""))+"至"+(toDay==null?"今":toDay.replace("-",""));
  Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/csv")
   .putExtra(Intent.EXTRA_LOCAL_ONLY,true).putExtra(Intent.EXTRA_TITLE,"青简账单-"+tag+".csv");
  try{startActivityForResult(i,request.code);}catch(RuntimeException e){
   pendingExport=null;LedgerExport.Request.consume(db,request,request.code);
   say("无法打开系统文件管理器，请重新选择导出范围");
  }
 }
 void pickPrettyDate(String title,String initialDay,final String rangeStart,final String rangeEnd,final boolean pickStart,final DatePick onPick){
  pickPrettyDate(title,initialDay,rangeStart,rangeEnd,pickStart,Screen.DAILY,onPick);
 }
 void pickPrettyDate(String title,String initialDay,String rangeStart,String rangeEnd,boolean pickStart,int unit,DatePick onPick){
  final Dialog[] dlg=new Dialog[1];
  final Calendar viewMonth=calendarFor(initialDay);
  final int initialYear=viewMonth.get(Calendar.YEAR);
  viewMonth.set(Calendar.DAY_OF_MONTH,1);
  final String todayStr=fmt("yyyy-MM-dd",new Date());
  final boolean[] monthMode={unit!=DAILY};

  LinearLayout root=layout(false);
  root.addView(sheetHeader("日历",title,unit==YEARLY?"左右翻页选择年份":unit==MONTHLY?"左右切换年份":"点击日期选中，点年月可快速切换",v->dlg[0].dismiss()));

  LinearLayout body=layout(false);body.setPadding(dp(16),dp(2),dp(16),dp(16));

  // 年月切换栏 + 今天快捷按钮
  LinearLayout nav=layout(true);
  final TextView prevBtn=label("‹",20,INK,true);prevBtn.setGravity(Gravity.CENTER);
  prevBtn.setBackground(pressFillBg(SUBTLE,0x180d6b5d,12));pressable(prevBtn);
  nav.addView(prevBtn,size(dp(38),dp(38)));space(nav,8);

  final TextView ymBtn=num(label("",15,INK,true));ymBtn.setGravity(Gravity.CENTER);
  ymBtn.setPadding(dp(12),dp(9),dp(12),dp(9));ymBtn.setBackground(pressCardBg(12));elevate(ymBtn,1f);pressable(ymBtn);
  fill(nav,ymBtn);space(nav,8);

  final TextView nextBtn=label("›",20,INK,true);nextBtn.setGravity(Gravity.CENTER);
  nextBtn.setBackground(pressFillBg(SUBTLE,0x180d6b5d,12));pressable(nextBtn);
  nav.addView(nextBtn,size(dp(38),dp(38)));space(nav,8);

  TextView todayBtn=label(unit==YEARLY?"今年":unit==MONTHLY?"本月":"今天",12,GREEN,true);todayBtn.setGravity(Gravity.CENTER);
  todayBtn.setPadding(dp(11),dp(9),dp(11),dp(9));todayBtn.setBackground(pressFillBg(MINT,0x220d6b5d,12));
  todayBtn.setOnClickListener(v->{dlg[0].dismiss();onPick.run(todayStr);});pressable(todayBtn);
  nav.addView(todayBtn);
  body.addView(nav,size(-1,-2));space(body,12);

  final LinearLayout gridWrap=layout(false);gridWrap.setBackground(cardBg(18));gridWrap.setPadding(dp(8),dp(10),dp(8),dp(10));
  elevate(gridWrap,1f);
  body.addView(gridWrap,size(-1,-2));
  ScrollView calendarScroll=new ScrollView(this);calendarScroll.addView(body);root.addView(calendarScroll);

  final Runnable[] render={null};
  prevBtn.setOnClickListener(v->{
   viewMonth.add(monthMode[0]?Calendar.YEAR:Calendar.MONTH,(unit==YEARLY?12:1)*-1);
   render[0].run();
  });
  nextBtn.setOnClickListener(v->{
   viewMonth.add(monthMode[0]?Calendar.YEAR:Calendar.MONTH,(unit==YEARLY?12:1)*1);
   render[0].run();
  });
  if(unit==DAILY)ymBtn.setOnClickListener(v->{monthMode[0]=!monthMode[0];render[0].run();});

  render[0]=()->{
   gridWrap.removeAllViews();
   int y=viewMonth.get(Calendar.YEAR),m=viewMonth.get(Calendar.MONTH);
   ymBtn.setText(monthMode[0]?(y+" 年 ▴"):(y+" 年 "+(m+1)+" 月 ▾"));
   if(monthMode[0]){
    if(unit==YEARLY)ymBtn.setText((y-5)+" – "+(y+6));
    else if(unit==MONTHLY)ymBtn.setText(y+" 年");
    // 3×4 月份快选网格
    Calendar nowC=Calendar.getInstance();
    int curY=nowC.get(Calendar.YEAR),curM=nowC.get(Calendar.MONTH);
    for(int r=0;r<4;r++){
     LinearLayout row=layout(true);
     for(int c=0;c<3;c++){
      final int mo=r*3+c;
      final int year=y-5+mo;
      boolean active=unit==YEARLY?year==initialYear:mo==m&&y==initialYear;
      boolean isNow=unit==YEARLY?year==curY:y==curY&&mo==curM;
      TextView cell=num(label(unit==YEARLY?year+" 年":(mo+1)+" 月",14,active?WHITE:isNow?GREEN:INK,active||isNow));
      cell.setGravity(Gravity.CENTER);
      cell.setBackground(active?pressFillBg(GREEN,0x30ffffff,12):isNow?strokeBox(MINT,GREEN,1f,12):pressFillBg(SUBTLE,0x180d6b5d,12));
      cell.setOnClickListener(v->{
       if(unit!=DAILY){
        dlg[0].dismiss();
        onPick.run(String.format(Locale.US,"%04d-%02d-01",unit==YEARLY?year:y,unit==YEARLY?1:mo+1));
        return;
       }
       viewMonth.set(Calendar.MONTH,mo);monthMode[0]=false;render[0].run();});
      pressable(cell);
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(42),1);
      lp.setMargins(dp(4),dp(4),dp(4),dp(4));
      row.addView(cell,lp);
     }
     gridWrap.addView(row,size(-1,-2));
    }
    return;
   }
   // 星期表头
   LinearLayout wk=layout(true);
   String[] wds={"日","一","二","三","四","五","六"};
   for(int i=0;i<7;i++){
    TextView w=label(wds[i],11,MUTED,true);w.setGravity(Gravity.CENTER);
    wk.addView(w,new LinearLayout.LayoutParams(0,dp(24),1));
   }
   gridWrap.addView(wk,size(-1,-2));space(gridWrap,4);

   int firstDow=viewMonth.get(Calendar.DAY_OF_WEEK)-1;
   int maxDay=viewMonth.getActualMaximum(Calendar.DAY_OF_MONTH);
   int totalCells=((firstDow+maxDay+6)/7)*7;
   for(int i=0;i<totalCells;i+=7){
    LinearLayout row=layout(true);
    for(int c=0;c<7;c++){
     int d=i+c-firstDow+1;
     if(d<1||d>maxDay){
      row.addView(new View(this),new LinearLayout.LayoutParams(0,dp(38),1));
      continue;
     }
     final String dayStr=String.format(Locale.US,"%04d-%02d-%02d",y,m+1,d);
     boolean isSel=dayStr.equals(initialDay);
     boolean isOther=dayStr.equals(pickStart?rangeEnd:rangeStart);
     boolean inRange=rangeStart!=null&&rangeEnd!=null&&dayStr.compareTo(rangeStart)>0&&dayStr.compareTo(rangeEnd)<0;
     boolean isToday=dayStr.equals(todayStr);

     TextView cell=num(label(String.valueOf(d),14,isSel?WHITE:(isOther||isToday)?GREEN:INK,isSel||isOther||isToday));
     cell.setGravity(Gravity.CENTER);
     if(isSel)cell.setBackground(pressFillBg(GREEN,0x30ffffff,12));
     else if(isOther)cell.setBackground(pressFillBg(MINT_DEEP,0x220d6b5d,12));
     else if(inRange)cell.setBackground(pressFillBg(MINT,0x1a0d6b5d,10));
     else if(isToday)cell.setBackground(strokeBox(WHITE,GREEN,1.2f,12));
     else cell.setBackground(pressFillBg(0x00000000,0x160d6b5d,12));
     cell.setOnClickListener(v->{dlg[0].dismiss();onPick.run(dayStr);});
     pressable(cell);
     LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(38),1);
     lp.setMargins(dp(2),dp(2),dp(2),dp(2));
     row.addView(cell,lp);
    }
    gridWrap.addView(row,size(-1,-2));
   }
  };
  render[0].run();

  dlg[0]=sheetDialog(root,true);
  dlg[0].show();
 }
 void saveExport(LedgerExport.Request request,android.net.Uri uri){
  final String from=request.from,to=request.to;
  new Thread(()->{
   try{
    int count;
    try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
     if(out==null)throw new java.io.IOException();
     count=LedgerExport.write(db,out,from,to);
    }
    String span=(from==null&&to==null)?"":("（"+(from==null?"最早":from)+" 至 "+(to==null?"至今":to)+"）");
    runOnUiThread(()->say("已导出 "+count+" 笔账单"+span));
   }catch(Exception e){runOnUiThread(()->say("导出未完成，请检查保存位置和可用空间"));}
  }).start();
 }
 int shotCount(){
  try{return (int)DatabaseUtils.longForQuery(db.getReadableDatabase(),"SELECT count(*) FROM shots WHERE "+ReceiptFiles.PENDING,null);}
  catch(Exception e){return 0;}
 }
 void shotsBanner(){
  int n=shotCount();
  if(n<=0)return;
  space(col,12);
  LinearLayout card=layout(true);card.setPadding(dp(14),dp(12),dp(14),dp(12));
  card.setBackground(pressCardBg(18));elevate(card,1.5f);
  FrameLayout ic=new FrameLayout(this);ic.setBackground(box(MINT,12));
  ic.addView(new Icons.Glyph(this,"识别",GREEN),new FrameLayout.LayoutParams(dp(20),dp(20),Gravity.CENTER));
  card.addView(ic,size(dp(38),dp(38)));
  LinearLayout info=layout(false);info.setPadding(dp(12),0,dp(8),0);
  info.addView(num(label("有 "+n+" 张未入账截图",14,INK,true)));space(info,3);
  info.addView(label("查看原图、重试识别或清理",12,MUTED,false));
  fill(card,info);
  card.addView(label("去查看 ›",13,GREEN,true));
  card.setOnClickListener(v->openShots(true));pressable(card);
  col.addView(card);
 }
 static Bitmap decodeThumb(File f,int reqPx){
  try{
   BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
   BitmapFactory.decodeFile(f.getPath(),o);
   if(o.outWidth<=0||o.outHeight<=0)return null;
   int sample=1;
   while(Math.max(o.outWidth,o.outHeight)/(sample*2)>=reqPx)sample*=2;
   o=new BitmapFactory.Options();o.inSampleSize=sample;o.inPreferredConfig=Bitmap.Config.RGB_565;
   return BitmapFactory.decodeFile(f.getPath(),o);
  }catch(Throwable e){return null;}
 }
 void previewShotImage(File f){
  if(!f.isFile()){say("原截图缓存已清理");return;}
  Bitmap bmp=decodeThumb(f,Math.min(1280,getResources().getDisplayMetrics().widthPixels));
  if(bmp==null){say("无法预览这张图片");return;}
  final Dialog[] dlg=new Dialog[1];
  LinearLayout root=layout(false);
  root.addView(sheetHeader("识别","截图原图","核对付款明细与时间",v->dlg[0].dismiss()));
  ImageView img=new ImageView(this);img.setAdjustViewBounds(true);img.setScaleType(ImageView.ScaleType.FIT_CENTER);
  img.setMaxHeight(Math.round(getResources().getDisplayMetrics().heightPixels*0.64f));
  img.setImageBitmap(bmp);
  final int rad=dp(14);
  img.setOutlineProvider(new ViewOutlineProvider(){public void getOutline(View v,Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),rad);}});
  img.setClipToOutline(true);
  FrameLayout wrap=new FrameLayout(this);wrap.setPadding(dp(16),dp(2),dp(16),dp(16));wrap.addView(img,size(-1,-2));
  root.addView(wrap);
  dlg[0]=sheetDialog(root,true);
  dlg[0].show();
 }
 void confirmClearShots(){
  int n=shotCount();if(n<=0)return;
  Sheet.confirm(this,"清空 "+n+" 张未入账截图？","仅移除青简里的待处理列表和暂存副本，不影响已记入账本的记录，也不会删除手机相册原图。","清空",()->{
    try(Cursor c=db.getReadableDatabase().rawQuery("SELECT id FROM shots",null)){
     while(c.moveToNext())ReceiptFiles.finish(db,c.getString(0));
    }catch(Exception ignored){}
    draw();say("已清空未入账截图");
   });
 }
 String shotTimeLabel(long stamp){
  if(stamp<=0)return "";
  Date d=new Date(stamp);
  String day=fmt("yyyy-MM-dd",d),today=fmt("yyyy-MM-dd",new Date());
  return day.equals(today)?"今天 "+fmt("HH:mm",d):fmt("M月d日 HH:mm",d);
 }
 void shotsScreen(){
  ArrayList<String[]> list=new ArrayList<>();
  try(Cursor c=db.getReadableDatabase().rawQuery("SELECT id,stamp,state,detail FROM shots WHERE "+ReceiptFiles.PENDING+" ORDER BY stamp DESC LIMIT 30",null)){
   while(c.moveToNext())list.add(new String[]{c.getString(0),String.valueOf(c.getLong(1)),c.getString(2),c.getString(3)});
  }catch(Exception ignored){}
  if(list.isEmpty()){
   space(col,16);
   LinearLayout emp=layout(false);emp.setBackground(cardBg(22));emp.setPadding(dp(24),dp(34),dp(24),dp(32));
   emp.setGravity(Gravity.CENTER_HORIZONTAL);elevate(emp,1.5f);
   FrameLayout badge=new FrameLayout(this);badge.setBackground(box(MINT,18));
   badge.addView(new Icons.Glyph(this,"识别",GREEN),new FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER));
   emp.addView(badge,size(dp(56),dp(56)));space(emp,14);
   TextView t=label("没有未入账的截图",16,INK,true);t.setGravity(Gravity.CENTER);emp.addView(t);space(emp,8);
   TextView sub=label("识别失败或尚未确认入账的付款截图会暂存在这里，方便随时核对原图、重试识别或清理。",13,MUTED,false);
   sub.setGravity(Gravity.CENTER);sub.setLineSpacing(dp(4),1f);emp.addView(sub);
   col.addView(emp);
   return;
  }
  TextView tip=num(label("共 "+list.size()+" 张待处理 · 点缩略图可看原图，入账后自动移除",12,MUTED,false));
  tip.setPadding(dp(4),dp(4),dp(4),dp(10));col.addView(tip);
  final int thumbRad=dp(12);
  for(final String[] row:list){
   final String id=row[0],st=row[2]==null?"":row[2],detail=row[3]==null?"":row[3];
   long stamp=0;try{stamp=Long.parseLong(row[1]);}catch(Exception ignored){}
   final File file=ReceiptFiles.file(db,id);
   final boolean has=file.isFile();
   boolean ok="已识别".equals(st),working="识别中".equals(st)||"排队中".equals(st);

   LinearLayout card=layout(true);card.setPadding(dp(12),dp(12),dp(12),dp(12));
   card.setBackground(cardBg(18));elevate(card,1.5f);card.setGravity(Gravity.TOP);

   // 左侧圆角实景缩略图（点开看大图）
   FrameLayout thumbWrap=new FrameLayout(this);thumbWrap.setBackground(strokeBox(SUBTLE,LINE,1f,12));
   if(has){
    final ImageView iv=new ImageView(this);iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
    iv.setOutlineProvider(new ViewOutlineProvider(){public void getOutline(View v,Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),thumbRad);}});
    iv.setClipToOutline(true);
    thumbWrap.addView(iv,new FrameLayout.LayoutParams(-1,-1));
    final int req=dp(110);
    new Thread(()->{
     Bitmap bmp=decodeThumb(file,req);
     if(bmp!=null)runOnUiThread(()->{if(!isDestroyed())iv.setImageBitmap(bmp);});
    },"shot-thumb").start();
    thumbWrap.setOnClickListener(v->previewShotImage(file));pressable(thumbWrap);
   }else{
    thumbWrap.addView(new Icons.Glyph(this,"识别",MUTED),new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));
   }
   card.addView(thumbWrap,size(dp(58),dp(78)));

   // 右侧信息与操作
   LinearLayout right=layout(false);right.setPadding(dp(12),dp(1),0,0);
   LinearLayout topLine=layout(true);
   int badgeBg=ok?MINT:working?SUBTLE:SPENT_BG;
   int badgeFg=ok?GREEN:working?SUB:SPENT_TEXT;
   TextView tag=label(st.isEmpty()?"待处理":st,11,badgeFg,true);
   tag.setPadding(dp(8),dp(3),dp(8),dp(3));tag.setBackground(box(badgeBg,99));
   topLine.addView(tag);space(topLine,8);
   TextView tm=num(label(shotTimeLabel(stamp),12,MUTED,false));fit(tm);fill(topLine,tm);
   right.addView(topLine);space(right,7);

   TextView desc=label(detail.isEmpty()?"等待本机识别":detail,13,ok?INK:SUB,false);
   desc.setMaxLines(2);desc.setEllipsize(TextUtils.TruncateAt.END);desc.setLineSpacing(dp(3),1f);
   right.addView(desc);space(right,10);

   LinearLayout actions=layout(true);
   boolean canRun=has&&!ocrBusy;
   String runText=working&&ocrBusy?"识别中…":ok?"识别并入账":"重新识别";
   TextView retry=label(runText,12,canRun?GREEN:MUTED,true);retry.setGravity(Gravity.CENTER);
   retry.setPadding(dp(13),dp(7),dp(13),dp(7));
   retry.setBackground(canRun?pressFillBg(MINT,0x220d6b5d,99):box(SUBTLE,99));
   if(canRun){retry.setOnClickListener(v->startOcrId(id));pressable(retry);}
   actions.addView(retry);space(actions,8);

   TextView del=label("移除",12,SPENT_TEXT,true);del.setGravity(Gravity.CENTER);
   del.setPadding(dp(13),dp(7),dp(13),dp(7));del.setBackground(pressFillBg(SPENT_BG,0x180d6b5d,99));
   del.setOnClickListener(v->{ReceiptFiles.finish(db,id);draw();say("已移除");});pressable(del);
   actions.addView(del);

   right.addView(actions);
   fill(card,right);
   col.addView(card);space(col,10);
  }
 }
 Dialog ocrDialog;
 Dialog sheetDialog(LinearLayout content,boolean wide){
  Dialog d=new Dialog(this);
  d.requestWindowFeature(Window.FEATURE_NO_TITLE);
  LinearLayout frame=layout(false);
  frame.setBackground(strokeBox(BG,LINE,1f,24));
  frame.addView(content,size(-1,-2));
  d.setContentView(frame);
  Window w=d.getWindow();
  if(w!=null){
   w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
   w.setDimAmount(0.42f);
   w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
   int maxW=Math.min(dp(wide?440:380),Math.round(getResources().getDisplayMetrics().widthPixels*0.92f));
   w.setLayout(maxW,WindowManager.LayoutParams.WRAP_CONTENT);
  }
  if(animEnabled()){
   frame.setAlpha(0f);frame.setTranslationY(dp(14));
   frame.animate().alpha(1f).translationY(0f).setDuration(220).setInterpolator(EASE_OUT).start();
  }
  return d;
 }
 LinearLayout sheetHeader(String iconName,String titleText,String subtitle,View.OnClickListener onClose){
  LinearLayout head=layout(true);head.setPadding(dp(18),dp(16),dp(14),dp(10));
  if(iconName!=null){
   FrameLayout ic=new FrameLayout(this);ic.setBackground(box(MINT,12));
   ic.addView(new Icons.Glyph(this,iconName,GREEN),new FrameLayout.LayoutParams(dp(19),dp(19),Gravity.CENTER));
   head.addView(ic,size(dp(36),dp(36)));space(head,10);
  }
  LinearLayout titles=layout(false);
  TextView t=label(titleText,17,INK,true);fit(t);titles.addView(t);
  if(subtitle!=null&&!subtitle.isEmpty()){
   space(titles,2);
   TextView s=label(subtitle,12,MUTED,false);fit(s);titles.addView(s);
  }
  fill(head,titles);
  if(onClose!=null){
   TextView close=label("×",20,SUB,true);close.setGravity(Gravity.CENTER);
   close.setBackground(pressFillBg(SUBTLE,0x180d6b5d,99));
   close.setContentDescription("关闭");close.setOnClickListener(onClose);pressable(close);
   head.addView(close,size(dp(32),dp(32)));
  }
  return head;
 }
 void showOcrLoading(){
  hideOcrLoading();
  LinearLayout body=layout(true);body.setPadding(dp(20),dp(20),dp(20),dp(20));body.setBackground(cardBg(22));
  ProgressBar pb=new ProgressBar(this);
  pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(GREEN));
  body.addView(pb,size(dp(34),dp(34)));space(body,14);
  LinearLayout txtCol=layout(false);
  txtCol.addView(label("正在识别付款截图",15,INK,true));space(txtCol,4);
  txtCol.addView(label("本机离线处理，不上传图片",12,MUTED,false));
  fill(body,txtCol);
  Dialog d=new Dialog(this);d.requestWindowFeature(Window.FEATURE_NO_TITLE);d.setCancelable(false);
  d.setContentView(body);
  Window w=d.getWindow();
  if(w!=null){
   w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setDimAmount(0.32f);
   w.setLayout(Math.min(dp(320),Math.round(getResources().getDisplayMetrics().widthPixels*0.84f)),WindowManager.LayoutParams.WRAP_CONTENT);
  }
  ocrDialog=d;
  try{d.show();}catch(Exception ignored){}
 }
 void hideOcrLoading(){
  if(ocrDialog!=null){try{if(ocrDialog.isShowing())ocrDialog.dismiss();}catch(Exception ignored){}ocrDialog=null;}
 }
 void selectImage(){
  if(Build.VERSION.SDK_INT>=33){
   try{
    startActivityForResult(new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*"),4);
    return;
   }catch(ActivityNotFoundException ignored){}
  }
  try{
   startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),4);
  }catch(ActivityNotFoundException e){say("请先启用系统相册或文件管理器");}
 }
 void receive(android.net.Uri u){
  if(u==null)return;
  startOcr(u);
 }
 void startOcr(android.net.Uri u){
  if(ocrBusy){say("正在识别上一张，请稍候");return;}
  try{String id=ReceiptFiles.save(db,u);startOcrId(id);}
  catch(Exception e){say("请选择 6 MB 内的 PNG 或 JPG 图片");}
 }
 void startOcrId(final String id){
  if(ocrBusy)return;
  ocrBusy=true;if(!shotsPage){clearSubpages();clearSelection();addStep=1;}draw();showOcrLoading();
  new Thread(()->{
   String state,detail;List<Journal.Item> items=null;
   try{
    db.getWritableDatabase().execSQL("UPDATE shots SET state='识别中',detail='正在本机识别…' WHERE id=? AND "+ReceiptFiles.PENDING,new Object[]{id});
    runOnUiThread(()->{if(addStep==1||shotsPage)draw();});
    String text=Ocr.recognize(BookActivity.this,ReceiptFiles.file(db,id));
    items=Journal.parse(text,true);
    if(items.isEmpty()){state="未识别";detail="没有读到金额，可点此项重试或手动记账";}
    else{
     state="已识别";StringBuilder sb=new StringBuilder();
     for(int i=0;i<Math.min(items.size(),3);i++){Journal.Item it=items.get(i);if(i>0)sb.append("；");sb.append(it.title).append(" ¥").append(it.amount).append(" "+it.cat);}
     if(items.size()>3)sb.append(" 等 "+items.size()+" 笔");detail=sb.toString();
    }
   }catch(Throwable e){state="未识别";detail="本机识别失败："+(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage());}
   final String fs=state,fd=detail;final List<Journal.Item> fi=items;
   runOnUiThread(()->{
    ocrBusy=false;hideOcrLoading();
    try{
     ContentValues result=new ContentValues();result.put("state",fs);result.put("detail",fd);
     if(db.getWritableDatabase().update("shots",result,"id=? AND "+ReceiptFiles.PENDING,new String[]{id})==0)return;
    }catch(Exception ignored){}
    if(isDestroyed())return;
    if(addStep!=1&&!shotsPage){say("截图处理完成，请在未入账截图查看");return;}
    if(fi!=null&&!fi.isEmpty()){draw();preview(fi,"截图识别",id);}
    else{draw();say(fd);}
   });
  }).start();
 }
 void pasteText(){
  final Dialog[] dlg=new Dialog[1];
  LinearLayout root=layout(false);
  root.addView(sheetHeader("粘贴","粘贴文字记账","自动拆分多笔消费与分类",v->{hideSoft();dlg[0].dismiss();}));

  LinearLayout body=layout(false);body.setPadding(dp(16),dp(2),dp(16),dp(16));
  final EditText input=new EditText(this);
  input.setHint("例如：午饭 25，奶茶 15，打车 32.5\n也可直接粘贴微信或支付宝账单文字");
  input.setTextSize(15);input.setTextColor(INK);input.setHintTextColor(Screen.MUTED);
  input.setLineSpacing(dp(4),1f);input.setMinLines(3);input.setMaxLines(8);
  input.setGravity(Gravity.TOP|Gravity.START);
  input.setBackground(cardBg(16));input.setPadding(dp(14),dp(13),dp(14),dp(13));
  elevate(input,1f);
  body.addView(input,size(-1,-2));space(body,10);

  LinearLayout tools=layout(true);
  TextView pasteBtn=label("粘贴剪贴板",13,GREEN,true);pasteBtn.setGravity(Gravity.CENTER);
  pasteBtn.setPadding(dp(13),dp(8),dp(13),dp(8));pasteBtn.setBackground(pressFillBg(MINT,0x220d6b5d,99));
  pasteBtn.setOnClickListener(v->{
   ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
   if(cm==null||!cm.hasPrimaryClip()||cm.getPrimaryClip().getItemCount()==0){say("剪贴板里还没有文字");return;}
   CharSequence cs=cm.getPrimaryClip().getItemAt(0).coerceToText(this);
   if(cs==null||cs.toString().trim().isEmpty()){say("剪贴板里还没有文字");return;}
   input.setText(cs.toString());input.setSelection(input.getText().length());
  });pressable(pasteBtn);
  tools.addView(pasteBtn);space(tools,8);

  TextView clearBtn=label("清空",13,SUB,true);clearBtn.setGravity(Gravity.CENTER);
  clearBtn.setPadding(dp(13),dp(8),dp(13),dp(8));clearBtn.setBackground(pressFillBg(SUBTLE,0x180d6b5d,99));
  clearBtn.setOnClickListener(v->input.setText(""));pressable(clearBtn);
  tools.addView(clearBtn);
  body.addView(tools,size(-1,-2));space(body,12);

  LinearLayout footer=layout(true);
  TextView cancel=label("取消",15,SUB,true);cancel.setGravity(Gravity.CENTER);cancel.setMinHeight(dp(48));
  cancel.setBackground(pressFillBg(SUBTLE,0x180d6b5d,14));
  cancel.setOnClickListener(v->{hideSoft();dlg[0].dismiss();});pressable(cancel);
  footer.addView(cancel,new LinearLayout.LayoutParams(0,-2,0.85f));space(footer,10);

  TextView go=label("开始识别",15,WHITE,true);go.setGravity(Gravity.CENTER);go.setMinHeight(dp(48));
  go.setBackground(pressFillBg(GREEN,0x30ffffff,14));elevate(go,1.5f);
  go.setOnClickListener(v->{
   String text=input.getText().toString().trim();
   if(text.isEmpty()){say("请先输入或粘贴账单文字");return;}
   hideSoft();dlg[0].dismiss();parseText(text);
  });pressable(go);
  footer.addView(go,new LinearLayout.LayoutParams(0,-2,1.55f));
  body.addView(footer);
  root.addView(body);

  dlg[0]=sheetDialog(root,true);
  dlg[0].show();
 }
 void parseText(String text){
  List<Journal.Item> items=Journal.parse(text==null?"":text.trim(),false);
  if(items.isEmpty()){say("没有识别到金额，可写成“午饭25 打车32”这样的格式");return;}
  preview(items,"文字识别",null);
 }
 String draftTimeText(Journal.Item it){
  String d=fmt("M月d日",calendarFor(it.date).getTime());
  String tm=clockLabel(it.time);
  return "时间待补".equals(tm)?d+" · 时间待补":d+" "+tm;
 }
 interface Done{void run();}
 Dialog editDraft(final Journal.Item it,final Done done){return editDraft(it,done,"保存修改");}
 Dialog editDraft(final Journal.Item it,final Done done,String buttonText){
  final Dialog[] dlg=new Dialog[1];
  JSONObject types=Topics.typesFor(db,it.project);
  final String[] selCat={it.cat},event={Topics.decodeEvent(types,it.project)},role={Topics.decodeRole(types,it.project)};
  final String[] selKind={it.kind};
  final Calendar date=calendarFor(it.date);
  LinearLayout root=layout(false);
  root.addView(sheetHeader("pencil","修改识别结果","调整金额、分类、备注或时间",v->{hideSoft();dlg[0].dismiss();}));

  ScrollView sv=new ScrollView(this);sv.setVerticalScrollBarEnabled(false);
  LinearLayout body=layout(false);body.setPadding(dp(16),dp(2),dp(16),dp(16));

  // 支出 / 收入切换
  LinearLayout toggle=layout(true);toggle.setBackground(cardBg(15));toggle.setPadding(dp(4),dp(4),dp(4),dp(4));
  final TextView outBtn=label("支出",14,WHITE,true),inBtn=label("收入",14,SUB,true);
  outBtn.setGravity(Gravity.CENTER);outBtn.setPadding(0,dp(9),0,dp(9));
  inBtn.setGravity(Gravity.CENTER);inBtn.setPadding(0,dp(9),0,dp(9));
  CheckBox claim=reimbursementBox(it.reimbursable,it.kind);
  final Runnable syncToggle=()->{
   claim.setVisibility("支出".equals(selKind[0])?View.VISIBLE:View.GONE);
   boolean inc="收入".equals(selKind[0])||"退款".equals(selKind[0]);
   outBtn.setTextColor(inc?SUB:WHITE);outBtn.setBackground(inc?pressFillBg(0x00000000,0x140d6b5d,11):pressFillBg(GREEN,0x30ffffff,11));
   inBtn.setTextColor(inc?WHITE:SUB);inBtn.setBackground(inc?pressFillBg(GREEN,0x30ffffff,11):pressFillBg(0x00000000,0x140d6b5d,11));
  };
  syncToggle.run();
  final Runnable[] refreshNotes={null};
  outBtn.setOnClickListener(v->{selKind[0]="支出";syncToggle.run();if(refreshNotes[0]!=null)refreshNotes[0].run();});pressable(outBtn);
  inBtn.setOnClickListener(v->{selKind[0]="收入";syncToggle.run();if(refreshNotes[0]!=null)refreshNotes[0].run();});pressable(inBtn);
  fill(toggle,outBtn);space(toggle,4);fill(toggle,inBtn);
  body.addView(toggle);space(body,12);

  // 金额卡
  body.addView(label("金额",12,MUTED,true));space(body,5);
  LinearLayout amtWrap=layout(true);amtWrap.setBackground(cardBg(14));amtWrap.setPadding(dp(14),dp(4),dp(14),dp(4));
  amtWrap.addView(label("¥",20,GREEN,true));space(amtWrap,6);
  final EditText amt=new EditText(this);amt.setHint("0.00");amt.setText(it.amount);amt.setSingleLine();amt.setInputType(8194);
  amt.setTextSize(20);amt.setTextColor(INK);amt.setHintTextColor(Screen.MUTED);amt.setBackgroundColor(Color.TRANSPARENT);
  amt.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL),Typeface.BOLD);amt.setFontFeatureSettings("tnum");
  amt.setPadding(0,dp(10),0,dp(10));fill(amtWrap,amt);
  body.addView(amtWrap);space(body,12);

  // 分类选择卡
  body.addView(label("分类",12,MUTED,true));space(body,5);
  LinearLayout catCard=layout(true);catCard.setBackground(pressCardBg(14));catCard.setPadding(dp(12),dp(10),dp(14),dp(10));
  final Icons.CatIcon catIcon=new Icons.CatIcon(this,selCat[0],catColor(selCat[0]));
  catCard.addView(catIcon,size(dp(30),dp(30)));space(catCard,10);
  final TextView catLabel=label(Topics.parent(selCat[0]),15,INK,true);fill(catCard,catLabel);
  catCard.addView(label("更换 ›",13,GREEN,true));
  final FrameLayout draftNoteSlot=new FrameLayout(this);
  final PlanNote memo=new PlanNote(this,it.cat,it.memo);
  refreshNotes[0]=()->fillNoteSlot(draftNoteSlot,memo,selCat[0],isIncomeKind(selKind[0]),false,7);
  LinearLayout subs=layout(false),roles=layout(false),topic=layout(true);
  Runnable refreshSubs=()->topics.subRow(subs,selCat[0],false,n->{selCat[0]=n;refreshNotes[0].run();});
  boolean historicalRole=!role[0].isEmpty();
  Runnable refreshRoles=()->{
   if(!historicalRole&&!Topics.supportsRole(db,selCat[0]))role[0]="";
   topics.roleRow(roles,selCat[0],role[0],r->role[0]=r);
  };
  refreshSubs.run();refreshRoles.run();topics.chip(topic,event[0],date,false,n->event[0]=n);
  catCard.setOnClickListener(v->pickCategory(Topics.parent(selCat[0]),"收入".equals(selKind[0])||"退款".equals(selKind[0]),(name,income)->{
   if(!Topics.parent(selCat[0]).equals(name))selCat[0]=name;selKind[0]=typeFor(name,income,selKind[0]);
   catIcon.setCat(name,catColor(name));catLabel.setText(name);syncToggle.run();refreshSubs.run();refreshRoles.run();
   refreshNotes[0].run();
  }));pressable(catCard);
  body.addView(catCard);body.addView(subs);body.addView(roles);body.addView(topic);space(body,12);

  // 说明与备注
  body.addView(label("说明 / 商户",12,MUTED,true));space(body,5);
  final EditText title=new EditText(this);title.setHint("如 瑞幸咖啡、美团外卖");title.setText(it.title);title.setSingleLine();
  title.setTextSize(15);title.setTextColor(INK);title.setHintTextColor(Screen.MUTED);title.setBackground(cardBg(14));title.setPadding(dp(14),dp(11),dp(14),dp(11));
  body.addView(title);space(body,10);

  body.addView(label("备注",12,MUTED,true));space(body,5);
  memo.setSingleLine();
  memo.setTextSize(15);memo.setTextColor(INK);memo.setHintTextColor(Screen.MUTED);memo.setBackground(cardBg(14));memo.setPadding(dp(14),dp(11),dp(14),dp(11));
  body.addView(memo);
  fillNoteSlot(draftNoteSlot,memo,selCat[0],isIncomeKind(selKind[0]),false,7);
  body.addView(draftNoteSlot,size(-1,-2));
  space(body,12);

  // 日期与时间
  body.addView(label("交易时间",12,MUTED,true));space(body,6);
  final String[] clock={it.time};
  LinearLayout dtRow=layout(true);
  dtRow.addView(dateChip(date));space(dtRow,8);dtRow.addView(timeChip(clock));
  body.addView(dtRow);body.addView(claim);space(body,16);

  LinearLayout footer=layout(true);
  TextView cancel=label("取消",15,SUB,true);cancel.setGravity(Gravity.CENTER);cancel.setMinHeight(dp(48));
  cancel.setBackground(pressFillBg(SUBTLE,0x180d6b5d,14));
  cancel.setOnClickListener(v->{hideSoft();dlg[0].dismiss();});pressable(cancel);
  footer.addView(cancel,new LinearLayout.LayoutParams(0,-2,0.85f));space(footer,10);

  TextView ok=label(buttonText,15,WHITE,true);ok.setGravity(Gravity.CENTER);ok.setMinHeight(dp(48));
  ok.setBackground(pressFillBg(GREEN,0x30ffffff,14));elevate(ok,1.5f);
  ok.setOnClickListener(v->{
   String a=amt.getText().toString().trim();
   if(!a.matches("[0-9]{1,9}(\\.[0-9]{1,2})?")||Double.parseDouble(a)<=0){say("请检查金额");return;}
   try{
    Journal.Item edit=new Journal.Item();
    edit.date=fmt("yyyy-MM-dd",date.getTime());edit.time=clock[0];
    edit.amount=a;edit.kind=selKind[0];edit.reimbursable="支出".equals(edit.kind)&&claim.isChecked();
    edit.cat=selCat[0];edit.project=Topics.encode(event[0],role[0]);
    edit.title=title.getText().toString().trim().isEmpty()?Topics.leaf(edit.cat):title.getText().toString().trim();
    edit.memo=memo.value();
    String issue=SyncFields.error(ReceiptImport.data(edit,""));
    if(!issue.isEmpty()){say(issue);return;}
    it.date=edit.date;it.time=edit.time;it.amount=a;it.kind=edit.kind;it.reimbursable=edit.reimbursable;
    it.cat=edit.cat;it.project=edit.project;it.title=edit.title;it.memo=edit.memo;
    hideSoft();dlg[0].dismiss();done.run();
   }catch(Exception ex){say("内容太长");}
  });pressable(ok);
  footer.addView(ok,new LinearLayout.LayoutParams(0,-2,1.55f));
  body.addView(footer);

  sv.addView(body);
  root.addView(sv,new LinearLayout.LayoutParams(-1,-2));
  dlg[0]=sheetDialog(root,true);
  dlg[0].show();
  return dlg[0];
 }
 final ReceiptImport imports=new ReceiptImport();
 void preview(final List<Journal.Item> items,final String source,final String shotId){
  final Map<Journal.Item,String> warnings;
  try{warnings=ReceiptImport.inspect(db,items);}
  catch(Exception failed){say("暂时无法核对已有账单，请稍后重试");return;}
  for(Journal.Item item:warnings.keySet())item.selected=false;
  final Map<Journal.Item,String> approved=new IdentityHashMap<>();
  final Dialog[] dlg=new Dialog[1];
  LinearLayout root=layout(false);
  String iconName="截图识别".equals(source)?"识别":"粘贴";
  root.addView(sheetHeader(iconName,"核对识别结果",warnings.isEmpty()?source+" · 点卡片可修改详情":"疑似重复已取消勾选，确为另一笔可重新勾选",v->dlg[0].dismiss()));

  // 顶部实时汇总条
  LinearLayout sumWrap=layout(true);sumWrap.setPadding(dp(16),0,dp(16),dp(10));
  LinearLayout sumCard=layout(true);sumCard.setBackground(strokeBox(MINT,MINT_DEEP,1f,14));sumCard.setPadding(dp(13),dp(9),dp(13),dp(9));
  final TextView sumLeft=num(label("",12,GREEN,true));
  final TextView sumRight=num(label("",13,INK,true));
  sumCard.addView(sumLeft);space(sumCard,8);sumRight.setGravity(Gravity.END);fill(sumCard,sumRight);
  sumWrap.addView(sumCard,size(-1,-2));
  root.addView(sumWrap);

  // 底部按钮（先声明以便汇总回调更新计数）
  final TextView saveBtn=label("确认入账",15,WHITE,true);
  final Runnable updateSummary=()->{
   int sel=0,other=0;long outCents=0,inCents=0,refund=0;boolean include=db.includeReimbursable();
   for(Journal.Item it:items){
    if(!it.selected)continue;
    sel++;
    try{
     if(it.reimbursable&&!include&&"支出".equals(it.kind))continue;
     long c=it.cents();
     if("收入".equals(it.kind))inCents+=c;
     else if("退款".equals(it.kind))refund+=c;
     else if("支出".equals(it.kind))outCents+=c;
     else other++;
    }catch(Exception ignored){}
   }
   sumLeft.setText("已选 "+sel+" / "+items.size()+" 笔");
   StringBuilder sb=new StringBuilder();
   if(outCents>0)sb.append("支出 ").append(money(outCents));
   if(inCents>0){if(sb.length()>0)sb.append(" · ");sb.append("收入 ").append(money(inCents));}
   if(refund>0){
    if(sb.length()>0)sb.append(" · ");
    sb.append("退款 ").append(money(refund)).append(" · 净支出 ").append(money(outCents-refund));
   }
   if(other>0){if(sb.length()>0)sb.append(" · ");sb.append(other).append(" 笔不计收支");}
   if(sb.length()==0)sb.append(sel>0?"可报销 · 未计入支出":"未勾选账目");
   sumRight.setText(sb.toString());
   saveBtn.setText(sel>0?"确认入账（"+sel+" 笔）":"请先勾选账目");
   saveBtn.setBackground(sel>0?pressFillBg(GREEN,0x30ffffff,14):box(MUTED,14));
  };

  ScrollView sv=new ScrollView(this);sv.setVerticalScrollBarEnabled(false);
  LinearLayout list=layout(false);list.setPadding(dp(16),dp(2),dp(16),dp(8));
  for(final Journal.Item it:items){
   it.cat=db.recognizedCategory(it.cat,"收入".equals(it.kind)||"退款".equals(it.kind));
   final LinearLayout card=layout(true);card.setPadding(dp(11),dp(11),dp(12),dp(11));
   card.setBackground(pressCardBg(16));elevate(card,1f);
   card.setAlpha(it.selected||warnings.containsKey(it)?1f:0.52f);

   // 自定义圆角勾选框
   final TextView check=label(it.selected?"✓":"",13,WHITE,true);check.setGravity(Gravity.CENTER);
   check.setBackground(it.selected?box(GREEN,8):strokeBox(WHITE,LINE,1.5f,8));
   FrameLayout checkHit=new FrameLayout(this);checkHit.setPadding(dp(2),dp(6),dp(10),dp(6));
   checkHit.addView(check,new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));
   checkHit.setContentDescription((it.selected?"取消勾选":"勾选")+it.title);
   checkHit.setOnClickListener(v->{
    it.selected=!it.selected;
    if(it.selected&&warnings.containsKey(it))approved.put(it,warnings.get(it));else approved.remove(it);
    checkHit.setContentDescription((it.selected?"取消勾选":"勾选")+it.title);
    check.setText(it.selected?"✓":"");
    check.setBackground(it.selected?box(GREEN,8):strokeBox(WHITE,LINE,1.5f,8));
    card.setAlpha(it.selected||warnings.containsKey(it)?1f:0.52f);
    updateSummary.run();
   });
   card.addView(checkHit);

   final Icons.CatIcon categoryIcon=new Icons.CatIcon(this,it.cat,catColor(it.cat));
   card.addView(categoryIcon,size(dp(38),dp(38)));

   LinearLayout mid=layout(false);mid.setPadding(dp(10),0,dp(8),0);
   final TextView title=label(Topics.title(it.cat,it.title,it.memo),15,INK,true);fit(title);
   mid.addView(title);space(mid,5);
   if(warnings.containsKey(it)){
    TextView warning=label("疑似重复 · "+warnings.get(it),12,SPENT_TEXT,true);
    warning.setOnClickListener(v->checkHit.performClick());mid.addView(warning);space(mid,4);
   }

   LinearLayout metaRow=layout(true);
   final TextView catPill=label(Topics.display(it.cat),11,GREEN,true);
   catPill.setPadding(dp(7),dp(2),dp(7),dp(2));
   final Runnable tintCat=()->{
    int col=catColor(it.cat);
    catPill.setText((it.reimbursable?"可报销 · ":"")+Topics.display(it.cat));
    catPill.setTextColor(Icons.blend(col,0xff122b27,0.16f));
    catPill.setBackground(box(Icons.blend(col,0xffffffff,0.85f),7));
   };
   tintCat.run();
   metaRow.addView(catPill);space(metaRow,6);
   final TextView tm=num(label(draftTimeText(it),11,MUTED,false));fit(tm);metaRow.addView(tm);
   mid.addView(metaRow);
   fill(card,mid);

   LinearLayout right=layout(false);right.setGravity(Gravity.END);
   final boolean[] isInc={"收入".equals(it.kind)||"退款".equals(it.kind)};
   final TextView price=num(label((isInc[0]?"+":"−")+"¥"+it.amount,15,isInc[0]?GREEN:INK,true));
   price.setSingleLine();right.addView(price);space(right,4);
   right.addView(label("修改 ›",11,MUTED,false));
   card.addView(right);

   card.setOnClickListener(v->editDraft(it,()->{
    if(warnings.containsKey(it)){
     dlg[0].dismiss();preview(items,source,shotId);return;
    }
    checkHit.setContentDescription((it.selected?"取消勾选":"勾选")+it.title);
    categoryIcon.setCat(it.cat,catColor(it.cat));
    title.setText(Topics.title(it.cat,it.title,it.memo));
    tintCat.run();
    tm.setText(draftTimeText(it));
    boolean inc="收入".equals(it.kind)||"退款".equals(it.kind);
    price.setText((inc?"+":"−")+"¥"+it.amount);
    price.setTextColor(inc?GREEN:INK);
    updateSummary.run();
   }));pressable(card);

   list.addView(card);space(list,8);
  }
  sv.addView(list);
  int maxListH=Math.round(getResources().getDisplayMetrics().heightPixels*0.50f);
  int estListH=Math.min(maxListH,dp(Math.max(92,items.size()*76+16)));
  root.addView(sv,new LinearLayout.LayoutParams(-1,estListH));

  LinearLayout footer=layout(true);footer.setPadding(dp(16),dp(10),dp(16),dp(16));
  TextView cancel=label("取消",15,SUB,true);cancel.setGravity(Gravity.CENTER);cancel.setMinHeight(dp(48));
  cancel.setBackground(pressFillBg(SUBTLE,0x180d6b5d,14));
  cancel.setOnClickListener(v->dlg[0].dismiss());pressable(cancel);
  footer.addView(cancel,new LinearLayout.LayoutParams(0,-2,0.85f));space(footer,10);

  saveBtn.setGravity(Gravity.CENTER);saveBtn.setMinHeight(dp(48));elevate(saveBtn,1.5f);
  saveBtn.setOnClickListener(v->{
   int sel=0;for(Journal.Item it:items)if(it.selected)sel++;
   if(sel==0){say("请先勾选要入账的记录");return;}
   saveParsed(items,source,shotId,approved,dlg[0]);
  });pressable(saveBtn);
  footer.addView(saveBtn,new LinearLayout.LayoutParams(0,-2,1.65f));
  root.addView(footer);

  updateSummary.run();
  dlg[0]=sheetDialog(root,true);
  dlg[0].show();
 }
 void saveParsed(List<Journal.Item> items,String source,String shotId){
  saveParsed(items,source,shotId,Collections.emptyMap(),null);
 }
 void saveParsed(List<Journal.Item> items,String source,String shotId,Map<Journal.Item,String> approved,Dialog preview){
  ReceiptImport.Result result=imports.save(db,items,source,shotId,approved);
  if(!result.error.isEmpty()){say(result.error);return;}
  if(preview!=null)preview.dismiss();
  if(result.closed){say("本次导入已处理");return;}
  if(result.recheck){
   say("发现可能重复的记录，请重新核对");preview(items,source,shotId);return;
  }
  month=calendarFor(result.first);
  if(shotsPage&&shotCount()>0)draw();else home(0);
  say("已记入 "+result.count+" 笔");autoSend();
 }
 // ============ 记一笔 / 修改 / 删除 ============
 void saveQuick(String type,String cat,String amount,String note,Calendar day){
  try{
   if("收入".equals(type))type=typeFor(cat,true,type);
   String raw=amount.endsWith(".")?amount.substring(0,amount.length()-1):amount;
   if(!raw.matches("[0-9]{1,9}(\\.[0-9]{1,2})?")||Double.parseDouble(raw)<=0)throw new Exception();
   String amt=String.format(Locale.US,"%.2f",Double.parseDouble(raw));long cents=Store.cents(amt);
   if(cents<=0)throw new Exception();
   String id=UUID.randomUUID().toString();
   if(!Topics.supportsRole(db,cat))addRole="";
   JSONObject o=new JSONObject().put("date",fmt("yyyy-MM-dd",day.getTime())).put("time",fmt("HH:mm:ss",day.getTime())).put("merchant",note.isEmpty()?Topics.leaf(cat):note).put("category",cat).put("type",type).put("amount",amt).put("cents",cents).put("channel","手动记账").put("reimbursable","支出".equals(type)&&addReimbursable).put("project",chosenProject(day)).put("note",note).put("ref",id);
   String issue=SyncFields.error(o);
   if(!issue.isEmpty()){say(issue);return;}
   db.insertLocal(id,o);
   resetDraftState();clearSubpages();clearSelection();if(tab!=CALENDAR)tab=0;filter="";query="";flow=tab==CALENDAR?"all":"out";limit=40;month=(Calendar)day.clone();
   draw();say("已记下 "+Topics.display(cat)+" "+money(cents));
   autoSend();
  }catch(Exception e){say("请输入大于 0 的金额");}
 }
 void saveEdit(Entry e,JSONObject f){
  String issue=SyncFields.error(f,true);
  if(!issue.isEmpty()){say(issue);return;}
  try{
   if(mutateRows(Collections.singleton(e.key()),f,false)!=1){
    draw();say("未能修改，账单可能已变化，请重新核对");return;
   }
   if(f.has("date")&&query.isEmpty())month=calendarFor(f.getString("date"));
   draw();say("已保存修改");
   autoSend();
  }catch(Exception ex){say("保存失败");}
 }
 void saveNote(Entry e,String nt){
  try{
   JSONObject f=new JSONObject().put("note",nt);
   saveEdit(e,f);
  }catch(Exception ex){say("保存失败");}
 }
 void deleteEntry(Entry e){
  if(mutateRows(Collections.singleton(e.key()),null,true)!=1){draw();say("未能删除，请重新核对");return;}
  draw();say("已删除");
  autoSend();
 }
 protected void onActivityResult(int a,int b,Intent data){
  super.onActivityResult(a,b,data);
  if(LedgerExport.Request.accepts(a)){
   LedgerExport.Request request=pendingExport;
   if(request!=null&&request.code!=a)return;
   pendingExport=null;
   boolean accepted=LedgerExport.Request.consume(db,request,a);
   if(b!=RESULT_OK)return;
   android.net.Uri uri=data==null?null:data.getData();
   if(!accepted||uri==null||!"content".equals(uri.getScheme())){
    say("导出请求已失效，请重新选择日期和保存位置");return;
   }
   saveExport(request,uri);return;
  }
  if(b!=RESULT_OK||data==null)return;
  if(a==4){startOcr(data.getData());return;}
 }
}
