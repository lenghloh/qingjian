package cn.qingjian.book;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;

// 统一线性图标：24 格画布、圆头描边，图标数据同时供桌面预览脚本读取
final class Icons{
 static final String[][] DEFS={
  {"明细","R 4 3 16 18 4 M8 8.5 L16 8.5 M8 12.5 L16 12.5 M8 16.5 L12.5 16.5"},
  {"日历","R 3 5 18 16 3 M7.5 3 L7.5 7 M16.5 3 L16.5 7 M3 10 L21 10 F 8 14 1 F 12 14 1 F 16 14 1 F 8 17.5 1 F 12 17.5 1"},
  {"统计","M4 20 L20 20 M7.2 20 L7.2 13 M12 20 L12 5.5 M16.8 20 L16.8 9.5"},
  {"粘贴","M9 5 L6 5 Q4 5 4 7 L4 19 Q4 21 6 21 L18 21 Q20 21 20 19 L20 7 Q20 5 18 5 L15 5 M9 3 L15 3 L15 7 L9 7 Z M8 12 L16 12 M8 16 L14 16"},
  {"识别","M8 4 L5.5 4 Q4 4 4 5.5 L4 8 M16 4 L18.5 4 Q20 4 20 5.5 L20 8 M20 16 L20 18.5 Q20 20 18.5 20 L16 20 M8 20 L5.5 20 Q4 20 4 18.5 L4 16 M12 7.5 L13.1 10.4 L16 11.5 L13.1 12.6 L12 15.5 L10.9 12.6 L8 11.5 L10.9 10.4 Z"},
  {"我的","O 12 8 3.8 M4.5 20 C4.5 16.4 7.8 14.2 12 14.2 C16.2 14.2 19.5 16.4 19.5 20"},
  {"clock","O 12 12 9 M12 6.5 L12 12 L16 14"},
  {"erase","M2 12 L8 4.5 L20 4.5 Q22 4.5 22 6.5 L22 17.5 Q22 19.5 20 19.5 L8 19.5 Z M11 9 L17 15 M17 9 L11 15"},
  {"plus","M12 5 L12 19 M5 12 L19 12"},
  {"pencil","M4 20 L4.9 16.2 L15.4 5.7 Q16.3 4.8 17.2 5.7 L18.3 6.8 Q19.2 7.7 18.3 8.6 L7.8 19.1 Z M13.8 7.3 L16.7 10.2"},
  {"餐饮","M4 12.2 L20 12.2 C20 16.5 16.4 20 12 20 C7.6 20 4 16.5 4 12.2 Z M8.6 3.8 C7.6 5.2 9.6 6.2 8.6 7.8 M13.8 3.8 C12.8 5.2 14.8 6.2 13.8 7.8"},
  {"交通","M4 16.5 L4 12.2 L6.2 7.4 L17.8 7.4 L20 12.2 L20 16.5 O 7.3 16.5 1.8 O 16.7 16.5 1.8 M7 12 L17 12"},
  {"购物","M6 8.2 L18 8.2 L19 20 L5 20 Z M9 8.2 L9 6.4 C9 4.9 10.2 3.6 12 3.6 C13.8 3.6 15 4.9 15 6.4 L15 8.2"},
  {"妆造","M9 20 L15 20 L15 11.8 L9 11.8 Z M9 15.6 L15 15.6 M9.8 11.8 L9.8 8 L14.2 8 L14.2 11.8 M9.8 8 L9.8 5.6 L12 3.2 L14.2 5.6 L14.2 8"},
  {"Cosplay","M4 20 L13.8 10.2 M16.5 2.8 L17.6 5.7 L20.7 5.8 L18.3 7.8 L19.1 10.8 L16.5 9.1 L13.9 10.8 L14.7 7.8 L12.3 5.8 L15.4 5.7 Z M5.2 5.4 L5.2 8.2 M3.8 6.8 L6.6 6.8"},
  {"摄影","R 3 7 18 13 3.2 M8.2 7 L9.6 4.7 L14.4 4.7 L15.8 7 O 12 13.4 3.4 F 17.2 9.9 0.8"},
  {"居家","M3.5 11.4 L12 4.2 L20.5 11.4 M5.6 9.8 L5.6 20 L18.4 20 L18.4 9.8 M10 20 L10 15 L14 15 L14 20"},
  {"娱乐","R 3 8.2 18 10.2 5 M7.6 11 L7.6 15.4 M5.4 13.2 L9.8 13.2 F 15 11.5 0.95 F 17.5 14.2 0.95"},
  {"美妆","R 8 9.2 8 10.8 2.4 M10.2 9.2 L10.2 6.6 L13.8 6.6 L13.8 9.2 M11.6 6.6 L11.6 4.2 L15.6 4.2 M10.8 13 L13.2 13"},
  {"数码","R 5 4.8 14 10.6 2 M3.2 18.8 L20.8 18.8 M5.2 15.4 L4 18.8 M18.8 15.4 L20 18.8"},
  {"软件","R 7 7 10 10 2.2 F 12 12 1.2 M10 3.4 L10 7 M14 3.4 L14 7 M10 17 L10 20.6 M14 17 L14 20.6 M3.4 10 L7 10 M3.4 14 L7 14 M17 10 L20.6 10 M17 14 L20.6 14"},
  {"学习科研","M4 5.6 C6.2 4.4 9.2 4.4 12 6 C14.8 4.4 17.8 4.4 20 5.6 L20 18.4 C17.8 17.2 14.8 17.2 12 18.8 C9.2 17.2 6.2 17.2 4 18.4 Z M12 6 L12 18.8"},
  {"医疗","R 3.5 7.2 17 12.6 3 M8.8 7.2 L8.8 5.6 Q8.8 4.4 10 4.4 L14 4.4 Q15.2 4.4 15.2 5.6 L15.2 7.2 M12 10.4 L12 16.4 M9 13.4 L15 13.4"},
  {"旅行","M12 2.6 C12.9 2.6 13.6 3.3 13.6 4.2 L13.6 9.2 L20.8 13.2 L20.8 15 L13.6 12.8 L13.6 17.8 L16.2 19.7 L16.2 21 L12 19.9 L7.8 21 L7.8 19.7 L10.4 17.8 L10.4 12.8 L3.2 15 L3.2 13.2 L10.4 9.2 L10.4 4.2 C10.4 3.3 11.1 2.6 12 2.6 Z"},
  {"人情","R 4 10.8 16 9.6 2 M3.4 7.2 L20.6 7.2 L20.6 10.8 L3.4 10.8 Z M12 7.2 L12 20.4 M12 7.2 C10 4.4 6.6 4.6 6.9 6.6 C7.1 8 10 8 12 7.2 C14 4.4 17.4 4.6 17.1 6.6 C16.9 8 14 8 12 7.2 Z"},
  {"通讯","R 7 3 10 18 2.6 M10.4 5.6 L13.6 5.6 M10.6 18.4 L13.4 18.4"},
  {"物流","M3.5 7.4 L12 3.4 L20.5 7.4 L20.5 16.6 L12 20.6 L3.5 16.6 Z M3.5 7.4 L12 11.4 L20.5 7.4 M12 11.4 L12 20.6 M8 5.4 L16.5 9.4"},
  {"自媒体","R 3.5 4.8 17 14.6 3 M10.2 8.4 L14.6 12.1 L10.2 15.8 Z"},
  {"宠物","M8.6 12.4 C10.4 11.4 13.6 11.4 15.4 12.4 C17.4 13.5 18.6 15.6 17.8 17.6 C17.1 19.4 15.2 19.4 14 18.8 C13.2 18.4 12.8 18.2 12 18.2 C11.2 18.2 10.8 18.4 10 18.8 C8.8 19.4 6.9 19.4 6.2 17.6 C5.4 15.6 6.6 13.5 8.6 12.4 Z O 5.6 10 1.8 O 9.2 6.8 1.8 O 14.8 6.8 1.8 O 18.4 10 1.8"},
  {"其他","O 12 12 8.6 F 8.2 12 1.15 F 12 12 1.15 F 15.8 12 1.15"},
  {"tag","M4 4 L11.5 4 L20 12.5 L12.5 20 L4 11.5 Z F 8.2 8.2 1.2"},
  {"待分类","O 12 12 8.8 M9.4 9.4 C9.4 7.8 10.7 6.5 12.2 6.5 C13.7 6.5 15 7.6 15 9.1 C15 11.4 12 11.6 12 14.2 F 12 17.1 1.05"},
  {"其他收入","R 3 6 18 14 3 M4 7 L15 3.5 Q17 3 17 6 M21 10 L16 10 C12 10 12 16 16 16 L21 16 F 16 13 0.9"},
  {"收入","R 3 6.6 18 10.8 2.4 O 12 12 2.3 F 6.4 9.5 0.8 F 17.6 14.5 0.8"},
  {"生活费","M12 3 C10.4 3 9.4 4 9.4 5 C9.4 5.8 10 6.4 10 6.4 L8 9.2 C6.4 11.2 5.4 13.2 5.4 15.2 C5.4 18.2 8.4 20.4 12 20.4 C15.6 20.4 18.6 18.2 18.6 15.2 C18.6 13.2 17.6 11.2 16 9.2 L14 6.4 C14 6.4 14.6 5.8 14.6 5 C14.6 4 13.6 3 12 3 Z M9.6 13.8 C10.8 14.9 13.2 14.9 14.4 13.8"},
  {"红包","R 4.5 3.5 15 17 3 M4.5 8.8 C7 10.4 9.8 11.4 12 11.4 C14.2 11.4 17 10.4 19.5 8.8 O 12 15.6 1.6"},
  {"工资","R 3 7.6 18 12.4 2.6 M8.6 7.6 L8.6 6.2 C8.6 5.4 9.2 4.8 10 4.8 L14 4.8 C14.8 4.8 15.4 5.4 15.4 6.2 L15.4 7.6 M3 13.4 L21 13.4 M10.5 13.4 L10.5 15.2 L13.5 15.2 L13.5 13.4"},
  {"退款","M9.2 5.4 L4.8 9.8 L9.2 14.2 M4.8 9.8 L14 9.8 C17.3 9.8 19.7 12.1 19.7 15.1 C19.7 18.1 17.3 19.8 14 19.8 L8 19.8"}
 };
 static String ops(String name){
  for(String[] d:DEFS)if(d[0].equals(name))return d[1];
  return ops("tag");
 }
 static float f(String s){return Float.parseFloat(s);}
 static void draw(Canvas c,String name,float stroke,int color){
  String[] t=ops(name).replaceAll("([MLCZQROF])(?=[0-9-])","$1 ").split(" ");
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeWidth(stroke);
  Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG);fill.setColor(color);fill.setStyle(Paint.Style.FILL);
  Path path=new Path();int i=0;
  while(i<t.length){
   String op=t[i++];
   if(op.equals("M"))path.moveTo(f(t[i++]),f(t[i++]));
   else if(op.equals("L"))path.lineTo(f(t[i++]),f(t[i++]));
   else if(op.equals("C"))path.cubicTo(f(t[i++]),f(t[i++]),f(t[i++]),f(t[i++]),f(t[i++]),f(t[i++]));
   else if(op.equals("Q"))path.quadTo(f(t[i++]),f(t[i++]),f(t[i++]),f(t[i++]));
   else if(op.equals("Z"))path.close();
   else if(op.equals("O"))c.drawCircle(f(t[i++]),f(t[i++]),f(t[i++]),p);
   else if(op.equals("F"))c.drawCircle(f(t[i++]),f(t[i++]),f(t[i++]),fill);
   else if(op.equals("R")){float x=f(t[i++]),y=f(t[i++]),w=f(t[i++]),h=f(t[i++]),r=f(t[i++]);c.drawRoundRect(x,y,x+w,y+h,r,r,p);}
   else throw new IllegalArgumentException("bad icon op "+op);
  }
  c.drawPath(path,p);
 }
 static int colorFor(String cat){
  int i=Journal.index(cat);
  return i<0?0xff7c918f:Screen.PALETTE[i%Screen.PALETTE.length];
 }
 static int blend(int a,int b,float t){
  int r=(int)(((a>>16)&255)*(1-t)+((b>>16)&255)*t);
  int g=(int)(((a>>8)&255)*(1-t)+((b>>8)&255)*t);
  int bl=(int)((a&255)*(1-t)+(b&255)*t);
  return 0xff000000|(r<<16)|(g<<8)|bl;
 }
 // 单色线稿（导航、铅笔等）
 static class Glyph extends View{
  final String name;final int color;
  Glyph(Context c,String n,int color){super(c);name=n;this.color=color;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
  protected void onDraw(Canvas c){
   float w=getWidth(),h=getHeight(),s=Math.min(w,h);
   if(s<=0)return;
   c.save();c.translate((w-s)/2,(h-s)/2);c.scale(s/24f,s/24f);
   Icons.draw(c,name,1.85f,color);
   c.restore();
  }
 }
 // 分类图标：浅色圆角底 + 细描边 + 同色系线稿；颜色由调用方决定（基础分类/自定义/未知）
 static Drawable vector(Context c,String key,int tint){
  int id=c.getResources().getIdentifier("qj_"+key,"drawable",c.getPackageName());
  if(id==0)return null;
  Drawable d=c.getDrawable(id).mutate();d.setTint(tint);return d;
 }
 static class CatIcon extends View{
  String cat,art;int color;
  Drawable vector;
  CatIcon(Context c,String cat,int color){super(c);setCat(cat,color);}
  void setCat(String next,int col){
   if(next!=null&&next.contains("/"))next=next.split("/",2)[0];
   String key=Store.get(getContext()).prefs.getString("categoryIcon."+next,"");
   setArt(next,key,col);
  }
  void setArt(String name,String key,int col){
   if(name.equals(cat)&&key.equals(art)&&color==col)return;
   cat=name;art=key;color=col;setContentDescription(name);
   vector=key.isEmpty()?null:vector(getContext(),key,blend(color,0xff122b27,0.16f));
   invalidate();
  }
  protected void onDraw(Canvas c){
   float s=Math.min(getWidth(),getHeight());if(s<=0)return;
   Paint bg=new Paint(Paint.ANTI_ALIAS_FLAG);bg.setColor(blend(color,0xffffffff,0.86f));bg.setStyle(Paint.Style.FILL);
   float rad=s*0.30f;
   RectF r=new RectF(0.5f,0.5f,s-0.5f,s-0.5f);
   c.drawRoundRect(r,rad,rad,bg);
   Paint ring=new Paint(Paint.ANTI_ALIAS_FLAG);ring.setColor(blend(color,0xffffffff,0.74f));ring.setStyle(Paint.Style.STROKE);ring.setStrokeWidth(Math.max(1f,s*0.022f));
   c.drawRoundRect(r,rad,rad,ring);
   float box=s*0.58f;
   c.save();c.translate((s-box)/2,(s-box)/2);c.scale(box/24f,box/24f);
   if(vector!=null){
    vector.setBounds(0,0,24,24);vector.draw(c);
   }else Icons.draw(c,cat,1.82f,blend(color,0xff122b27,0.16f));
   c.restore();
  }
 }
}
