package cn.qingjian.book;

import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;

// 零权限读取系统壁纸色板，结合当前主题、小组件底色与透明度按 WCAG 对比度自动匹配浅色/深色文字方案
final class WidgetTheme {
 static final int MODE_AUTO=0, MODE_LIGHT=1, MODE_DARK=2;
 static final int TODAY_CARD_BASE=0xff0e5d51;
 static final int TODAY_CARD_CYRENE=0xffb83e74;
 static final int TODAY_CARD_CASTORICE=0xff4a3678;
 static final int QUICK_OUT_BASE=0xfffff0e6;
 static final int QUICK_IN_BASE=0xffdbf5eb;
 static final int QUICK_OUT_CYRENE=0xffffe8f2;
 static final int QUICK_IN_CYRENE=0xffe8f5ff;
 static final int QUICK_OUT_CASTORICE=0xfff9eaf2;
 static final int QUICK_IN_CASTORICE=0xffeee9fa;
 static final int DARK_INK=0xff0f2623;

 static final class WallInfo {
  final int primary, secondary, tertiary;
  final boolean lightWallpaper;
  final boolean detected;
  WallInfo(int primary,int secondary,int tertiary,boolean lightWallpaper,boolean detected){
   this.primary=primary;this.secondary=secondary;this.tertiary=tertiary;
   this.lightWallpaper=lightWallpaper;this.detected=detected;
  }
  int representativeBg(){
   int avg=blendOver(primary,secondary,0.72f);
   double lum=relLum(avg);
   if(lightWallpaper&&lum<0.58)return blendOver(Color.WHITE,avg,0.68f);
   if(!lightWallpaper&&lum>0.36)return blendOver(0xff141c24,avg,0.65f);
   return avg;
  }
 }

 static final class TodayPalette {
  final boolean darkInk;
  final String themeId;
  final int bgRes;
  final int title,total,chipText,chipBgRes,sub,section,count,txTitle,txMeta,txOut,txIn,empty,divider;
  final int trackBg,trackStroke,trackHint,ringTrack,ringPct,ringLbl,ringSingle,ringCheck;
  TodayPalette(boolean darkInk,String themeId){
   this.darkInk=darkInk;this.themeId=themeId;
   boolean cyrene=AppTheme.CYRENE.equals(themeId);
   boolean castorice=AppTheme.CASTORICE.equals(themeId);
   bgRes=cyrene?R.drawable.today_bg_cyrene:castorice?R.drawable.today_bg_castorice:R.drawable.today_bg;
   if(cyrene&&darkInk){
    title=0xff9e2f62; total=0xff3a1d2d; chipText=0xff9e2f62; chipBgRes=R.drawable.today_chip_cyrene_dark;
    sub=0xffb83a70; section=0xff6a354e; count=0xff7f5067;
    txTitle=0xff3a1d2d; txMeta=0xff73495f; txOut=0xff3a1d2d; txIn=0xffb83a70;
    empty=0xff73495f; divider=0x28b83a70;
    trackBg=0x1ab83a70; trackStroke=0x2ab83a70; trackHint=0xff6e3b54;
    ringTrack=0x24b83a70; ringPct=0xff9e2f62; ringLbl=0xff6e3b54; ringSingle=0xff3a1d2d; ringCheck=0xffb83a70;
   }else if(cyrene){
    title=0xffffe3f0; total=Color.WHITE; chipText=0xffffedf6; chipBgRes=R.drawable.today_chip;
    sub=0xffe3f7ff; section=0xffffdce9; count=0xffffcde1;
    txTitle=Color.WHITE; txMeta=0xffffd6e7; txOut=Color.WHITE; txIn=0xffe3f7ff;
    empty=0xffffdce9; divider=0x2effffff;
    trackBg=0x22ffffff; trackStroke=0x2effffff; trackHint=0xffffe6f1;
    ringTrack=0x2effffff; ringPct=0xffe3f7ff; ringLbl=0xffffe3f0; ringSingle=Color.WHITE; ringCheck=0xffe3f7ff;
   }else if(castorice&&darkInk){
    title=0xff4c377e; total=0xff211b33; chipText=0xff4c377e; chipBgRes=R.drawable.today_chip_castorice_dark;
    sub=0xff664d9e; section=0xff3f3361; count=0xff5c507a;
    txTitle=0xff211b33; txMeta=0xff574d73; txOut=0xff211b33; txIn=0xff664d9e;
    empty=0xff574d73; divider=0x28664d9e;
    trackBg=0x1a664d9e; trackStroke=0x2a664d9e; trackHint=0xff483b6b;
    ringTrack=0x24664d9e; ringPct=0xff4c377e; ringLbl=0xff483b6b; ringSingle=0xff211b33; ringCheck=0xff664d9e;
   }else if(castorice){
    title=0xffece4fc; total=Color.WHITE; chipText=0xfff2ecff; chipBgRes=R.drawable.today_chip;
    sub=0xffead8ff; section=0xffe2d6f8; count=0xffcdc0eb;
    txTitle=Color.WHITE; txMeta=0xffd6caf0; txOut=Color.WHITE; txIn=0xffead8ff;
    empty=0xffe2d6f8; divider=0x28ffffff;
    trackBg=0x1effffff; trackStroke=0x28ffffff; trackHint=0xffe2d6f8;
    ringTrack=0x28ffffff; ringPct=0xffead8ff; ringLbl=0xffece4fc; ringSingle=Color.WHITE; ringCheck=0xffead8ff;
   }else if(darkInk){
    title=0xff0b5549; total=0xff0f2623; chipText=0xff0b5549; chipBgRes=R.drawable.today_chip_dark;
    sub=0xff0a6153; section=0xff1f4741; count=0xff3a5e58;
    txTitle=0xff102623; txMeta=0xff3c5c56; txOut=0xff102623; txIn=0xff0b6b5b;
    empty=0xff385752; divider=0x280d6b5d;
    trackBg=0x1a0d6b5d; trackStroke=0x2a0d6b5d; trackHint=0xff2d534d;
    ringTrack=0x240d6b5d; ringPct=0xff0b6153; ringLbl=0xff2f514b; ringSingle=0xff0f2623; ringCheck=0xff0d6b5d;
   }else{
    title=0xffd4f5e5; total=Color.WHITE; chipText=0xffe2f6ee; chipBgRes=R.drawable.today_chip;
    sub=0xffd4fba8; section=0xffbfe6da; count=0xffa7d6c8;
    txTitle=Color.WHITE; txMeta=0xffb4ddd0; txOut=Color.WHITE; txIn=0xffd4fba8;
    empty=0xffc8ede0; divider=0x28ffffff;
    trackBg=0x1effffff; trackStroke=0x28ffffff; trackHint=0xffbfe6da;
    ringTrack=0x28ffffff; ringPct=0xffd4fba8; ringLbl=0xffd4f5e5; ringSingle=Color.WHITE; ringCheck=0xff9cf2d2;
   }
  }
 }

 static final class QuickPalette {
  final boolean outDark,inDark;
  final String themeId;
  final int outBgRes,inBgRes;
  final int outText,outIcon,inText,inIcon;
  QuickPalette(boolean outDark,boolean inDark,String themeId){
   this.outDark=outDark; this.inDark=inDark; this.themeId=themeId;
   boolean cyrene=AppTheme.CYRENE.equals(themeId);
   boolean castorice=AppTheme.CASTORICE.equals(themeId);
   outBgRes=cyrene?R.drawable.quick_expense_cyrene:castorice?R.drawable.quick_expense_castorice:R.drawable.quick_expense;
   inBgRes=cyrene?R.drawable.quick_income_cyrene:castorice?R.drawable.quick_income_castorice:R.drawable.quick_income;
   if(cyrene){
    outText=outDark?0xffad3266:0xffffeef6;
    outIcon=outDark?0xffd44d84:0xffffc7df;
    inText=inDark?0xff2d6299:0xffeaf6ff;
    inIcon=inDark?0xff3d7ec2:0xffbde4ff;
   }else if(castorice){
    outText=outDark?0xff8e3a5e:0xffffeef6;
    outIcon=outDark?0xffb5547d:0xffffcbe1;
    inText=inDark?0xff533d8b:0xfff1ebff;
    inIcon=inDark?0xff6c52ad:0xffd7c4ff;
   }else{
    outText=outDark?0xff9e3e19:0xfffff4ee;
    outIcon=outDark?0xffc45327:0xffffd6bf;
    inText=inDark?0xff065c4a:0xffebfff8;
    inIcon=inDark?0xff0a7861:0xff9ff5d8;
   }
  }
 }

 static int inkMode(Context c,boolean isQuick,int widgetId){
  SharedPreferences p=c.getSharedPreferences("book",0);
  String base=isQuick?"quickInkMode":"todayInkMode";
  int def=p.getInt(base,MODE_AUTO);
  int val=widgetId!=AppWidgetManager.INVALID_APPWIDGET_ID?p.getInt(base+"."+widgetId,def):def;
  return (val==MODE_LIGHT||val==MODE_DARK)?val:MODE_AUTO;
 }

 static WallInfo readWallpaper(Context c){
  try{
   WallpaperManager wm=WallpaperManager.getInstance(c);
   if(wm!=null){
    WallpaperColors wc=wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
    if(wc!=null){
     int p=wc.getPrimaryColor().toArgb()|0xff000000;
     int s=wc.getSecondaryColor()!=null?(wc.getSecondaryColor().toArgb()|0xff000000):p;
     int t=wc.getTertiaryColor()!=null?(wc.getTertiaryColor().toArgb()|0xff000000):s;
     boolean light;
     if(Build.VERSION.SDK_INT>=31){
      int hints=wc.getColorHints();
      if((hints&WallpaperColors.HINT_SUPPORTS_DARK_TEXT)!=0)light=true;
      else if((hints&WallpaperColors.HINT_SUPPORTS_DARK_THEME)!=0)light=false;
      else light=weightedLum(p,s,t)>0.42;
     }else{
      light=weightedLum(p,s,t)>0.42;
     }
     return new WallInfo(p,s,t,light,true);
    }
   }
  }catch(Throwable ignored){}
  boolean night=(c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
  if(night)return new WallInfo(0xff18222d,0xff243445,0xff121922,false,false);
  String tid=AppTheme.id(c);
  if(AppTheme.CYRENE.equals(tid))return new WallInfo(0xffffe2ef,0xffffeef5,0xffe6f4ff,true,false);
  if(AppTheme.CASTORICE.equals(tid))return new WallInfo(0xffe5def5,0xffefeaf8,0xfff6f4fa,true,false);
  return new WallInfo(0xffc8dfd6,0xffdbe9df,0xffedf3ec,true,false);
 }

 static double weightedLum(int p,int s,int t){
  return relLum(p)*0.65+relLum(s)*0.25+relLum(t)*0.10;
 }

 static double relLum(int color){
  double r=linearize(((color>>16)&0xff)/255.0);
  double g=linearize(((color>>8)&0xff)/255.0);
  double b=linearize((color&0xff)/255.0);
  return 0.2126*r+0.7152*g+0.0722*b;
 }

 static double linearize(double v){
  return v<=0.03928?(v/12.92):Math.pow((v+0.055)/1.055,2.4);
 }

 static double contrast(double l1,double l2){
  double hi=Math.max(l1,l2),lo=Math.min(l1,l2);
  return (hi+0.05)/(lo+0.05);
 }

 static int blendOver(int fg,int bg,float alpha){
  float a=Math.max(0f,Math.min(1f,alpha));
  int r=Math.round(((fg>>16)&0xff)*a+((bg>>16)&0xff)*(1f-a));
  int g=Math.round(((fg>>8)&0xff)*a+((bg>>8)&0xff)*(1f-a));
  int b=Math.round((fg&0xff)*a+(bg&0xff)*(1f-a));
  return 0xff000000|(r<<16)|(g<<8)|b;
 }

 static boolean useDarkInk(WallInfo wall,int cardColor,int transparency,int mode){
  if(mode==MODE_LIGHT)return false;
  if(mode==MODE_DARK)return true;
  float alpha=(100-Math.max(0,Math.min(100,transparency)))/100f;
  int effectiveBg=blendOver(cardColor,wall.representativeBg(),alpha);
  double bgLum=relLum(effectiveBg);
  double cDark=contrast(bgLum,relLum(DARK_INK));
  double cLight=contrast(bgLum,1.0);
  return cDark>cLight;
 }

 static TodayPalette today(Context c,int transparency,int mode){
  return today(readWallpaper(c),transparency,mode,AppTheme.id(c));
 }

 static TodayPalette today(WallInfo wall,int transparency,int mode,String themeId){
  int base=AppTheme.CYRENE.equals(themeId)?TODAY_CARD_CYRENE:AppTheme.CASTORICE.equals(themeId)?TODAY_CARD_CASTORICE:TODAY_CARD_BASE;
  return new TodayPalette(useDarkInk(wall,base,transparency,mode),themeId);
 }

 static QuickPalette quick(Context c,int transparency,int mode){
  return quick(readWallpaper(c),transparency,mode,AppTheme.id(c));
 }

 static QuickPalette quick(WallInfo wall,int transparency,int mode,String themeId){
  int outBase=AppTheme.CYRENE.equals(themeId)?QUICK_OUT_CYRENE:AppTheme.CASTORICE.equals(themeId)?QUICK_OUT_CASTORICE:QUICK_OUT_BASE;
  int inBase=AppTheme.CYRENE.equals(themeId)?QUICK_IN_CYRENE:AppTheme.CASTORICE.equals(themeId)?QUICK_IN_CASTORICE:QUICK_IN_BASE;
  return new QuickPalette(
   useDarkInk(wall,outBase,transparency,mode),
   useDarkInk(wall,inBase,transparency,mode),
   themeId
  );
 }
}
