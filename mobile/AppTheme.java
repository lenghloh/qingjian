package cn.qingjian.book;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

// 应用与桌面小组件主题系统：所有配色均经 WCAG AA 对比度校验
final class AppTheme {
 static final String PREF="appTheme";
 static final String QINGJIAN="qingjian", CYRENE="cyrene";

 static final class Spec {
  final String id,name,desc;
  final int ink,sub,muted,accent,accentDark,soft,softDeep,highlight,todaySpend;
  final int bg,subtle,line,spent,spentText,spentBg;
  final int heroStart,heroMid,heroEnd,heroShade,heroSub;
  final int[] palette,swatches;
  Spec(String id,String name,String desc,
       int ink,int sub,int muted,int accent,int accentDark,int soft,int softDeep,int highlight,int todaySpend,
       int bg,int subtle,int line,int spent,int spentText,int spentBg,
       int heroStart,int heroMid,int heroEnd,int heroShade,int heroSub,
       int[] palette,int[] swatches){
   this.id=id;this.name=name;this.desc=desc;
   this.ink=ink;this.sub=sub;this.muted=muted;this.accent=accent;this.accentDark=accentDark;
   this.soft=soft;this.softDeep=softDeep;this.highlight=highlight;this.todaySpend=todaySpend;
   this.bg=bg;this.subtle=subtle;this.line=line;this.spent=spent;this.spentText=spentText;this.spentBg=spentBg;
   this.heroStart=heroStart;this.heroMid=heroMid;this.heroEnd=heroEnd;this.heroShade=heroShade;this.heroSub=heroSub;
   this.palette=palette;this.swatches=swatches;
  }
 }

 static final Spec SPEC_QINGJIAN=new Spec(
  QINGJIAN,"青简青玉","青松玉色 · 清爽克制（默认）",
  0xff122b27,0xff4b635e,0xff566e69,0xff0d6b5d,0xff0a594d,0xffe4f4ee,0xffd0ebe1,0xffd4fba8,0xffffc18a,
  0xfff4f7f5,0xffedf3f0,0xffe1ebe6,0xffc85d2c,0xff9a4018,0xfffdf1ea,
  0xff0a463e,0xff0d5b4f,0xff126c5d,0x30012f29,0xffe0f3ec,
  new int[]{0xff0f8a76,0xff4c6ec9,0xffdf7a3b,0xffc95b84,0xff8162c4,0xff2f8db3,0xff799e44,0xffc9952b},
  new int[]{0xff0d6b5d,0xff126c5d,0xffd4fba8,0xfff4f7f5}
 );

 // 昔涟（Cyrene · 崩坏：星穹铁道）：柔粉樱纱 × 薰衣草星紫 × 冰晶星蓝 × 珍珠白
 static final Spec SPEC_CYRENE=new Spec(
  CYRENE,"昔涟","樱粉星紫 · 冰晶记忆流光",
  0xff261b36,0xff56456b,0xff66537c,0xff7e4998,0xff62357a,0xfff6e9f5,0xffead2ea,0xffd6f2ff,0xffffead8,
  0xfffaf6fb,0xfff3ecf5,0xffe8dceb,0xffc85a42,0xffa33a28,0xfffff0ec,
  0xff4a2c66,0xff6e4188,0xff8c4b86,0x3029123f,0xfff4e4f7,
  new int[]{0xff9556a8,0xff568bd4,0xffd6688d,0xff7466c7,0xff4ca3b8,0xffc9785f,0xff8d7ac4,0xffd48e48},
  new int[]{0xff7e4998,0xffc87ab3,0xffd6f2ff,0xfffaf6fb}
 );

 static final Spec[] ALL={SPEC_QINGJIAN,SPEC_CYRENE};
 static Spec current=SPEC_QINGJIAN;

 static String id(Context c){
  try{
   String v=c.getSharedPreferences("book",0).getString(PREF,QINGJIAN);
   return CYRENE.equals(v)?CYRENE:QINGJIAN;
  }catch(Exception e){return QINGJIAN;}
 }

 static boolean isCyrene(Context c){return CYRENE.equals(id(c));}

 static Spec spec(Context c){return isCyrene(c)?SPEC_CYRENE:SPEC_QINGJIAN;}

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

 static void set(Context c,String themeId){
  String clean=CYRENE.equals(themeId)?CYRENE:QINGJIAN;
  c.getSharedPreferences("book",0).edit().putString(PREF,clean).apply();
  apply(c);
 }

 static void picker(BookActivity a){
  final Dialog[] dlg=new Dialog[1];
  String activeId=id(a);
  LinearLayout root=a.layout(false);
  root.addView(a.sheetHeader("tag","主题配色","同步应用至整机界面与桌面小组件",v->dlg[0].dismiss()));

  LinearLayout body=a.layout(false);body.setPadding(a.dp(16),a.dp(2),a.dp(16),a.dp(16));
  for(int i=0;i<ALL.length;i++){
   final Spec sp=ALL[i];
   boolean on=sp.id.equals(activeId);
   LinearLayout card=a.layout(false);
   card.setPadding(a.dp(14),a.dp(14),a.dp(14),a.dp(14));
   card.setBackground(on?a.strokeBox(Screen.WHITE,sp.accent,1.8f,20):a.pressCardBg(20));
   a.elevate(card,on?2.5f:1f);

   // 迷你主卡片渐变预览条
   GradientDrawable heroPreview=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
     new int[]{sp.heroStart,sp.heroMid,sp.heroEnd});
   heroPreview.setCornerRadius(a.dp(14));
   LinearLayout strip=a.layout(true);
   strip.setBackground(heroPreview);
   strip.setPadding(a.dp(14),a.dp(11),a.dp(14),a.dp(11));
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
   a.space(card,11);

   // 名称 + 配色圆点 + 当前状态胶囊
   LinearLayout info=a.layout(true);
   LinearLayout txts=a.layout(false);
   txts.addView(a.label(sp.name,16,Screen.INK,true));
   a.space(txts,3);
   txts.addView(a.label(sp.desc,12,Screen.MUTED,false));
   a.fill(info,txts);

   // 4 个主色圆点
   LinearLayout dots=a.layout(true);
   for(int j=0;j<sp.swatches.length;j++){
    if(j>0)a.space(dots,4);
    View dot=new View(a);
    dot.setBackground(a.strokeBox(sp.swatches[j],0x26000000,0.75f,99));
    dots.addView(dot,a.size(a.dp(14),a.dp(14)));
   }
   info.addView(dots);
   a.space(info,10);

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
     a.say("已切换为「"+sp.name+"」主题");
    }else dlg[0].dismiss();
   });
   a.pressable(card);
   body.addView(card,a.size(-1,-2));
   if(i<ALL.length-1)a.space(body,12);
  }
  root.addView(body);
  dlg[0]=a.sheetDialog(root,true);
  dlg[0].show();
 }
}
