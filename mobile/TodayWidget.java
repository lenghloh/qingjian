package cn.qingjian.book;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.*;
import android.util.*;
import android.view.View;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

public final class TodayWidget extends AppWidgetProvider {
 static final String OPEN="cn.qingjian.book.TODAY", REFRESH="cn.qingjian.book.REFRESH_DAY";

 static final class Tx {
  String time,label,cat,kind;
  long cents;
  boolean income;
 }

 static final class Seg {
  String name;
  long cents;
  int color;
  int pct;
  Seg(String n,long c,int col,int p){name=n;cents=c;color=col;pct=p;}
 }

 static final class Summary {
  long total,positive,income;
  int count,incomeCount;
  Map<String,Long> groups=new TreeMap<>();
  ArrayList<String> order=new ArrayList<>();
  ArrayList<Tx> txs=new ArrayList<>();

  void add(String kind,String category,long cents,String clock,String merchant,String memo){
   if(kind==null||cents<=0)return;
   Screen.Entry e=new Screen.Entry();e.kind=kind;e.category=category;e.cents=cents;
   String cat=e.cat();
   if("收入".equals(kind)){
    income+=cents;incomeCount++;
    addTx(kind,category,cents,clock,merchant,memo,true);
    return;
   }
   if(!e.expense())return;
   if("支出".equals(kind))count++;
   total+=e.net();
   groups.put(cat,groups.getOrDefault(cat,0L)+e.net());
   addTx(kind,category,cents,clock,merchant,memo,"退款".equals(kind));
  }

  void addTx(String kind,String category,long cents,String clock,String merchant,String memo,boolean isInc){
   Tx t=new Tx();
   t.kind=kind;t.cat=category==null||category.isEmpty()?"待分类":Topics.parent(category);t.cents=cents;t.income=isInc;
   t.time=clock!=null&&clock.length()>=5?clock.substring(0,5):"";
   t.label=Topics.title(category,merchant,memo);
   txs.add(t);
  }

  void rank(){
   positive=0;order.clear();
   for(String key:groups.keySet())if(groups.get(key)>0){order.add(key);positive+=groups.get(key);}
   order.sort((a,b)->Long.compare(groups.get(b),groups.get(a)));
   // 今日明细优先按金额从高到低排序（支出排前，同金额按最新时间）
   txs.sort((a,b)->{
    if(a.income!=b.income)return a.income?1:-1;
    int cmp=Long.compare(b.cents,a.cents);
    return cmp!=0?cmp:b.time.compareTo(a.time);
   });
  }
 }

 static Summary read(Store db,String day){
  Summary s=new Summary();
  boolean include=db.includeReimbursable();
  String sql="SELECT kind,category,cents,clock,merchant,memo,NULL,reimbursable FROM mirror WHERE day=? UNION ALL SELECT NULL,NULL,NULL,NULL,NULL,NULL,data,NULL FROM entries WHERE day=? AND "+Store.LOCAL_ROWS;
  try(Cursor c=db.getReadableDatabase().rawQuery(sql,new String[]{day,day})){
   while(c.moveToNext()){
    if(c.isNull(6)){
     if(!include&&c.getInt(7)!=0)continue;
     s.add(c.getString(0),c.getString(1),c.getLong(2),c.getString(3),c.getString(4),c.getString(5));
    }else try{
     JSONObject j=new JSONObject(c.getString(6));
     if(!include&&Store.reimbursable(j))continue;
     if(day.equals(j.optString("date"))){
      long cents=j.has("cents")?j.optLong("cents"):Store.cents(j.optString("amount"));
      s.add(j.optString("type","支出"),j.optString("category"),cents,j.optString("time",""),j.optString("merchant",""),j.optString("note",""));
     }
    }catch(JSONException ignored){}
   }
  }
  s.rank();return s;
 }

 static String money(long v){return (v<0?"−":"")+"¥"+String.format(Locale.US,"%,.2f",Math.abs(v)/100.0);}
 static String shortMoney(long v){
  long a=Math.abs(v);
  if(a>=100000&&a%100==0)return (v<0?"−":"")+"¥"+String.format(Locale.US,"%,d",a/100);
  return money(v);
 }
 static float clamp(float v,float lo,float hi){return Math.max(lo,Math.min(hi,v));}
 static float lerp(float a,float b,float t){return a+(b-a)*clamp(t,0f,1f);}
 static int dpPx(Context c,float dp){return Math.round(dp*c.getResources().getDisplayMetrics().density);}

 static int catColor(Context c,String cat){
  int idx=Journal.index(cat);
  if(idx>=0)return Screen.PALETTE[idx%Screen.PALETTE.length];
  if("待分类".equals(cat)||"其他".equals(cat))return 0xff7c918f;
  try{
   SharedPreferences p=Store.get(c).prefs;
   String[] keys={"customCats.out","customCats.in"};
   for(int side=0;side<2;side++){
    JSONArray a=new JSONArray(p.getString(keys[side],"[]"));
    for(int i=0;i<a.length();i++)if(cat.equals(a.optString(i,"").trim()))
     return Screen.PALETTE[(Journal.categories.length+i+side*4)%Screen.PALETTE.length];
   }
  }catch(Exception ignored){}
  return Screen.PALETTE[(cat.hashCode()&0x7fffffff)%Screen.PALETTE.length];
 }

 // 比例条色块填充色：柔和明亮的浅彩，配深松墨文字（#0E2B26）对比度均 > 7:1
 static int otherColor(){return Icons.blend(Screen.MUTED,Screen.SUBTLE,.72f);}
 static int barFillColor(int col){
  if(col==0xff0f8a76)return 0xff88f5d4;
  if(col==0xff7c918f)return otherColor();
  return Icons.blend(col,0xffffffff,0.48f);
 }

 static int brightColor(int col){
  if(col==0xff0f8a76)return 0xff79f2cc;
  if(col==0xff7c918f)return 0xffa7c6be;
  return Icons.blend(col,0xffffffff,0.34f);
 }

 static void setSize(RemoteViews v,int id,float wDp,float hDp){
  if(Build.VERSION.SDK_INT>=31){
   if(wDp>0)v.setViewLayoutWidth(id,wDp,TypedValue.COMPLEX_UNIT_DIP);
   if(hDp>0)v.setViewLayoutHeight(id,hDp,TypedValue.COMPLEX_UNIT_DIP);
  }
 }

 static void setMargin(RemoteViews v,int id,int side,float dp){
  if(Build.VERSION.SDK_INT>=31)v.setViewLayoutMargin(id,side,dp,TypedValue.COMPLEX_UNIT_DIP);
 }

 static float fitMoneySize(String text,float baseDp,float availWidthDp){
  int len=Math.max(4,text.length());
  float est=availWidthDp/(len*0.60f);
  return clamp(Math.min(baseDp,est),12f,baseDp);
 }

 static Bitmap colorDot(int color,int px){
  int s=Math.max(12,Math.min(30,px));
  Bitmap bmp=Bitmap.createBitmap(s,s,Bitmap.Config.ARGB_8888);
  Canvas cv=new Canvas(bmp);
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  p.setColor(barFillColor(color));
  cv.drawCircle(s/2f,s/2f,s*0.42f,p);
  return bmp;
 }

 static Bitmap iconBadge(Context c,String cat,int color,int px){
  int s=Math.max(20,Math.min(72,px));
  Bitmap bmp=Bitmap.createBitmap(s,s,Bitmap.Config.ARGB_8888);
  Canvas cv=new Canvas(bmp);
  Paint bg=new Paint(Paint.ANTI_ALIAS_FLAG);
  bg.setColor(Icons.blend(color,0xffffffff,0.85f));
  float r=s*0.30f;
  RectF rf=new RectF(0.6f,0.6f,s-0.6f,s-0.6f);
  cv.drawRoundRect(rf,r,r,bg);
  Paint ring=new Paint(Paint.ANTI_ALIAS_FLAG);
  ring.setStyle(Paint.Style.STROKE);
  ring.setStrokeWidth(Math.max(1f,s*0.03f));
  ring.setColor(0x55ffffff);
  cv.drawRoundRect(rf,r,r,ring);
  int ink=Icons.blend(color,0xff122b27,0.18f);
  String artKey="";
  try{artKey=Store.get(c).prefs.getString("categoryIcon."+cat,"");}catch(Exception ignored){}
  Drawable vec=artKey.isEmpty()?null:Icons.vector(c,artKey,ink);
  float box=s*0.60f;
  cv.save();
  cv.translate((s-box)/2f,(s-box)/2f);
  cv.scale(box/24f,box/24f);
  if(vec!=null){vec.setBounds(0,0,24,24);vec.draw(cv);}
  else Icons.draw(cv,cat,1.95f,ink);
  cv.restore();
  return bmp;
 }

 // 带内嵌文字的消费分布比例条：
 // - 超出最大分段数或尾部过窄的零散分类自动合并为「其他」
 // - 每段实测文字宽度，能完整放下「分类 占比」就写完整，其次只写「分类」，放不下不强求、绝不截断
 static Bitmap labeledBar(Context c,Summary s,int wPx,int hPx,float textPx,int maxDirectCats,WidgetTheme.TodayPalette pal){
  int w=Math.max(96,Math.min(720,wPx));
  int h=Math.max(18,Math.min(68,hPx));
  Bitmap bmp=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
  Canvas cv=new Canvas(bmp);
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  float r=h*0.42f;
  RectF fullRect=new RectF(0,0,w,h);

  if(s.positive<=0||s.order.isEmpty()){
   p.setColor(pal.trackBg);
   cv.drawRoundRect(fullRect,r,r,p);
   p.setStyle(Paint.Style.STROKE);
   p.setStrokeWidth(Math.max(1f,h*0.045f));
   p.setColor(pal.trackStroke);
   cv.drawRoundRect(new RectF(0.6f,0.6f,w-0.6f,h-0.6f),r,r,p);
   p.setStyle(Paint.Style.FILL);
   p.setColor(pal.trackHint);
   p.setTextSize(textPx);
   p.setTextAlign(Paint.Align.CENTER);
   String hint="今日暂无消费分布";
   if(p.measureText(hint)<=w-h*0.8f){
    Paint.FontMetrics fm=p.getFontMetrics();
    cv.drawText(hint,w/2f,h/2f-(fm.ascent+fm.descent)/2f,p);
   }
   return bmp;
  }

  // 构建分段列表，按宽度限制与最小可读占比决定是否将尾部合并为「其他」
  ArrayList<Seg> segs=new ArrayList<>();
  int nCats=s.order.size();
  int cap=Math.max(1,maxDirectCats);
  float minSingleW=Math.max(h*0.85f,w*0.09f);
  int keep=0;
  for(int i=0;i<nCats&&keep<cap;i++){
   long amt=s.groups.get(s.order.get(i));
   float estW=(float)(w*(double)amt/s.positive);
   int remaining=nCats-i;
   if(keep>=1&&remaining>=2&&estW<minSingleW)break;
   keep++;
  }
  if(keep==0)keep=1;
  // 若仅剩 1 个分类没被纳入且有空间放最后一段，直接保留原分类名；若剩 ≥2 个则合并为「其他」
  boolean mergeOther=(nCats-keep)>=2;
  if(!mergeOther&&nCats>keep)keep=nCats;
  // 如果总类数超过 cap 且刚好只多 1 类，为避免超过 cap 仍保留前 cap-1 + 其他（当 cap>=2 且多于 cap 类时）
  if(nCats>cap&&cap>=2&&keep>cap-1){
   keep=cap-1;
   mergeOther=true;
  }

  long shownSum=0,otherSum=0;
  for(int i=0;i<keep;i++){
   String name=s.order.get(i);
   long amt=s.groups.get(name);
   if(mergeOther&&"其他".equals(name)){otherSum+=amt;continue;}
   shownSum+=amt;
   int pct=(int)Math.round(100.0*amt/s.positive);
   segs.add(new Seg(name,amt,barFillColor(catColor(c,name)),pct));
  }
  if(mergeOther&&(shownSum<s.positive)){
   long rest=Math.max(otherSum,s.positive-shownSum);
   int pct=Math.max(1,(int)Math.round(100.0*rest/s.positive));
   segs.add(new Seg("其他",rest,otherColor(),pct));
  }

  Path clip=new Path();
  clip.addRoundRect(fullRect,r,r,Path.Direction.CW);
  cv.save();
  cv.clipPath(clip);
  p.setColor(0x24ffffff);
  cv.drawRect(fullRect,p);

  float gap=segs.size()>1?Math.max(2f,h*0.09f):0f;
  float totalGap=gap*(segs.size()-1);
  float usableW=Math.max(1f,w-totalGap);

  Paint tp=new Paint(Paint.ANTI_ALIAS_FLAG);
  tp.setColor(0xff0e2b26);
  tp.setTextSize(textPx);
  tp.setTextAlign(Paint.Align.CENTER);
  tp.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
  Paint.FontMetrics fm=tp.getFontMetrics();
  float textY=h/2f-(fm.ascent+fm.descent)/2f;
  float padX=Math.max(4f,h*0.24f);

  float x=0f;
  for(int i=0;i<segs.size();i++){
   Seg seg=segs.get(i);
   float sw=i==segs.size()-1?(w-x):Math.max(3f,(float)(usableW*(double)seg.cents/s.positive));
   float end=i==segs.size()-1?w:Math.min(w,x+sw);
   p.setColor(seg.color);
   cv.drawRect(x,0,end,h,p);

   // 仅在能够完整容纳文字时绘制，放不下就不强求
   float avail=end-x-padX*2f;
   if(avail>0f){
    String full=seg.name+" "+seg.pct+"%";
    String chosen=null;
    if(tp.measureText(full)<=avail)chosen=full;
    else if(tp.measureText(seg.name)<=avail)chosen=seg.name;
    if(chosen!=null)cv.drawText(chosen,(x+end)/2f,textY,tp);
   }
   x=end+gap;
  }
  cv.restore();
  return bmp;
 }

 static Bitmap donutRing(Context c,Summary s,int px,boolean detailed,WidgetTheme.TodayPalette pal){
  int sz=Math.max(52,Math.min(180,px));
  Bitmap bmp=Bitmap.createBitmap(sz,sz,Bitmap.Config.ARGB_8888);
  Canvas cv=new Canvas(bmp);
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  float stroke=sz*(detailed?0.155f:0.175f);
  float pad=stroke/2f+sz*0.04f;
  RectF rect=new RectF(pad,pad,sz-pad,sz-pad);
  p.setStyle(Paint.Style.STROKE);
  p.setStrokeWidth(stroke);
  p.setStrokeCap(Paint.Cap.BUTT);
  p.setColor(pal.ringTrack);
  cv.drawOval(rect,p);
  if(s.positive>0&&!s.order.isEmpty()){
   float start=-90f;
   int segs=Math.min(s.order.size(),6);
   long shownSum=0;
   for(int i=0;i<segs;i++){
    String k=s.order.get(i);long amt=s.groups.get(k);shownSum+=amt;
    float span=(float)(360.0*amt/s.positive);
    float gap=span>=359f?0f:Math.min(3.2f,span*0.26f);
    p.setColor(barFillColor(catColor(c,k)));
    if(span-gap>0.8f)cv.drawArc(rect,start,span-gap,false,p);
    start+=span;
   }
   if(shownSum<s.positive){
    float span=(float)(360.0*(s.positive-shownSum)/s.positive);
    float gap=Math.min(3.2f,span*0.26f);
    p.setColor(otherColor());
    if(span-gap>0.8f)cv.drawArc(rect,start,span-gap,false,p);
   }
   String topCat=s.order.get(0);
   int topPct=(int)Math.round(100.0*s.groups.get(topCat)/s.positive);
   p.setStyle(Paint.Style.FILL);
   p.setTextAlign(Paint.Align.CENTER);
   p.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
   if(detailed){
    String lbl=topCat.length()>4?topCat.substring(0,4):topCat;
    p.setColor(pal.ringPct);p.setTextSize(sz*0.185f);
    cv.drawText(topPct+"%",sz/2f,sz*0.48f,p);
    p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
    p.setColor(pal.ringLbl);p.setTextSize(sz*0.125f);
    cv.drawText(lbl,sz/2f,sz*0.65f,p);
   }else{
    p.setColor(pal.ringSingle);p.setTextSize(sz*0.215f);
    Paint.FontMetrics fm=p.getFontMetrics();
    cv.drawText(topPct+"%",sz/2f,sz/2f-(fm.ascent+fm.descent)/2f,p);
   }
  }else{
   p.setStyle(Paint.Style.STROKE);
   p.setStrokeCap(Paint.Cap.ROUND);
   p.setStrokeJoin(Paint.Join.ROUND);
   p.setStrokeWidth(Math.max(2f,sz*0.065f));
   p.setColor(pal.ringCheck);
   Path check=new Path();
   check.moveTo(sz*0.35f,sz*0.52f);
   check.lineTo(sz*0.46f,sz*0.63f);
   check.lineTo(sz*0.67f,sz*0.39f);
   cv.drawPath(check,p);
  }
  return bmp;
 }

 static void addSingleTxRow(Context c,RemoteViews parent,String title,String iconKey,String meta,
   long cents,boolean isIncome,float iconDp,boolean dotOnly,float textDp,float metaDp,float sumDp,
   float rowPadVDp,float scale,WidgetTheme.TodayPalette pal){
  RemoteViews r=new RemoteViews(c.getPackageName(),R.layout.today_tx_row);
  int pv=dpPx(c,rowPadVDp);
  r.setViewPadding(R.id.tx_root,0,pv,0,pv);

  int col=catColor(c,iconKey);
  if(dotOnly){
   float dotDp=Math.max(7.5f,Math.min(9.5f,iconDp));
   r.setViewVisibility(R.id.tx_icon,View.VISIBLE);
   setSize(r,R.id.tx_icon,dotDp,dotDp);
   setMargin(r,R.id.tx_icon,RemoteViews.MARGIN_END,5.5f);
   r.setImageViewBitmap(R.id.tx_icon,colorDot(col,Math.round(dotDp*scale)));
  }else{
   r.setViewVisibility(R.id.tx_icon,View.VISIBLE);
   setSize(r,R.id.tx_icon,iconDp,iconDp);
   setMargin(r,R.id.tx_icon,RemoteViews.MARGIN_END,iconDp>=20f?7.5f:6f);
   r.setImageViewBitmap(R.id.tx_icon,iconBadge(c,iconKey,col,Math.round(iconDp*scale)));
  }

  r.setTextViewText(R.id.tx_title,title);
  r.setTextViewTextSize(R.id.tx_title,TypedValue.COMPLEX_UNIT_DIP,textDp);
  r.setTextColor(R.id.tx_title,pal.txTitle);

  if(meta!=null&&!meta.isEmpty()){
   r.setViewVisibility(R.id.tx_meta,View.VISIBLE);
   r.setTextViewText(R.id.tx_meta,meta);
   r.setTextViewTextSize(R.id.tx_meta,TypedValue.COMPLEX_UNIT_DIP,metaDp);
   r.setTextColor(R.id.tx_meta,pal.txMeta);
  }else{
   r.setViewVisibility(R.id.tx_meta,View.GONE);
  }

  String amtStr=(isIncome?"+":"−")+shortMoney(cents);
  r.setTextViewText(R.id.tx_amount,amtStr);
  r.setTextViewTextSize(R.id.tx_amount,TypedValue.COMPLEX_UNIT_DIP,sumDp);
  r.setTextColor(R.id.tx_amount,isIncome?pal.txIn:pal.txOut);
  parent.addView(R.id.today_txs,r);
 }

 // 今日明细填充：超出可完整显示行数时，剩余全部汇总为最后一行「其他 N 笔」，确保文字与金额都完整
 static void populateTxRows(Context c,RemoteViews parent,Summary s,int maxRows,
   float iconDp,boolean dotOnly,float textDp,float metaDp,float sumDp,float rowPadVDp,
   boolean showTime,boolean showCatMeta,float scale,WidgetTheme.TodayPalette pal){
  parent.removeAllViews(R.id.today_txs);
  int total=s.txs.size();
  if(total==0||maxRows<=0)return;
  boolean overflow=total>maxRows&&maxRows>=2;
  int direct=overflow?maxRows-1:Math.min(total,maxRows);
  for(int i=0;i<direct;i++){
   Tx t=s.txs.get(i);
   String meta="";
   if(showCatMeta&&!t.label.equals(t.cat)&&!t.time.isEmpty())meta=t.cat+" · "+t.time;
   else if(showTime&&!t.time.isEmpty())meta=t.time;
   else if(showCatMeta&&!t.label.equals(t.cat))meta=t.cat;
   addSingleTxRow(c,parent,t.label,t.cat,meta,t.cents,t.income,iconDp,dotOnly,textDp,metaDp,sumDp,rowPadVDp,scale,pal);
  }
  if(overflow){
   int restCount=total-direct;
   long netOut=0;
   for(int i=direct;i<total;i++){
    Tx t=s.txs.get(i);
    netOut+=t.income?-t.cents:t.cents;
   }
   boolean restIsIncome=netOut<0;
   addSingleTxRow(c,parent,"其他 "+restCount+" 笔","其他","",Math.abs(netOut),restIsIncome,iconDp,dotOnly,textDp,metaDp,sumDp,rowPadVDp,scale,pal);
  }
 }

 static PendingIntent openIntent(Context c){
  Intent i=new Intent(c,Main.class).setAction(OPEN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  return PendingIntent.getActivity(c,403,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
 }

 static PendingIntent quickOutIntent(Context c){
  Intent i=new Intent(c,Main.class).setAction(QuickWidget.OUT).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  return PendingIntent.getActivity(c,405,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
 }

 static void bindClick(Context c,RemoteViews v){bindClick(c,v,false,false,false);}

 static void bindClick(Context c,RemoteViews v,boolean empty,boolean hasSub,boolean subQuick){
  PendingIntent open=openIntent(c),quick=quickOutIntent(c);
  v.setOnClickPendingIntent(R.id.today_card,open);
  v.setOnClickPendingIntent(R.id.today_empty,empty?quick:open);
  if(hasSub)v.setOnClickPendingIntent(R.id.today_sub,subQuick?quick:open);
 }

 static int transparency(Context c,int widgetId){
  SharedPreferences p=c.getSharedPreferences("book",0);
  int def=p.getInt("todayTransparency",0);
  return widgetId!=AppWidgetManager.INVALID_APPWIDGET_ID?p.getInt("todayTransparency."+widgetId,def):def;
 }

 static WidgetTheme.TodayPalette applyAppearance(RemoteViews v,Context c,int widgetId,int layoutKind){
  AppTheme.apply(c);
  int trans=transparency(c,widgetId);
  WidgetTheme.TodayPalette pal=WidgetTheme.today(c,trans,WidgetTheme.inkMode(c,false,widgetId));
  v.setImageViewResource(R.id.today_bg_img,pal.bgRes);
  v.setInt(R.id.today_bg_img,"setImageAlpha",QuickWidget.alpha(trans));
  v.setTextColor(R.id.today_title,pal.title);
  v.setTextColor(R.id.today_total,pal.total);
  v.setTextColor(R.id.today_empty,pal.empty);
  if(layoutKind==0){
   v.setTextColor(R.id.today_date,pal.count);
   v.setInt(R.id.today_divider,"setBackgroundColor",pal.divider);
  }else if(layoutKind==2){
   v.setTextColor(R.id.today_date,pal.chipText);
   v.setInt(R.id.today_date,"setBackgroundResource",pal.chipBgRes);
  }else if(layoutKind==3){
   v.setTextColor(R.id.today_date,pal.chipText);
   v.setInt(R.id.today_date,"setBackgroundResource",pal.chipBgRes);
   v.setTextColor(R.id.today_sub,pal.sub);
   v.setTextColor(R.id.today_tx_label,pal.section);
   v.setTextColor(R.id.today_tx_count,pal.count);
  }
  return pal;
 }

 static RemoteViews render(Context c,Summary s,String day,int rawW,int rawH,int sizeCount,int widgetId){
  int w=Math.max(100,rawW),h=Math.max(40,rawH);
  float density=c.getResources().getDisplayMetrics().density;
  float scale=Math.min(density,sizeCount>4?1.30f:sizeCount>2?1.65f:2.05f);
  String totalStr=money(s.total);
  String shortDate=day.substring(5).replace('-','/');
  String cnDate=Integer.parseInt(day.substring(5,7))+"月"+Integer.parseInt(day.substring(8,10))+"日";

  // 1) 单行细条模式（2×1 / 3×1 / 4×1 / 5×1，h < 96dp）
  if(h<96){
   RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.today_strip);
   boolean empty=s.txs.isEmpty();
   bindClick(c,v,empty,false,false);WidgetTheme.TodayPalette pal=applyAppearance(v,c,widgetId,0);
   float padH=clamp(w*0.042f,10f,18f);
   float padV=clamp(h*0.10f,5f,10f);
   v.setViewPadding(R.id.today_inner,dpPx(c,padH),dpPx(c,padV),dpPx(c,padH),dpPx(c,padV));

   float ht=clamp((h-44f)/48f,0f,1f);
   float titleDp=lerp(9.5f,11.5f,ht);
   v.setTextViewText(R.id.today_title,w<165?"净支出":"今日净支出");
   v.setTextViewTextSize(R.id.today_title,TypedValue.COMPLEX_UNIT_DIP,titleDp);

   boolean showDate=w>=190;
   v.setViewVisibility(R.id.today_date,showDate?View.VISIBLE:View.GONE);
   if(showDate){
    v.setTextViewText(R.id.today_date,w>=285?shortDate+" · "+s.count+"笔":shortDate);
    v.setTextViewTextSize(R.id.today_date,TypedValue.COMPLEX_UNIT_DIP,Math.max(9f,titleDp-0.8f));
   }

   boolean showSide=w>=185;
   float leftAvail=showSide?(w-padH*2f-17f)*0.45f:(w-padH*2f);
   float totalDp=fitMoneySize(totalStr,lerp(16.5f,22f,ht),leftAvail);
   v.setTextViewText(R.id.today_total,totalStr);
   v.setTextViewTextSize(R.id.today_total,TypedValue.COMPLEX_UNIT_DIP,totalDp);

   boolean showBar=h>=56;
   v.setViewVisibility(R.id.today_bar,showBar?View.VISIBLE:View.GONE);
   if(showBar){
    float barH=lerp(12f,15f,ht);
    setSize(v,R.id.today_bar,0f,barH);
    v.setImageViewBitmap(R.id.today_bar,labeledBar(c,s,Math.round(leftAvail*scale),Math.round(barH*scale),lerp(8.5f,10f,ht)*scale,showSide?2:3,pal));
   }

   v.setViewVisibility(R.id.today_divider,showSide?View.VISIBLE:View.GONE);
   v.setViewVisibility(R.id.today_side,showSide?View.VISIBLE:View.GONE);
   if(showSide){
    int maxTx=h>=64&&w>=235?2:1;
    boolean dotOnly=w<265;
    float iconDp=dotOnly?8f:lerp(15f,18f,ht);
    float rowTextDp=lerp(10.5f,12.5f,ht);
    float rowSumDp=lerp(10.8f,12.5f,ht);
    populateTxRows(c,v,s,maxTx,iconDp,dotOnly,rowTextDp,9.5f,rowSumDp,maxTx>1?1.5f:2f,w>=340,false,scale,pal);
    v.setViewVisibility(R.id.today_txs,empty?View.GONE:View.VISIBLE);
    v.setViewVisibility(R.id.today_empty,empty?View.VISIBLE:View.GONE);
    if(empty){
     v.setTextViewText(R.id.today_empty,w>=250?"暂无消费，点此快速记一笔":"点此快速记一笔");
     v.setTextViewTextSize(R.id.today_empty,TypedValue.COMPLEX_UNIT_DIP,rowTextDp);
    }
   }
   return v;
  }

  // 2) 2×2 / 2×3 紧凑方卡与竖卡（w < 200dp && h >= 96dp）
  //    ① 单行顶栏（今日支出 + 总金额）→ ② 带内嵌文字的比例条 → ③ 宽裕的今日明细（2×2 可显 3~4 笔，超出合并为「其他 N 笔」）
  if(w<200){
   RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.today_compact);
   boolean empty=s.txs.isEmpty();
   bindClick(c,v,empty,false,false);WidgetTheme.TodayPalette pal=applyAppearance(v,c,widgetId,1);
   float wt=clamp((w-115f)/85f,0f,1f);
   float ht=clamp((h-110f)/120f,0f,1f);
   float padH=lerp(9f,12.5f,wt);
   float padV=lerp(7.5f,11f,ht);
   v.setViewPadding(R.id.today_inner,dpPx(c,padH),dpPx(c,padV),dpPx(c,padH),dpPx(c,padV));

   float innerW=w-padH*2f;
   String titleStr=w>=165?"今日净支出":"净支出";
   float titleDp=lerp(10f,11.5f,wt);
   v.setTextViewText(R.id.today_title,titleStr);
   v.setTextViewTextSize(R.id.today_title,TypedValue.COMPLEX_UNIT_DIP,titleDp);

   float titleEstW=titleStr.length()*titleDp+8f;
   float totalDp=fitMoneySize(totalStr,lerp(16.5f,22f,wt),Math.max(52f,innerW-titleEstW));
   v.setTextViewText(R.id.today_total,totalStr);
   v.setTextViewTextSize(R.id.today_total,TypedValue.COMPLEX_UNIT_DIP,totalDp);

   // ② 带内嵌文字的消费分布比例条
   float barH=lerp(15.5f,19f,wt);
   float barTextDp=lerp(9f,10.5f,wt);
   int maxCats=w<155?3:4;
   setSize(v,R.id.today_bar,0f,barH);
   v.setImageViewBitmap(R.id.today_bar,labeledBar(c,s,Math.round(innerW*scale),Math.round(barH*scale),barTextDp*scale,maxCats,pal));

   // ③ 今日明细：单行顶栏省出空间，2×2 清晰显示 3~4 笔，2×3 显示 5~7 笔
   boolean dotOnly=w<170;
   float iconDp=dotOnly?7.5f:lerp(14.5f,16.5f,wt);
   float txTextDp=lerp(10.8f,12.2f,wt);
   float txSumDp=lerp(10.8f,12.2f,wt);
   float txPadV=lerp(1.5f,2.8f,ht);
   float rowEst=Math.max(dotOnly?txTextDp+1.5f:iconDp,txSumDp+1.5f)+txPadV*2f+1f;
   float headerH=Math.max(titleDp,totalDp)+2f;
   float usedH=padV*2f+headerH+barH+10f;
   int maxTx=Math.max(3,Math.min(7,(int)((h-usedH)/rowEst)));
   populateTxRows(c,v,s,maxTx,iconDp,dotOnly,txTextDp,9.5f,txSumDp,txPadV,false,false,scale,pal);

   v.setViewVisibility(R.id.today_txs,empty?View.GONE:View.VISIBLE);
   v.setViewVisibility(R.id.today_empty,empty?View.VISIBLE:View.GONE);
   if(empty){
    v.setTextViewText(R.id.today_empty,"暂无消费，点此快速记一笔");
    v.setTextViewTextSize(R.id.today_empty,TypedValue.COMPLEX_UNIT_DIP,txTextDp);
   }
   return v;
  }

  // 3) 3×2 / 4×2（默认）/ 5×2 横向卡片（w >= 200dp && h < 195dp）
  //    ① 单行顶栏（今日净支出 + 金额 + 日期/笔数胶囊）→ ② 全宽带字比例条 → ③ 4~5 行全宽清晰明细
  if(h<195){
   RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.today);
   boolean empty=s.txs.isEmpty();
   bindClick(c,v,empty,false,false);WidgetTheme.TodayPalette pal=applyAppearance(v,c,widgetId,2);
   float wt=clamp((w-200f)/190f,0f,1f);
   float ht=clamp((h-100f)/95f,0f,1f);
   float t=(wt*0.55f+ht*0.45f);

   float padH=lerp(12f,18f,wt);
   float padV=lerp(8.5f,13f,ht);
   v.setViewPadding(R.id.today_inner,dpPx(c,padH),dpPx(c,padV),dpPx(c,padH),dpPx(c,padV));

   float innerW=w-padH*2f;
   String titleStr=w<245?"净支出":"今日净支出";
   float titleDp=lerp(10.8f,12.8f,t);
   v.setTextViewText(R.id.today_title,titleStr);
   v.setTextViewTextSize(R.id.today_title,TypedValue.COMPLEX_UNIT_DIP,titleDp);

   boolean showChip=w>=235;
   v.setViewVisibility(R.id.today_date,showChip?View.VISIBLE:View.GONE);
   String chipText=w>=305?shortDate+" · "+s.count+" 笔支出":shortDate+" · "+s.count+"笔";
   float chipDp=lerp(9.5f,11f,t);
   if(showChip){
    v.setTextViewText(R.id.today_date,chipText);
    v.setTextViewTextSize(R.id.today_date,TypedValue.COMPLEX_UNIT_DIP,chipDp);
   }

   float chipReserve=showChip?(w>=305?96f:74f):0f;
   float titleReserve=titleStr.length()*titleDp+12f;
   float totalDp=fitMoneySize(totalStr,lerp(20f,27f,t),Math.max(66f,innerW-titleReserve-chipReserve));
   v.setTextViewText(R.id.today_total,totalStr);
   v.setTextViewTextSize(R.id.today_total,TypedValue.COMPLEX_UNIT_DIP,totalDp);

   // ② 全宽带字消费分布比例条
   float barH=lerp(18f,22f,t);
   float barTextDp=lerp(10f,11.8f,t);
   int maxCats=w<250?3:w<330?4:5;
   setSize(v,R.id.today_bar,0f,barH);
   v.setImageViewBitmap(R.id.today_bar,labeledBar(c,s,Math.round(innerW*scale),Math.round(barH*scale),barTextDp*scale,maxCats,pal));

   // ③ 全宽今日明细（单行顶栏后可轻松放 3~5 笔）
   boolean dotOnly=w<225;
   float iconDp=dotOnly?8.5f:lerp(15.5f,20f,t);
   float txTextDp=lerp(11.5f,13.5f,t);
   float txMetaDp=lerp(10f,11.5f,t);
   float txSumDp=lerp(11.8f,13.8f,t);
   float txPadV=lerp(1.6f,2.8f,ht);
   float rowEst=Math.max(dotOnly?txTextDp+1.5f:iconDp,txSumDp+1.5f)+txPadV*2f+1f;
   float headerH=Math.max(titleDp,totalDp)+2f;
   float usedH=padV*2f+headerH+barH+11f;
   int maxTx=Math.max(3,Math.min(5,(int)((h-usedH)/rowEst)));
   boolean showTime=w>=275;
   boolean showCatMeta=w>=345;
   populateTxRows(c,v,s,maxTx,iconDp,dotOnly,txTextDp,txMetaDp,txSumDp,txPadV,showTime,showCatMeta,scale,pal);

   v.setViewVisibility(R.id.today_txs,empty?View.GONE:View.VISIBLE);
   v.setViewVisibility(R.id.today_empty,empty?View.VISIBLE:View.GONE);
   if(empty){
    v.setTextViewText(R.id.today_empty,"今天还没有消费，点击即可快速记一笔");
    v.setTextViewTextSize(R.id.today_empty,TypedValue.COMPLEX_UNIT_DIP,txTextDp);
   }
   return v;
  }

  // 4) 3×3 / 4×3 / 5×3 / 4×4 / 5×4 大尺寸展开看板（w >= 200dp && h >= 195dp）
  //    ① 紧凑总览（今日净支出+金额同行，次行日期胶囊+副信息）+ 右侧环图 → ② 加厚全宽比例条 → ③ 5~9 行宽敞明细
  RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.today_expanded);
  boolean empty=s.txs.isEmpty();
  boolean subQuick=s.income<=0&&s.order.isEmpty();
  bindClick(c,v,empty,true,subQuick);WidgetTheme.TodayPalette pal=applyAppearance(v,c,widgetId,3);
  float wt=clamp((w-200f)/200f,0f,1f);
  float ht=clamp((h-195f)/145f,0f,1f);
  float t=(wt*0.55f+ht*0.45f);

  float padH=lerp(14f,21f,wt);
  float padV=lerp(12f,18f,ht);
  v.setViewPadding(R.id.today_inner,dpPx(c,padH),dpPx(c,padV),dpPx(c,padH),dpPx(c,padV));

  float innerW=w-padH*2f;
  float titleDp=lerp(12f,14.5f,t);
  v.setTextViewText(R.id.today_title,"今日净支出");
  v.setTextViewTextSize(R.id.today_title,TypedValue.COMPLEX_UNIT_DIP,titleDp);

  String chipText=w>=275?cnDate+" · "+s.count+" 笔支出":shortDate+" · "+s.count+"笔";
  v.setTextViewText(R.id.today_date,chipText);
  v.setTextViewTextSize(R.id.today_date,TypedValue.COMPLEX_UNIT_DIP,lerp(10f,12f,t));

  boolean showRing=w>=255;
  float ringDp=showRing?clamp(lerp(48f,68f,t),46f,Math.min(72f,h*0.24f)):0f;
  v.setViewVisibility(R.id.today_ring,showRing?View.VISIBLE:View.GONE);
  if(showRing){
   setSize(v,R.id.today_ring,ringDp,ringDp);
   v.setImageViewBitmap(R.id.today_ring,donutRing(c,s,Math.round(ringDp*scale),ringDp>=58f,pal));
  }

  float leftHeroW=innerW-(showRing?ringDp+12f:0f);
  float titleReserve=5f*titleDp+12f;
  float totalDp=fitMoneySize(totalStr,lerp(24f,34f,t),Math.max(80f,leftHeroW-titleReserve));
  v.setTextViewText(R.id.today_total,totalStr);
  v.setTextViewTextSize(R.id.today_total,TypedValue.COMPLEX_UNIT_DIP,totalDp);

  String subText;
  if(s.income>0){
   subText="收入 "+shortMoney(s.income)+(w>=330?" · 结余 "+shortMoney(s.income-s.total):"");
  }else if(!s.order.isEmpty()){
   String top=s.order.get(0);
   int pct=(int)Math.round(100.0*s.groups.get(top)/s.positive);
   subText="最高 "+top+" "+pct+"%";
  }else{
   subText="点此快速记一笔";
  }
  v.setTextViewText(R.id.today_sub,subText);
  v.setTextViewTextSize(R.id.today_sub,TypedValue.COMPLEX_UNIT_DIP,lerp(10.8f,13f,t));

  // ② 全宽加厚带字消费分布比例条
  float barH=lerp(21f,27f,t);
  float barTextDp=lerp(10.5f,12.8f,t);
  int maxCats=w<255?3:w<330?4:5;
  setSize(v,R.id.today_bar,0f,barH);
  v.setImageViewBitmap(R.id.today_bar,labeledBar(c,s,Math.round(innerW*scale),Math.round(barH*scale),barTextDp*scale,maxCats,pal));

  // ③ 宽敞全宽今日明细
  float secDp=lerp(11f,13f,t);
  v.setTextViewTextSize(R.id.today_tx_label,TypedValue.COMPLEX_UNIT_DIP,secDp);
  v.setTextViewTextSize(R.id.today_tx_count,TypedValue.COMPLEX_UNIT_DIP,Math.max(10f,secDp-0.8f));
  v.setTextViewText(R.id.today_tx_count,s.txs.isEmpty()?"":"共 "+s.txs.size()+" 笔");
  v.setViewVisibility(R.id.today_tx_head,s.txs.isEmpty()?View.GONE:View.VISIBLE);

  float iconDp=lerp(18f,24f,t);
  float txTextDp=lerp(12.2f,14.8f,t);
  float txMetaDp=lerp(10.2f,12.2f,t);
  float txSumDp=lerp(12.5f,15.2f,t);
  float txPadV=lerp(2.2f,4.2f,ht);
  float rowEst=Math.max(iconDp,txSumDp+2f)+txPadV*2f+1.5f;
  float heroH=Math.max(ringDp,totalDp+22f);
  float usedH=padV*2f+heroH+barH+9f+(s.txs.isEmpty()?0f:secDp+11f);
  int maxTx=Math.max(3,Math.min(9,(int)((h-usedH)/rowEst)));
  boolean showTime=w>=245;
  boolean showCatMeta=w>=315;
  populateTxRows(c,v,s,maxTx,iconDp,false,txTextDp,txMetaDp,txSumDp,txPadV,showTime,showCatMeta,scale,pal);

  v.setViewVisibility(R.id.today_txs,empty?View.GONE:View.VISIBLE);
  v.setViewVisibility(R.id.today_empty,empty?View.VISIBLE:View.GONE);
  if(empty){
   v.setTextViewText(R.id.today_empty,"今天还没有消费，点击即可快速记一笔");
   v.setTextViewTextSize(R.id.today_empty,TypedValue.COMPLEX_UNIT_DIP,txTextDp);
  }
  return v;
 }

 static RemoteViews layout(Context c,Summary s,String day,Bundle opts,int widgetId){
  if(opts==null)opts=new Bundle();
  if(Build.VERSION.SDK_INT>=31){
   ArrayList<SizeF> sizes=opts.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
   if(sizes!=null&&!sizes.isEmpty()&&sizes.size()<=16){
    LinkedHashMap<SizeF,RemoteViews> map=new LinkedHashMap<>();
    int valid=0;
    for(SizeF sz:sizes)if(sz!=null&&sz.getWidth()>0&&sz.getHeight()>0)valid++;
    if(valid>0){
     for(SizeF size:sizes){
      if(size==null||size.getWidth()<=0||size.getHeight()<=0)continue;
      map.put(size,render(c,s,day,Math.round(size.getWidth()),Math.round(size.getHeight()),valid,widgetId));
     }
     return new RemoteViews(map);
    }
   }
  }
  boolean landscape=c.getResources().getConfiguration().orientation==2;
  int w=opts.getInt(landscape?AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH:AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,265);
  int h=opts.getInt(landscape?AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT:AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,138);
  return render(c,s,day,w,h,1,widgetId);
 }

 static int[] ids(Context c){return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c,TodayWidget.class));}
 static Intent update(Context c){return new Intent(c,TodayWidget.class).setAction(REFRESH);}
 static final Handler handler=new Handler(Looper.getMainLooper());
 static Runnable pending;
 static void changed(Context context){
  Context c=context.getApplicationContext();
  handler.post(()->{
   if(pending!=null)handler.removeCallbacks(pending);
   pending=()->{if(ids(c).length>0)c.sendBroadcast(update(c));};
   handler.postDelayed(pending,200);
  });
 }

 static synchronized void refresh(Context c,int singleId,Bundle singleOpts){
  AppTheme.apply(c);
  int[] widgets=ids(c);
  AlarmManager alarms=c.getSystemService(AlarmManager.class);
  PendingIntent alarm=PendingIntent.getBroadcast(c,404,update(c),PendingIntent.FLAG_IMMUTABLE);
  if(widgets.length==0){alarms.cancel(alarm);return;}
  Calendar next=Calendar.getInstance();
  String day=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(next.getTime());
  next.add(Calendar.DATE,1);next.set(Calendar.HOUR_OF_DAY,0);next.set(Calendar.MINUTE,0);next.set(Calendar.SECOND,0);next.set(Calendar.MILLISECOND,0);
  alarms.set(AlarmManager.RTC,next.getTimeInMillis(),alarm);
  Summary s=read(Store.get(c),day);
  AppWidgetManager m=AppWidgetManager.getInstance(c);
  if(singleId!=AppWidgetManager.INVALID_APPWIDGET_ID&&singleOpts!=null){
   m.updateAppWidget(singleId,layout(c,s,day,singleOpts,singleId));
   return;
  }
  for(int id:widgets)m.updateAppWidget(id,layout(c,s,day,m.getAppWidgetOptions(id),id));
 }

 @Override public void onDeleted(Context c,int[] appWidgetIds){
  SharedPreferences.Editor e=c.getSharedPreferences("book",0).edit();
  for(int id:appWidgetIds){e.remove("todayTransparency."+id);e.remove("todayInkMode."+id);}
  e.apply();
 }

 @Override public void onReceive(Context c,Intent i){
  super.onReceive(c,i);
  if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())){
   AppTheme.syncLauncherIcon(c);
   QuickWidget.changed(c);
  }
  int targetId=AppWidgetManager.INVALID_APPWIDGET_ID;
  Bundle targetOpts=null;
  if(i!=null&&AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED.equals(i.getAction())){
   targetId=i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);
   targetOpts=i.getBundleExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS);
  }
  final int fid=targetId;
  final Bundle fopts=targetOpts;
  PendingResult pr=goAsync();
  new Thread(()->{
   try{refresh(c.getApplicationContext(),fid,fopts);}
   catch(RuntimeException e){android.util.Log.w("TodayWidget","Refresh failed: "+e.getClass().getSimpleName());}
   finally{if(pr!=null)pr.finish();}
  },"today-widget").start();
 }
}
