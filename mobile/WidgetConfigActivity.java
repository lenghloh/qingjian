package cn.qingjian.book;
import android.animation.*;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.graphics.drawable.shapes.RoundRectShape;
import android.os.*;
import android.view.*;
import android.view.animation.*;
import android.widget.*;
import java.util.*;

// 桌面长按任意青简小组件 → 「设置」打开的独立外观配置页，带真实壁纸色板实时预览与自适应文字配色
public final class WidgetConfigActivity extends Activity {
 int widgetId=AppWidgetManager.INVALID_APPWIDGET_ID;
 boolean isQuick;
 int transparency;
 int inkMode;
 WidgetTheme.WallInfo wall;
 static final TimeInterpolator EASE=new PathInterpolator(0.2f,0f,0f,1f);
 int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 GradientDrawable box(int col,int rad){GradientDrawable g=new GradientDrawable();g.setColor(col);g.setCornerRadius(dp(rad));return g;}
 GradientDrawable strokeBox(int col,int stroke,float strokeDp,int rad){
  GradientDrawable g=new GradientDrawable();g.setColor(col);g.setCornerRadius(dp(rad));g.setStroke(Math.max(1,dp(strokeDp)),stroke);return g;
 }
 Drawable ripple(Drawable d,int col,int rad){
  col=AppTheme.adaptRipple(col);
  float r=dp(rad);float[] rs={r,r,r,r,r,r,r,r};
  ShapeDrawable mask=new ShapeDrawable(new RoundRectShape(rs,null,null));mask.getPaint().setColor(Color.WHITE);
  return new RippleDrawable(ColorStateList.valueOf(col),d,mask);
 }
 TextView label(String s,int sp,int col,boolean bold){
  TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(col);t.setIncludeFontPadding(false);
  if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL),Typeface.BOLD);
  return t;
 }
 void pressable(View v){
  v.setOnTouchListener((view,ev)->{
   if(!ValueAnimator.areAnimatorsEnabled())return false;
   int a=ev.getActionMasked();
   if(a==MotionEvent.ACTION_DOWN)view.animate().scaleX(0.96f).scaleY(0.96f).setDuration(110).setInterpolator(EASE).start();
   else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)view.animate().scaleX(1f).scaleY(1f).setDuration(160).setInterpolator(EASE).start();
   return false;
  });
 }
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}

 // 使用系统真实壁纸色板绘制柔和预览底纹，直观观察透明度与自动文字配色效果
 final class WallpaperBackdrop extends View {
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  WallpaperBackdrop(){super(WidgetConfigActivity.this);}
  protected void onDraw(Canvas c){
   int w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
   float r=dp(22);
   Path clip=new Path();clip.addRoundRect(new RectF(0,0,w,h),r,r,Path.Direction.CW);
   c.save();c.clipPath(clip);
   int base=wall.representativeBg();
   int c1=WidgetTheme.blendOver(wall.primary,base,0.55f);
   int c2=WidgetTheme.blendOver(wall.secondary,base,0.55f);
   int c3=WidgetTheme.blendOver(wall.tertiary,base,0.45f);
   p.setShader(new LinearGradient(0,0,w,h,new int[]{c1,c2,c3},new float[]{0f,0.52f,1f},Shader.TileMode.CLAMP));
   c.drawRect(0,0,w,h,p);
   int g1=(c2&0x00ffffff)|0x66000000;
   p.setShader(new RadialGradient(w*0.18f,h*0.22f,w*0.45f,g1,c2&0x00ffffff,Shader.TileMode.CLAMP));
   c.drawRect(0,0,w,h,p);
   int g2=(c3&0x00ffffff)|0x55000000;
   p.setShader(new RadialGradient(w*0.86f,h*0.82f,w*0.48f,g2,c3&0x00ffffff,Shader.TileMode.CLAMP));
   c.drawRect(0,0,w,h,p);
   p.setShader(null);
   p.setColor(wall.lightWallpaper?0x1f0d6b5d:0x22ffffff);
   int step=dp(18);
   for(int y=step/2;y<h;y+=step)for(int x=step/2;x<w;x+=step)c.drawCircle(x,y,dp(1.2f),p);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));
   p.setColor(wall.lightWallpaper?0x260d6b5d:0x33ffffff);
   c.drawRoundRect(new RectF(0.5f,0.5f,w-0.5f,h-0.5f),r,r,p);
   p.setStyle(Paint.Style.FILL);
   c.restore();
  }
 }

 @Override protected void onCreate(Bundle b){
  super.onCreate(b);
  AppTheme.apply(this);
  setResult(RESULT_CANCELED);
  widgetId=getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);
  if(widgetId==AppWidgetManager.INVALID_APPWIDGET_ID){finish();return;}
  AppWidgetProviderInfo info=AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId);
  isQuick=info!=null&&info.provider!=null&&QuickWidget.class.getName().equals(info.provider.getClassName());
  transparency=isQuick?QuickWidget.transparency(this,widgetId):TodayWidget.transparency(this,widgetId);
  inkMode=WidgetTheme.inkMode(this,isQuick,widgetId);
  wall=WidgetTheme.readWallpaper(this);
  final String themeId=AppTheme.id(this);

  getWindow().setStatusBarColor(Screen.BG);
  getWindow().setNavigationBarColor(Screen.WHITE);
  getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

  LinearLayout root=col();root.setBackgroundColor(Screen.BG);setContentView(root);
  root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
  root.requestApplyInsets();

  int pad=dp(16);
  LinearLayout head=row();head.setPadding(dp(19),dp(16),pad,dp(12));
  TextView title=label("小组件外观",22,Screen.INK,true);
  head.addView(title,new LinearLayout.LayoutParams(0,-2,1));
  TextView pill=label(isQuick?"记一笔 · 2×1":"今日消费",12,Screen.GREEN,true);
  pill.setPadding(dp(11),dp(5),dp(11),dp(5));pill.setBackground(box(Screen.MINT,99));
  head.addView(pill);
  root.addView(head);

  ScrollView sc=new ScrollView(this);sc.setVerticalScrollBarEnabled(false);
  LinearLayout body=col();body.setPadding(pad,dp(4),pad,pad);

  // 实时壁纸预览区
  FrameLayout stage=new FrameLayout(this);
  stage.addView(new WallpaperBackdrop(),new FrameLayout.LayoutParams(-1,-1));

  // 右上角壁纸识别小标签
  TextView wallTag=label(wall.detected?("当前壁纸偏"+(wall.lightWallpaper?"浅":"深")):"模拟壁纸预览",10,wall.lightWallpaper?0xff12352f:Color.WHITE,true);
  wallTag.setPadding(dp(9),dp(4),dp(9),dp(4));
  wallTag.setBackground(box(wall.lightWallpaper?0xb8ffffff:0x55000000,99));
  FrameLayout.LayoutParams tagLp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.END);
  tagLp.setMargins(0,dp(10),dp(10),0);
  stage.addView(wallTag,tagLp);

  final Runnable[] syncColors={null};
  final View[] bgLayers;
  if(isQuick){
   LinearLayout qWrap=row();qWrap.setPadding(dp(18),dp(34),dp(18),dp(20));
   WidgetTheme.QuickPalette initQ=WidgetTheme.quick(wall,transparency,inkMode,themeId);
   final ImageView bgOut=new ImageView(this);bgOut.setScaleType(ImageView.ScaleType.FIT_XY);bgOut.setImageResource(initQ.outBgRes);
   final ImageView bgIn=new ImageView(this);bgIn.setScaleType(ImageView.ScaleType.FIT_XY);bgIn.setImageResource(initQ.inBgRes);
   FrameLayout outBox=new FrameLayout(this);outBox.addView(bgOut,new FrameLayout.LayoutParams(-1,-1));
   LinearLayout outC=col();outC.setGravity(Gravity.CENTER);
   final ImageView a1=new ImageView(this);a1.setImageResource(R.drawable.arrow_expense);outC.addView(a1,new LinearLayout.LayoutParams(dp(24),dp(24)));
   final TextView t1=label("支出",13,0xffa44520,true);t1.setPadding(0,dp(4),0,0);outC.addView(t1);
   outBox.addView(outC,new FrameLayout.LayoutParams(-1,-1));

   FrameLayout inBox=new FrameLayout(this);inBox.addView(bgIn,new FrameLayout.LayoutParams(-1,-1));
   LinearLayout inC=col();inC.setGravity(Gravity.CENTER);
   final ImageView a2=new ImageView(this);a2.setImageResource(R.drawable.arrow_income);inC.addView(a2,new LinearLayout.LayoutParams(dp(24),dp(24)));
   final TextView t2=label("收入",13,0xff07634f,true);t2.setPadding(0,dp(4),0,0);inC.addView(t2);
   inBox.addView(inC,new FrameLayout.LayoutParams(-1,-1));

   qWrap.addView(outBox,new LinearLayout.LayoutParams(0,dp(72),1));
   qWrap.addView(new View(this),new LinearLayout.LayoutParams(dp(8),1));
   qWrap.addView(inBox,new LinearLayout.LayoutParams(0,dp(72),1));
   FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(210),-2,Gravity.CENTER);
   stage.addView(qWrap,lp);
   bgLayers=new View[]{bgOut,bgIn};
   syncColors[0]=()->{
    WidgetTheme.QuickPalette pal=WidgetTheme.quick(wall,transparency,inkMode,themeId);
    t1.setTextColor(pal.outText);a1.setColorFilter(pal.outIcon);
    t2.setTextColor(pal.inText);a2.setColorFilter(pal.inIcon);
   };
  }else{
   WidgetTheme.TodayPalette initT=WidgetTheme.today(wall,transparency,inkMode,themeId);
   FrameLayout card=new FrameLayout(this);
   final ImageView bg=new ImageView(this);bg.setScaleType(ImageView.ScaleType.FIT_XY);bg.setImageResource(initT.bgRes);
   card.addView(bg,new FrameLayout.LayoutParams(-1,-1));
   LinearLayout inner=col();inner.setPadding(dp(15),dp(12),dp(15),dp(12));
   LinearLayout hLine=row();
   final TextView l1=label("今日净支出",11,0xffd4f5e5,true);
   final TextView l2=label("¥128.50",22,Color.WHITE,true);l2.setFontFeatureSettings("tnum");l2.setPadding(dp(8),0,0,0);
   final TextView l3=label("12/31 · 3笔",10,0xffe2f6ee,false);l3.setPadding(dp(7),dp(3),dp(7),dp(3));l3.setBackground(getDrawable(R.drawable.today_chip));
   hLine.addView(l1);hLine.addView(l2,new LinearLayout.LayoutParams(0,-2,1));hLine.addView(l3);
   inner.addView(hLine);
   inner.addView(new View(this),new LinearLayout.LayoutParams(-1,dp(8)));
   LinearLayout pBar=row();
   TextView seg1=label("餐饮 68%",10,0xff0e2b26,true);seg1.setGravity(Gravity.CENTER);seg1.setBackground(box(TodayWidget.barFillColor(TodayWidget.catColor(this,"餐饮")),8));
   TextView seg2=label("交通 32%",10,0xff0e2b26,true);seg2.setGravity(Gravity.CENTER);seg2.setBackground(box(TodayWidget.barFillColor(TodayWidget.catColor(this,"交通")),8));
   pBar.addView(seg1,new LinearLayout.LayoutParams(0,dp(20),68f));
   pBar.addView(new View(this),new LinearLayout.LayoutParams(dp(3),1));
   pBar.addView(seg2,new LinearLayout.LayoutParams(0,dp(20),32f));
   inner.addView(pBar);
   inner.addView(new View(this),new LinearLayout.LayoutParams(-1,dp(9)));
   final ArrayList<TextView> txTitles=new ArrayList<>(),txAmts=new ArrayList<>();
   String[][] sample={{"小满面馆","−¥58.00"},{"滴滴出行","−¥41.00"},{"瑞幸咖啡","−¥29.50"}};
   for(String[] s:sample){
    LinearLayout rLine=row();rLine.setPadding(0,dp(2.5f),0,dp(2.5f));
    TextView n=label(s[0],12,Color.WHITE,false);
    TextView v=label(s[1],12,Color.WHITE,true);v.setFontFeatureSettings("tnum");
    txTitles.add(n);txAmts.add(v);
    rLine.addView(n,new LinearLayout.LayoutParams(0,-2,1));rLine.addView(v);
    inner.addView(rLine);
   }
   card.addView(inner,new FrameLayout.LayoutParams(-1,-1));
   FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,dp(146),Gravity.CENTER);
   lp.setMargins(dp(16),dp(34),dp(16),dp(16));
   stage.addView(card,lp);
   bgLayers=new View[]{bg};
   syncColors[0]=()->{
    WidgetTheme.TodayPalette pal=WidgetTheme.today(wall,transparency,inkMode,themeId);
    l1.setTextColor(pal.title);l2.setTextColor(pal.total);
    l3.setTextColor(pal.chipText);l3.setBackground(getDrawable(pal.chipBgRes));
    for(TextView tv:txTitles)tv.setTextColor(pal.txTitle);
    for(TextView tv:txAmts)tv.setTextColor(pal.txOut);
   };
  }
  body.addView(stage,new LinearLayout.LayoutParams(-1,dp(isQuick?148:200)));
  body.addView(new View(this),new LinearLayout.LayoutParams(-1,dp(14)));

  // 透明度调节卡片
  LinearLayout card=col();card.setBackground(strokeBox(Screen.WHITE,Screen.LINE,1f,20));
  card.setPadding(dp(16),dp(16),dp(16),dp(16));card.setElevation(dp(1.5f));
  LinearLayout top=row();
  top.addView(label("背景透明度",16,Screen.INK,true),new LinearLayout.LayoutParams(0,-2,1));
  final TextView pct=label(transparency+"%",13,Screen.GREEN,true);pct.setFontFeatureSettings("tnum");
  pct.setPadding(dp(10),dp(4),dp(10),dp(4));pct.setBackground(box(Screen.MINT,99));
  top.addView(pct);card.addView(top);
  card.addView(new View(this),new LinearLayout.LayoutParams(-1,dp(10)));

  final SeekBar slider=new SeekBar(this);slider.setMax(100);slider.setProgress(transparency);slider.setMinimumHeight(dp(44));
  slider.setProgressTintList(ColorStateList.valueOf(Screen.GREEN));
  slider.setThumbTintList(ColorStateList.valueOf(Screen.GREEN));

  final TextView[] modeBtns=new TextView[3];
  final TextView inkHint=label("",12,Screen.MUTED,false);
  inkHint.setLineSpacing(dp(3),1f);

  final Runnable syncPreview=()->{
   pct.setText(transparency+"%");
   int a=QuickWidget.alpha(transparency);
   for(View bgv:bgLayers)if(bgv instanceof ImageView)((ImageView)bgv).setImageAlpha(a);
   syncColors[0].run();
   for(int i=0;i<3;i++){
    if(modeBtns[i]==null)continue;
    boolean on=inkMode==i;
    modeBtns[i].setTextColor(on?Screen.WHITE:Screen.SUB);
    modeBtns[i].setBackground(on?ripple(box(Screen.GREEN,99),0x30ffffff,99):ripple(box(Screen.SUBTLE,99),0x180d6b5d,99));
   }
   if(inkMode==WidgetTheme.MODE_AUTO){
    boolean dark=isQuick?WidgetTheme.quick(wall,transparency,inkMode,themeId).outDark:WidgetTheme.today(wall,transparency,inkMode,themeId).darkInk;
    inkHint.setText("当前自动匹配为"+(dark?"深色文字":"浅色文字")+"（结合壁纸明暗与透明度实时计算）。若壁纸局部反色，可手动固定。");
   }else if(inkMode==WidgetTheme.MODE_LIGHT){
    inkHint.setText("已固定为浅色文字，适合摆放在深色壁纸或暗色区域。");
   }else{
    inkHint.setText("已固定为深色文字，适合摆放在浅色壁纸或高透明状态。");
   }
  };
  slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar s,int p,boolean u){transparency=p;syncPreview.run();}
   public void onStartTrackingTouch(SeekBar s){}
   public void onStopTrackingTouch(SeekBar s){}
  });
  card.addView(slider);
  card.addView(new View(this),new LinearLayout.LayoutParams(-1,dp(10)));

  LinearLayout presets=row();
  String[] names={"不透","25%","50%","75%","全透"};
  int[] vals={0,25,50,75,100};
  for(int i=0;i<vals.length;i++){
   if(i>0)presets.addView(new View(this),new LinearLayout.LayoutParams(dp(6),1));
   final int target=vals[i];
   TextView ch=label(names[i],12,Screen.SUB,true);ch.setGravity(Gravity.CENTER);ch.setPadding(0,dp(8),0,dp(8));
   ch.setBackground(ripple(box(Screen.SUBTLE,99),0x180d6b5d,99));
   ch.setOnClickListener(v->slider.setProgress(target));pressable(ch);
   presets.addView(ch,new LinearLayout.LayoutParams(0,-2,1));
  }
  card.addView(presets);
  body.addView(card);
  body.addView(new View(this),new LinearLayout.LayoutParams(-1,dp(12)));

  // 文字颜色自适应卡片
  LinearLayout inkCard=col();inkCard.setBackground(strokeBox(Screen.WHITE,Screen.LINE,1f,20));
  inkCard.setPadding(dp(16),dp(15),dp(16),dp(15));inkCard.setElevation(dp(1.5f));
  inkCard.addView(label("文字与图标颜色",16,Screen.INK,true));
  inkCard.addView(new View(this),new LinearLayout.LayoutParams(-1,dp(10)));
  LinearLayout mRow=row();
  String[] mLabels={"自动随壁纸","浅色文字","深色文字"};
  for(int i=0;i<3;i++){
   if(i>0)mRow.addView(new View(this),new LinearLayout.LayoutParams(dp(8),1));
   final int mv=i;
   TextView mb=label(mLabels[i],13,Screen.SUB,true);mb.setGravity(Gravity.CENTER);mb.setPadding(0,dp(10),0,dp(10));
   mb.setOnClickListener(v->{inkMode=mv;syncPreview.run();});pressable(mb);
   modeBtns[i]=mb;
   mRow.addView(mb,new LinearLayout.LayoutParams(0,-2,1));
  }
  inkCard.addView(mRow);
  inkCard.addView(new View(this),new LinearLayout.LayoutParams(-1,dp(10)));
  inkCard.addView(inkHint);
  body.addView(inkCard);

  syncPreview.run();

  sc.addView(body);
  root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));

  // 底部操作栏
  View div=new View(this);div.setBackgroundColor(Screen.LINE);root.addView(div,new LinearLayout.LayoutParams(-1,Math.max(1,dp(1))));
  LinearLayout bar=row();bar.setPadding(dp(12),dp(10),dp(12),dp(10));bar.setBackgroundColor(Screen.WHITE);bar.setElevation(dp(4));
  TextView cancel=label("取消",15,Screen.SUB,true);cancel.setGravity(Gravity.CENTER);cancel.setMinHeight(dp(50));
  cancel.setBackground(ripple(box(Screen.SUBTLE,14),0x180d6b5d,14));
  cancel.setOnClickListener(v->finish());pressable(cancel);
  bar.addView(cancel,new LinearLayout.LayoutParams(0,-2,0.85f));
  bar.addView(new View(this),new LinearLayout.LayoutParams(dp(10),1));

  TextView save=label("应用外观",15,Screen.WHITE,true);save.setGravity(Gravity.CENTER);save.setMinHeight(dp(50));
  save.setBackground(ripple(box(Screen.GREEN,14),0x30ffffff,14));save.setElevation(dp(2));
  save.setOnClickListener(v->applyAndFinish());pressable(save);
  bar.addView(save,new LinearLayout.LayoutParams(0,-2,1.65f));
  root.addView(bar,new LinearLayout.LayoutParams(-1,-2));
 }

 void applyAndFinish(){
  SharedPreferences prefs=getSharedPreferences("book",0);
  AppWidgetManager m=AppWidgetManager.getInstance(this);
  if(isQuick){
   prefs.edit().putInt("quickTransparency."+widgetId,transparency).putInt("quickInkMode."+widgetId,inkMode).apply();
   QuickWidget.updateOne(this,m,widgetId);
  }else{
   prefs.edit().putInt("todayTransparency."+widgetId,transparency).putInt("todayInkMode."+widgetId,inkMode).apply();
   final int id=widgetId;
   final Bundle opts=m.getAppWidgetOptions(id);
   new Thread(()->TodayWidget.refresh(getApplicationContext(),id,opts),"widget-cfg").start();
  }
  setResult(RESULT_OK,new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,widgetId));
  finish();
 }
}
