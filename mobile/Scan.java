package cn.qingjian.book;
import android.app.*;
import android.os.*;
import android.hardware.Camera;
import android.content.Intent;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.security.*;
import java.util.*;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import org.json.*;

public final class Scan extends Activity implements SurfaceHolder.Callback{
 Camera camera;
 SurfaceView preview;
 TextView label;
 boolean foreground,scanned;
 java.util.concurrent.ExecutorService thread=java.util.concurrent.Executors.newSingleThreadExecutor();
 protected void onCreate(Bundle b){
  super.onCreate(b);
  FrameLayout frame=new FrameLayout(this);frame.setBackgroundColor(0xff0b221f);
  getWindow().setStatusBarColor(0xff0b221f);getWindow().setNavigationBarColor(0xff0b221f);
  preview=new SurfaceView(this);
  frame.addView(preview,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
  final float dens=getResources().getDisplayMetrics().density;
  View mask=new View(this){
   protected void onDraw(Canvas c){
    int w=getWidth(),h=getHeight();float d=w*.38f,x=w/2f,y=h/2f,rad=22*dens,len=28*dens;
    Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(0xa6061b18);
    c.drawRect(0,0,w,y-d,p);c.drawRect(0,y+d,w,h,p);c.drawRect(0,y-d,x-d,y+d,p);c.drawRect(x+d,y-d,w,y+d,p);
    p.setStyle(Paint.Style.STROKE);p.setColor(0x55ffffff);p.setStrokeWidth(1.2f*dens);
    c.drawRoundRect(x-d,y-d,x+d,y+d,rad,rad,p);
    p.setColor(0xffd4fba8);p.setStrokeWidth(3.5f*dens);p.setStrokeCap(Paint.Cap.ROUND);
    float l=x-d,t=y-d,r=x+d,b=y+d;
    c.drawArc(l,t,l+rad*2,t+rad*2,180,90,false,p);c.drawLine(l+rad,t,l+len,t,p);c.drawLine(l,t+rad,l,t+len,p);
    c.drawArc(r-rad*2,t,r,t+rad*2,270,90,false,p);c.drawLine(r-len,t,r-rad,t,p);c.drawLine(r,t+rad,r,t+len,p);
    c.drawArc(l,b-rad*2,l+rad*2,b,90,90,false,p);c.drawLine(l+rad,b,l+len,b,p);c.drawLine(l,b-len,l,b-rad,p);
    c.drawArc(r-rad*2,b-rad*2,r,b,0,90,false,p);c.drawLine(r-len,b,r-rad,b,p);c.drawLine(r,b-len,r,b-rad,p);
   }
  };
  frame.addView(mask);
  label=new TextView(this);label.setGravity(Gravity.CENTER);label.setTextSize(16);label.setLineSpacing(4*dens,1f);label.setTextColor(Color.WHITE);label.setText("扫描电脑上的青简配对码\n直接配对 · 无需导入文件");
  frame.addView(label,new FrameLayout.LayoutParams(-1,(int)(170*dens),Gravity.TOP));
  TextView close=new TextView(this);close.setText("取消");close.setTextSize(15);close.setTextColor(Color.WHITE);close.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL),Typeface.BOLD);
  close.setGravity(Gravity.CENTER);close.setPadding((int)(34*dens),(int)(13*dens),(int)(34*dens),(int)(13*dens));
  android.graphics.drawable.GradientDrawable cbg=new android.graphics.drawable.GradientDrawable();cbg.setColor(0x40ffffff);cbg.setStroke((int)(1*dens),0x55ffffff);cbg.setCornerRadius(99*dens);
  close.setBackground(cbg);close.setOnClickListener(v->finish());
  FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);lp.bottomMargin=(int)(64*dens);frame.addView(close,lp);
  setContentView(frame);preview.getHolder().addCallback(this);
 }
 public void surfaceCreated(SurfaceHolder h){start();}
 public void surfaceChanged(SurfaceHolder h,int f,int w,int l){}
 public void surfaceDestroyed(SurfaceHolder h){release();}
 protected void onResume(){super.onResume();foreground=true;start();}
 protected void onPause(){foreground=false;release();super.onPause();}
 protected void onDestroy(){thread.shutdownNow();super.onDestroy();}
 void release(){if(camera!=null){camera.setPreviewCallback(null);camera.stopPreview();camera.release();camera=null;}}
 void start(){
  if(!foreground||camera!=null||scanned||!preview.getHolder().getSurface().isValid())return;
  try{
   camera=Camera.open();Camera.Parameters p=camera.getParameters();
   Camera.Size z=Collections.min(p.getSupportedPreviewSizes(),Comparator.comparingInt(s->Math.abs(s.width-1920)+Math.abs(s.height-1080)));
   p.setPreviewSize(z.width,z.height);p.setPreviewFormat(ImageFormat.NV21);
   if(p.getSupportedFocusModes().contains("continuous-picture"))p.setFocusMode("continuous-picture");
   camera.setParameters(p);camera.setDisplayOrientation(90);
   int width=getResources().getDisplayMetrics().widthPixels;
   preview.setLayoutParams(new FrameLayout.LayoutParams(width,width*z.width/z.height,Gravity.CENTER));
   camera.setPreviewDisplay(preview.getHolder());camera.startPreview();next();
  }catch(Exception e){release();label.setText("无法打开相机，请检查权限");}
 }
 void next(){
  if(camera==null||scanned)return;
  camera.setOneShotPreviewCallback((bytes,c)->{
   if(c!=camera||bytes==null)return;
   Camera.Size z=c.getParameters().getPreviewSize();
   thread.execute(()->{
    try{
     int d=Math.min(z.width,z.height);
     PlanarYUVLuminanceSource l=new PlanarYUVLuminanceSource(bytes,z.width,z.height,(z.width-d)/2,(z.height-d)/2,d,d,false);
     String text=new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(l))).getText();
     if(!text.startsWith("QJ8~")&&!text.startsWith("QJ7~"))throw new Invalid("请扫描自己电脑上的青简配对码");
     runOnUiThread(()->{if(!foreground)return;scanned=true;release();label.setText("正在保存配对信息…");});
     JSONObject pair=connect(text);
     runOnUiThread(()->{if(isDestroyed())return;setResult(RESULT_OK,new Intent().putExtra("pair",pair.toString()));finish();});
    }catch(com.google.zxing.ReaderException e){preview.postDelayed(this::next,220);}
    catch(Exception e){runOnUiThread(()->{label.setText(e instanceof Invalid?e.getMessage():"配对码格式异常，请重开电脑配对窗口");scanned=false;preview.postDelayed(()->{if(camera==null)start();else next();},1800);});}
   });
  });
 }
 static final class Invalid extends Exception{Invalid(String m){super(m);}}
 JSONObject connect(String text)throws Exception{
  String[] v=text.split("~",-1);
  boolean portable=v.length==5&&v[0].equals("QJ8");
  if(!portable&&(v.length!=4||!v[0].equals("QJ7")))throw new Invalid("配对码版本不符，请在电脑上重新打开「手机扫码配对」");
  String[] hosts=v[1].split(",");
  if(hosts.length<1||hosts.length>8)throw new Invalid("配对信息不完整，请重新生成");
  JSONArray arr=new JSONArray();
  for(String h:hosts){if(!h.matches("\\d{1,3}(\\.\\d{1,3}){3}"))throw new Invalid("配对地址异常，请重新生成");arr.put(h);}
  if(!v[2].matches("[a-f0-9]{64}")||!v[3].matches("[a-f0-9]{48}"))throw new Invalid("配对信息不完整，请重新生成");
  // 首次配对只从电脑上当面扫描的二维码取得证书，旧码仅在已绑定的手机上可用。
  String known=Store.get(this).prefs.getString("identity","");
  String encoded=portable?v[4]:known;
  if(encoded.isEmpty())throw new Invalid("请使用新版电脑配对码");
  if(encoded.length()>3000)throw new Invalid("配对信息过长");
  byte[] cert=android.util.Base64.decode(encoded,android.util.Base64.NO_WRAP);
  if(!pin(cert).equals(v[2]))throw new Invalid("配对码校验失败，请重新生成");
  if(!known.isEmpty()&&!known.equals(encoded))throw new Invalid("这不是原来配对的电脑，请核对二维码");
  byte[] rnd=new byte[32];new java.security.SecureRandom().nextBytes(rnd);
  String key=String.format(Locale.US,"%064x",new java.math.BigInteger(1,rnd));
  return new JSONObject().put("hosts",arr).put("cert",android.util.Base64.encodeToString(cert,android.util.Base64.NO_WRAP)).put("token",key).put("invite",v[3]);
 }
 static String pin(byte[] der)throws Exception{return String.format(Locale.US,"%064x",new java.math.BigInteger(1,MessageDigest.getInstance("SHA-256").digest(der)));}
}
