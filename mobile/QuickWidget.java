package cn.qingjian.book;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;

public final class QuickWidget extends AppWidgetProvider {
 static final String OUT="cn.qingjian.book.EXPENSE", IN="cn.qingjian.book.INCOME";
 static PendingIntent shortcut(Context c,boolean income){
  Intent i=new Intent(c,Main.class).setAction(income?IN:OUT)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  return PendingIntent.getActivity(c,income?402:401,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 static int alpha(int t){return Math.round(255*(100-Math.min(100,Math.max(0,t)))/100f);}
 static int transparency(Context c,int widgetId){
  SharedPreferences p=c.getSharedPreferences("book",0);
  int def=p.getInt("quickTransparency",0);
  return widgetId!=AppWidgetManager.INVALID_APPWIDGET_ID?p.getInt("quickTransparency."+widgetId,def):def;
 }
 static void updateOne(Context c,AppWidgetManager manager,int id){
  AppTheme.apply(c);
  RemoteViews views=new RemoteViews(c.getPackageName(),R.layout.quick_entry);
  int t=transparency(c,id);
  int alpha=alpha(t);
  WidgetTheme.QuickPalette pal=WidgetTheme.quick(c,t,WidgetTheme.inkMode(c,true,id));
  views.setImageViewResource(R.id.expense_bg,pal.outBgRes);
  views.setImageViewResource(R.id.income_bg,pal.inBgRes);
  views.setInt(R.id.expense_bg,"setImageAlpha",alpha);
  views.setInt(R.id.income_bg,"setImageAlpha",alpha);
  views.setTextColor(R.id.expense_label,pal.outText);
  views.setInt(R.id.expense_icon,"setColorFilter",pal.outIcon);
  views.setTextColor(R.id.income_label,pal.inText);
  views.setInt(R.id.income_icon,"setColorFilter",pal.inIcon);
  views.setOnClickPendingIntent(R.id.expense,shortcut(c,false));
  views.setOnClickPendingIntent(R.id.income,shortcut(c,true));
  manager.updateAppWidget(id,views);
 }
 static void changed(Context c){
  AppWidgetManager m=AppWidgetManager.getInstance(c);
  int[] ids=m.getAppWidgetIds(new ComponentName(c,QuickWidget.class));
  if(ids.length>0)for(int id:ids)updateOne(c,m,id);
 }
 static void settings(Main a){
  final Dialog[] dlg=new Dialog[1];
  WidgetTheme.WallInfo wall=WidgetTheme.readWallpaper(a);
  LinearLayout root=a.layout(false);
  String sub=wall.detected?("已识别壁纸偏"+(wall.lightWallpaper?"浅":"深")+" · 也可桌面长按小组件单独调整"):"也可在桌面长按任意小组件点「设置」单独调整";
  root.addView(a.sheetHeader("明细","桌面小组件外观",sub,v->dlg[0].dismiss()));

  ScrollView sv=new ScrollView(a);sv.setVerticalScrollBarEnabled(false);
  LinearLayout body=a.layout(false);body.setPadding(a.dp(16),a.dp(2),a.dp(16),a.dp(16));
  final int[] vals={a.db.prefs.getInt("todayTransparency",0),a.db.prefs.getInt("quickTransparency",0)};
  final int[] modes={WidgetTheme.inkMode(a,false,AppWidgetManager.INVALID_APPWIDGET_ID),WidgetTheme.inkMode(a,true,AppWidgetManager.INVALID_APPWIDGET_ID)};

  String[] titles={"今日消费小组件","记一笔小组件（2×1）"};
  String[] modeLabels={"自动随壁纸","浅色文字","深色文字"};
  for(int idx=0;idx<2;idx++){
   final int k=idx;
   LinearLayout card=a.layout(false);card.setBackground(a.cardBg(18));card.setPadding(a.dp(14),a.dp(13),a.dp(14),a.dp(13));
   a.elevate(card,1f);
   LinearLayout top=a.layout(true);
   a.fill(top,a.label(titles[k],15,Screen.INK,true));
   final TextView pct=a.num(a.label(vals[k]+"%",12,Screen.GREEN,true));
   pct.setPadding(a.dp(9),a.dp(3),a.dp(9),a.dp(3));pct.setBackground(a.box(Screen.MINT,99));
   top.addView(pct);card.addView(top);a.space(card,8);

   final SeekBar bar=new SeekBar(a);bar.setMax(100);bar.setProgress(vals[k]);bar.setMinimumHeight(a.dp(40));
   bar.setProgressTintList(ColorStateList.valueOf(Screen.GREEN));
   bar.setThumbTintList(ColorStateList.valueOf(Screen.GREEN));
   bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
    public void onProgressChanged(SeekBar s,int p,boolean u){vals[k]=p;pct.setText(p+"%");}
    public void onStartTrackingTouch(SeekBar s){}
    public void onStopTrackingTouch(SeekBar s){}
   });
   card.addView(bar);a.space(card,6);

   LinearLayout presets=a.layout(true);
   for(int p:new int[]{0,25,50,75,100}){
    if(p>0)a.space(presets,6);
    TextView chip=a.num(a.label(p+"%",11,Screen.SUB,true));chip.setGravity(Gravity.CENTER);
    chip.setPadding(0,a.dp(6),0,a.dp(6));chip.setBackground(a.pressFillBg(Screen.SUBTLE,0x180d6b5d,99));
    final int target=p;
    chip.setOnClickListener(v->bar.setProgress(target));a.pressable(chip);
    a.fill(presets,chip);
   }
   card.addView(presets);a.space(card,10);

   card.addView(a.label("文字颜色",12,Screen.MUTED,true));a.space(card,6);
   LinearLayout mRow=a.layout(true);
   final TextView[] mBtns=new TextView[3];
   final Runnable[] syncMode={null};
   for(int mi=0;mi<3;mi++){
    if(mi>0)a.space(mRow,6);
    final int mv=mi;
    TextView mb=a.label(modeLabels[mi],12,Screen.SUB,true);mb.setGravity(Gravity.CENTER);
    mb.setPadding(0,a.dp(8),0,a.dp(8));
    mb.setOnClickListener(v->{modes[k]=mv;syncMode[0].run();});a.pressable(mb);
    mBtns[mi]=mb;
    a.fill(mRow,mb);
   }
   syncMode[0]=()->{
    for(int mi=0;mi<3;mi++){
     boolean on=modes[k]==mi;
     mBtns[mi].setTextColor(on?Screen.WHITE:Screen.SUB);
     mBtns[mi].setBackground(on?a.pressFillBg(Screen.GREEN,0x30ffffff,99):a.pressFillBg(Screen.SUBTLE,0x180d6b5d,99));
    }
   };
   syncMode[0].run();
   card.addView(mRow);
   body.addView(card);a.space(body,10);
  }

  a.space(body,4);
  LinearLayout footer=a.layout(true);
  TextView cancel=a.label("取消",15,Screen.SUB,true);cancel.setGravity(Gravity.CENTER);cancel.setMinHeight(a.dp(48));
  cancel.setBackground(a.pressFillBg(Screen.SUBTLE,0x180d6b5d,14));
  cancel.setOnClickListener(v->dlg[0].dismiss());a.pressable(cancel);
  footer.addView(cancel,new LinearLayout.LayoutParams(0,-2,0.85f));a.space(footer,10);

  TextView apply=a.label("应用到全部",15,Screen.WHITE,true);apply.setGravity(Gravity.CENTER);apply.setMinHeight(a.dp(48));
  apply.setBackground(a.pressFillBg(Screen.GREEN,0x30ffffff,14));a.elevate(apply,1.5f);
  apply.setOnClickListener(v->{
   SharedPreferences.Editor ed=a.db.prefs.edit();
   ed.putInt("todayTransparency",vals[0]).putInt("quickTransparency",vals[1]);
   ed.putInt("todayInkMode",modes[0]).putInt("quickInkMode",modes[1]);
   AppWidgetManager m=AppWidgetManager.getInstance(a);
   int[] qids=m.getAppWidgetIds(new ComponentName(a,QuickWidget.class));
   int[] tids=m.getAppWidgetIds(new ComponentName(a,TodayWidget.class));
   for(int id:qids){ed.putInt("quickTransparency."+id,vals[1]);ed.putInt("quickInkMode."+id,modes[1]);}
   for(int id:tids){ed.putInt("todayTransparency."+id,vals[0]);ed.putInt("todayInkMode."+id,modes[0]);}
   ed.apply();
   if(qids.length>0)new QuickWidget().onUpdate(a,m,qids);
   if(tids.length>0)TodayWidget.changed(a);
   dlg[0].dismiss();a.say("已更新小组件外观");
  });a.pressable(apply);
  footer.addView(apply,new LinearLayout.LayoutParams(0,-2,1.55f));
  body.addView(footer);

  sv.addView(body);
  root.addView(sv,a.size(-1,-2));
  dlg[0]=a.sheetDialog(root,true);
  dlg[0].show();
 }
 @Override public void onUpdate(Context c,AppWidgetManager manager,int[] ids){
  for(int id:ids)updateOne(c,manager,id);
 }
 @Override public void onDeleted(Context c,int[] ids){
  SharedPreferences.Editor e=c.getSharedPreferences("book",0).edit();
  for(int id:ids){e.remove("quickTransparency."+id);e.remove("quickInkMode."+id);}
  e.apply();
 }
}
