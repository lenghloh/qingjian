package cn.qingjian.book;
import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;

public final class QuickWidget extends AppWidgetProvider {
 static final String OUT="cn.qingjian.book.EXPENSE", IN="cn.qingjian.book.INCOME";
 static PendingIntent shortcut(Context c,boolean income){
  Intent i=new Intent(c,Main.class).setAction(income?IN:OUT)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  return PendingIntent.getActivity(c,income?402:401,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 static int alpha(int t){return Math.round(255*(100-Math.min(100,Math.max(0,t)))/100f);}
 static void settings(Main a){
  android.widget.LinearLayout body=a.layout(false);
  body.setPadding(a.dp(22),a.dp(16),a.dp(22),0);
  android.widget.TextView label=a.label("",15,Screen.INK,true);
  body.addView(label);
  android.widget.SeekBar slider=new android.widget.SeekBar(a);
  slider.setMax(100);
  int old=a.db.prefs.getInt("quickTransparency",0);
  slider.setProgress(old);
  slider.setMinimumHeight(a.dp(48));body.addView(slider);
  body.addView(a.label("仅调整 2×1 记一笔的底色，文字和箭头保持清晰。",14,Screen.SUB,false));
  label.setText("背景透明度  "+old+"%");
  slider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(android.widget.SeekBar s,int t,boolean user){label.setText("背景透明度  "+t+"%");}
   public void onStartTrackingTouch(android.widget.SeekBar s){}
   public void onStopTrackingTouch(android.widget.SeekBar s){}
  });
  new android.app.AlertDialog.Builder(a).setTitle("桌面小组件").setView(body).setNegativeButton("取消",null)
   .setPositiveButton("应用",(d,i)->{
    a.db.prefs.edit().putInt("quickTransparency",slider.getProgress()).apply();
    AppWidgetManager m=AppWidgetManager.getInstance(a);
    new QuickWidget().onUpdate(a,m,m.getAppWidgetIds(new ComponentName(a,QuickWidget.class)));
   }).show();
 }
 @Override public void onUpdate(Context c,AppWidgetManager manager,int[] ids){
  RemoteViews views=new RemoteViews(c.getPackageName(),R.layout.quick_entry);
  int alpha=alpha(c.getSharedPreferences("book",0).getInt("quickTransparency",0));
  views.setInt(R.id.expense_bg,"setImageAlpha",alpha);
  views.setInt(R.id.income_bg,"setImageAlpha",alpha);
  views.setOnClickPendingIntent(R.id.expense,shortcut(c,false));
  views.setOnClickPendingIntent(R.id.income,shortcut(c,true));
  manager.updateAppWidget(ids,views);
 }
}
