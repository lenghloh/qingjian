package cn.qingjian.book;
import android.content.Context;
import android.graphics.*;
import java.io.*;

// 手机本机 OCR：PP-OCRv4 检测 + 识别（ONNX Runtime，arm64）。长截图自动按空白行切片，提高识别率。
final class Ocr{
 static final String VERSION="v1";
 static final Object LOCK=new Object();
 static File dir(Context c){File d=new File(c.getFilesDir(),"ocr");if(!d.isDirectory())d.mkdirs();return d;}
 static void ensure(Context c)throws Exception{
  File d=dir(c);
  File det=new File(d,"det.onnx"),rec=new File(d,"rec.onnx"),mark=new File(d,"version");
  boolean ok=mark.isFile()&&VERSION.equals(readSmall(mark))&&det.isFile()&&det.length()>1000000&&rec.isFile()&&rec.length()>5000000;
  if(ok)return;
  copyAsset(c,"det.onnx",det);copyAsset(c,"rec.onnx",rec);
  try(FileOutputStream out=new FileOutputStream(mark)){out.write(VERSION.getBytes("UTF-8"));}
 }
 static String readSmall(File f){try(FileInputStream in=new FileInputStream(f)){byte[] b=new byte[32];int n=in.read(b);return new String(b,0,Math.max(0,n),"UTF-8");}catch(Exception e){return "";}}
 static void copyAsset(Context c,String name,File dst)throws IOException{
  File tmp=new File(dst.getPath()+".tmp");
  try(InputStream in=c.getAssets().open(name);OutputStream out=new FileOutputStream(tmp)){ReceiptFiles.copy(in,out,40<<20);}
  if(dst.exists()&&!dst.delete())throw new IOException("无法替换模型");
  if(!tmp.renameTo(dst))throw new IOException("无法保存模型");
 }
 // 在目标行附近找一条最接近纯色的横线作为切片边界，避免把一行字切成两半
 static int blankRow(Bitmap src,int target,int window){
  int sw=src.getWidth(),sh=src.getHeight();
  int from=Math.max(1,target-window),to=Math.min(sh-1,target+window);
  int[] row=new int[sw];int best=from;double bestScore=-1;
  for(int y=from;y<to;y++){
   src.getPixels(row,0,sw,0,y,sw,1);
   long lum=0;int n=0;
   for(int x=0;x<sw;x+=2){int c=row[x];lum+=((c>>16)&255)+((c>>8)&255)+(c&255);n++;}
   double score=lum/(double)Math.max(1,n);
   if(score>bestScore){bestScore=score;best=y;}
  }
  return best;
 }
 static String slice(Vision v,Bitmap src,int top,int bottom)throws Exception{
  int sw=src.getWidth(),ch=bottom-top;
  float scale=Math.min(1f,1280f/Math.max(sw,ch));
  if((double)sw*ch*scale*scale>1500000)scale=(float)Math.sqrt(1500000.0/((double)sw*ch));
  int nw=Math.max(64,(int)Math.ceil(sw*scale/32f)*32),nh=Math.max(64,(int)Math.ceil(ch*scale/32f)*32);
  Bitmap dst=Bitmap.createBitmap(nw,nh,Bitmap.Config.ARGB_8888);
  Canvas cv=new Canvas(dst);cv.drawColor(Color.WHITE);
  cv.drawBitmap(src,new Rect(0,top,sw,bottom),new Rect(0,0,nw,nh),new Paint(Paint.FILTER_BITMAP_FLAG));
  int[] px=new int[nw*nh];dst.getPixels(px,0,nw,0,0,nw,nh);dst.recycle();
  synchronized(v){return v.tile(px,nw,nh,0,nh);}
 }
 static synchronized String recognize(Context c,Bitmap bmp)throws Exception{
  if(bmp==null||bmp.isRecycled())return "";
  synchronized(LOCK){ensure(c);}
  File d=dir(c);
  try(Vision v=new Vision(new File(d,"det.onnx").getPath(),new File(d,"rec.onnx").getPath())){
   return slice(v,bmp,0,bmp.getHeight());
  }
 }
 static synchronized String recognize(Context c,File file)throws Exception{
  BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
  BitmapFactory.decodeFile(file.getPath(),o);
  int w=o.outWidth,h=o.outHeight;if(w<32||h<32||h>80L*w)throw new IOException("图片无法读取");
  // 长图仅解码当前片段，按宽度采样，以免缩小整张长图导致字迹过小。
  int sample=1;while(w/sample>1600)sample*=2;
  o=new BitmapFactory.Options();o.inSampleSize=sample;o.inPreferredConfig=Bitmap.Config.ARGB_8888;
  BitmapRegionDecoder decoder=BitmapRegionDecoder.newInstance(file.getPath(),false);
  if(decoder==null)throw new IOException("图片无法解码");
  try{
   ensure(c);File d=dir(c);
   try(Vision v=new Vision(new File(d,"det.onnx").getPath(),new File(d,"rec.onnx").getPath())){
    StringBuilder all=new StringBuilder();
    for(int top=0;top<h;){
     int end=Math.min(h,top+w*2);
     Bitmap src=decoder.decodeRegion(new Rect(0,top,w,end),o);
     if(src==null)throw new IOException("截图分段读取失败");
     try{
      int sw=src.getWidth(),sh=src.getHeight();
      int cut=end==h?sh:blankRow(src,sw*7/4,sw/8);
      if(cut<1||cut>sh)throw new IOException("截图分段异常");
      all.append(slice(v,src,0,cut)).append('\n');
      top=end==h?h:top+cut*sample;
     }finally{src.recycle();}
    }
    return all.toString();
   }
  }finally{decoder.recycle();}
 }
}
