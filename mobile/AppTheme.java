package cn.qingjian.book;

import android.app.Dialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

// 应用、桌面图标与小组件主题系统：全部配色均经 WCAG AA 对比度校验
final class AppTheme {
 static final String PREF="appTheme";
 static final String QINGJIAN="qingjian", CYRENE="cyrene", CASTORICE="castorice";

 static final class Spec {
  final String id,name,desc,alias;
  final int ink,sub,muted,accent,accentDark,soft,softDeep,highlight,todaySpend;
  final int bg,subtle,line,spent,spentText,spentBg;
  final int heroStart,heroMid,heroEnd,heroShade,heroSub;
  final int iconBg,iconBars;
  final int[] palette,swatches;
  Spec(String id,String name,String desc,String alias,
       int ink,int sub,int muted,int accent,int accentDark,int soft,int softDeep,int highlight,int todaySpend,
       int bg,int subtle,int line,int spent,int spentText,int spentBg,
       int heroStart,int heroMid,int heroEnd,int heroShade,int heroSub,
       int iconBg,int iconBars,
       int[] palette,int[] swatches){
   this.id=id;this.name=name;this.desc=desc;this.alias=alias;
   this.ink=ink;this.sub=sub;this.muted=muted;this.accent=accent;this.accentDark=accentDark;
   this.soft=soft;this.softDeep=softDeep;this.highlight=highlight;this.todaySpend=todaySpend;
   this.bg=bg;this.subtle=subtle;this.line=line;this.spent=spent;this.spentText=spentText;this.spentBg=spentBg;
   this.heroStart=heroStart;this.heroMid=heroMid;this.heroEnd=heroEnd;this.heroShade=heroShade;this.heroSub=heroSub;
   this.iconBg=iconBg;this.iconBars=iconBars;
   this.palette=palette;this.swatches=swatches;
  }
 }

 static final Spec SPEC_QINGJIAN=new Spec(
  QINGJIAN,"青简青玉","青松玉色 · 清爽克制（默认）",".LauncherQingjian",
  0xff122b27,0xff4b635e,0xff566e69,0xff0d6b5d,0xff0a594d,0xffe4f4ee,0xffd0ebe1,0xffd4fba8,0xffffc18a,
  0xfff4f7f5,0xffedf3f0,0xffe1ebe6,0xffc85d2c,0xff9a4018,0xfffdf1ea,
  0xff0a463e,0xff0d5b4f,0xff126c5d,0x30012f29,0xffe0f3ec,
  0xff14594c,0xffd4ffa5,
  new int[]{0xff0f8a76,0xff4c6ec9,0xffdf7a3b,0xffc95b84,0xff8162c4,0xff2f8db3,0xff799e44,0xffc9952b},
  new int[]{0xff0d6b5d,0xff126c5d,0xffd4fba8,0xfff4f7f5}
 );

 // 昔涟（Cyrene · 崩坏：星穹铁道）：樱花嫩粉 × 蔷薇蜜桃 × 樱雪白 × 冰晶天蓝
 static final Spec SPEC_CYRENE=new Spec(
  CYRENE,"昔涟","樱花嫩粉 · 冰晶记忆流光",".LauncherCyrene",
  0xff3a1d2d,0xff6e465b,0xff7f566b,0xffb83a70,0xff932a58,0xffffedf5,0xffffd7e8,0xffe3f7ff,0xfffff5d6,
  0xfffff7fb,0xfffdeff5,0xfff6dce8,0xffc85a32,0xffa64317,0xfffff1e6,
  0xff9e2f62,0xffb83e74,0xffc44a81,0x306b153c,0xffffeaf3,
  0xffd85a8e,0xffffe6f2,
  new int[]{0xffd45d8f,0xff5da3e0,0xffe58462,0xffa772cf,0xff58b4c4,0xffdf76a2,0xff7b95d9,0xffe3a154},
  new int[]{0xffd85a8e,0xffffb7d5,0xffe3f7ff,0xfffff7fb}
 );

 // 遐蝶（Castorice · 崩坏：星穹铁道）：淡紫银发 × 冥河鸢尾紫 × 霜雪纯白 × 柔粉蝶瞳
 static final Spec SPEC_CASTORICE=new Spec(
  CASTORICE,"遐蝶","淡紫霜雪 · 冥河紫蝶清冷",".LauncherCastorice",
  0xff211b33,0xff524a6b,0xff635a7e,0xff664d9e,0xff4c377e,0xffeee9fa,0xffdfd6f5,0xffead8ff,0xffffd6ec,
  0xfff6f4fa,0xffefecf7,0xffe4dff2,0xffc44d47,0xffa13b34,0xfffdf0ef,
  0xff2e214f,0xff4a3678,0xff684e9e,0x30180f33,0xffede7fa,
  0xff553d8b,0xffead8ff,
  new int[]{0xff7459b0,0xff5e87c7,0xffb86a9c,0xff8e75c9,0xff5999ad,0xffc2726b,0xff6e70b8,0xffb59259},
  new int[]{0xff553d8b,0xff9e87d4,0xffead8ff,0xfff6f4fa}
 );

 static final Spec[] ALL={SPEC_QINGJIAN,SPEC_CYRENE,SPEC_CASTORICE};
 static Spec current=SPEC_QINGJIAN;

 static String id(Context c){
  try{
   String v=c.getSharedPreferences("book",0).getString(PREF,QINGJIAN);
   if(CYRENE.equals(v))return CYRENE;
   if(CASTORICE.equals(v))return CASTORICE;
   return QINGJIAN;
  }catch(Exception e){return QINGJIAN;}
 }

 static boolean isDefault(Context c){return QINGJIAN.equals(id(c));}

 static Spec spec(Context c){
  String v=id(c);
  if(CYRENE.equals(v))return SPEC_CYRENE;
  if(CASTORICE.equals(v))return SPEC_CASTORICE;
  return SPEC_QINGJIAN;
 }

 static String labelOf(Context c){return spec(c).name;}

 static void apply(Context c){
  Spec s=spec(c);
  current=s;
  Screen.INK=s.ink;
  Screen.SUB=s.sub;
  Screen.MUTED=s.muted;
  Screen.GREEN=s.accent;
  Screen.GREEN_DARK=s.accentDark;
  Screen.MINT=s.soft;
  Screen.MINT_DEEP=s.softDeep;
  Screen.LIME=s.highlight;
  Screen.TODAY_SPEND=s.todaySpend;
  Screen.BG=s.bg;
  Screen.SUBTLE=s.subtle;
  Screen.LINE=s.line;
  Screen.SPENT=s.spent;
  Screen.SPENT_TEXT=s.spentText;
  Screen.SPENT_BG=s.spentBg;
  Screen.HERO_START=s.heroStart;
  Screen.HERO_MID=s.heroMid;
  Screen.HERO_END=s.heroEnd;
  Screen.HERO_SHADE=s.heroShade;
  Screen.HERO_SUB=s.heroSub;
  Screen.PALETTE=s.palette;
 }

 static int adaptRipple(int rippleColor){
  if((rippleColor&0x00ffffff)==0x000d6b5d)return (rippleColor&0xff000000)|(Screen.GREEN&0x00ffffff);
  return rippleColor;
 }

 static double channelLuminance(int v){
  double s=v/255.0;
  return s<=0.03928?s/12.92:Math.pow((s+0.055)/1.055,2.4);
 }

 static double luminance(int color){
  return 0.2126*channelLuminance((color>>16)&255)
    +0.7152*channelLuminance((color>>8)&255)
    +0.0722*channelLuminance(color&255);
 }

 static double contrast(int fg,int bg){
  double l1=luminance(fg),l2=luminance(bg);
  return (Math.max(l1,l2)+0.05)/(Math.min(l1,l2)+0.05);
 }

 static int tagBg(int catColor){
  return Icons.blend(catColor,current.bg,0.84f);
 }

 static int tagText(int catColor,int bg){
  int anchor=current.ink;
  for(int step=16;step<=100;step+=2){
   int candidate=Icons.blend(catColor,anchor,step/100f);
   if(contrast(candidate,bg)>=4.7)return candidate;
  }
  return contrast(anchor,bg)>=4.5?anchor:0xff000000;
 }

 static void set(Context c,String themeId){
  String clean=CYRENE.equals(themeId)?CYRENE:CASTORICE.equals(themeId)?CASTORICE:QINGJIAN;
  c.getSharedPreferences("book",0).edit().putString(PREF,clean).apply();
  apply(c);
 }

 // 通过 activity-alias 同步切换桌面应用图标（先启用目标别名，再停用其余别名，不杀进程）
 static void syncLauncherIcon(Context c){
  try{
   PackageManager pm=c.getPackageManager();
   String pkg=c.getPackageName();
   Spec target=spec(c);
   ComponentName targetCn=new ComponentName(pkg,pkg+target.alias);
   if(pm.getComponentEnabledSetting(targetCn)!=PackageManager.COMPONENT_ENABLED_STATE_ENABLED){
    pm.setComponentEnabledSetting(targetCn,PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP);
   }
   for(Spec sp:ALL){
    if(sp==target)continue;
    ComponentName cn=new ComponentName(pkg,pkg+sp.alias);
    if(pm.getComponentEnabledSetting(cn)!=PackageManager.COMPONENT_ENABLED_STATE_DISABLED){
     pm.setComponentEnabledSetting(cn,PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP);
    }
   }
  }catch(Throwable ignored){}
 }

 // 自绘对应主题的桌面图标预览徽章（与 icon*.xml 保持完全一致的几何与配色）
 static final class IconPreview extends View {
  final int bg,bars;
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  final Path check=new Path();
  IconPreview(Context c,int bg,int bars){super(c);this.bg=bg;this.bars=bars;}
  protected void onDraw(Canvas c){
   float s=Math.min(getWidth(),getHeight());if(s<=0)return;
   float r=s*0.26f;
   p.setStyle(Paint.Style.FILL);p.setColor(bg);
   c.drawRoundRect(new RectF(0,0,s,s),r,r,p);
   float k=s/72f;
   p.setColor(bars);
   c.drawRect(18*k,18*k,54*k,25*k,p);
   c.drawRect(18*k,33*k,39*k,40*k,p);
   c.drawRect(18*k,48*k,33*k,55*k,p);
   p.setStyle(Paint.Style.STROKE);p.setColor(Color.WHITE);
   p.setStrokeWidth(5*k);p.setStrokeCap(Paint.Cap.SQUARE);p.setStrokeJoin(Paint.Join.MITER);
   check.rewind();check.moveTo(39*k,46*k);check.lineTo(45*k,52*k);check.lineTo(57*k,37*k);
   c.drawPath(check,p);
  }
 }

 static void picker(BookActivity a){
  final Dialog[] dlg=new Dialog[1];
  String activeId=id(a);
  LinearLayout root=a.layout(false);
  root.addView(a.sheetHeader("tag","主题配色",a.themedLauncher()?"同步切换界面、桌面图标与小组件配色":"切换界面配色",v->dlg[0].dismiss()));

  ScrollView sv=new ScrollView(a);sv.setVerticalScrollBarEnabled(false);
  LinearLayout body=a.layout(false);body.setPadding(a.dp(16),a.dp(2),a.dp(16),a.dp(16));
  for(int i=0;i<ALL.length;i++){
   final Spec sp=ALL[i];
   boolean on=sp.id.equals(activeId);
   LinearLayout card=a.layout(false);
   card.setPadding(a.dp(14),a.dp(13),a.dp(14),a.dp(13));
   card.setBackground(on?a.strokeBox(Screen.WHITE,sp.accent,1.8f,20):a.pressCardBg(20));
   a.elevate(card,on?2.5f:1f);

   // 迷你主卡片渐变预览条
   GradientDrawable heroPreview=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
     new int[]{sp.heroStart,sp.heroMid,sp.heroEnd});
   heroPreview.setCornerRadius(a.dp(14));
   LinearLayout strip=a.layout(true);
   strip.setBackground(heroPreview);
   strip.setPadding(a.dp(14),a.dp(10),a.dp(14),a.dp(10));
   LinearLayout left=a.layout(false);
   left.addView(a.label("本月总支出",10,sp.heroSub,false));
   a.space(left,3);
   left.addView(a.num(a.label("¥1,280.00",17,Color.WHITE,true)));
   a.fill(strip,left);
   TextView hi=a.num(a.label("结余 +¥2,420",11,sp.highlight,true));
   hi.setPadding(a.dp(9),a.dp(4),a.dp(9),a.dp(4));
   hi.setBackground(a.box(0x22ffffff,99));
   strip.addView(hi);
   card.addView(strip,a.size(-1,-2));
   a.space(card,10);

   // 桌面图标预览 + 名称 + 配色圆点 + 状态胶囊
   LinearLayout info=a.layout(true);
   info.addView(new IconPreview(a,sp.iconBg,sp.iconBars),a.size(a.dp(34),a.dp(34)));
   a.space(info,10);
   a.fill(info,a.label(sp.name,16,Screen.INK,true));

   LinearLayout dots=a.layout(true);
   for(int j=0;j<sp.swatches.length;j++){
    if(j>0)a.space(dots,3);
    View dot=new View(a);
    dot.setBackground(a.strokeBox(sp.swatches[j],0x26000000,0.75f,99));
    dots.addView(dot,a.size(a.dp(12),a.dp(12)));
   }
   info.addView(dots);
   a.space(info,8);

   TextView badge=a.label(on?"使用中":"切换",11,on?Color.WHITE:sp.accent,true);
   badge.setPadding(a.dp(10),a.dp(4),a.dp(10),a.dp(4));
   badge.setBackground(a.box(on?sp.accent:sp.soft,99));
   info.addView(badge);
   card.addView(info);

   card.setOnClickListener(v->{
    if(!sp.id.equals(id(a))){
     set(a,sp.id);
     a.onThemeChanged();
     dlg[0].dismiss();
     a.draw();
     a.say("已切换为「"+sp.name+"」主题"+(a.themedLauncher()?"，桌面图标将在返回主屏后刷新":""));
    }else dlg[0].dismiss();
   });
   a.pressable(card);
   body.addView(card,a.size(-1,-2));
   if(i<ALL.length-1)a.space(body,10);
  }
  sv.addView(body);
  root.addView(sv,a.size(-1,-2));
  dlg[0]=a.sheetDialog(root,true);
  dlg[0].show();
 }
}
