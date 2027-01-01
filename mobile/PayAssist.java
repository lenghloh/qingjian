package cn.qingjian.book;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import java.util.*;

public final class PayAssist extends AccessibilityService {
 static volatile boolean connected;
 protected void onServiceConnected(){connected=true;}
 public void onDestroy(){connected=false;super.onDestroy();}
 public void onInterrupt(){}
 static String channel(String pkg){
  if("com.tencent.mm".equals(pkg))return "微信支付";
  if("com.eg.android.AlipayGphone".equals(pkg))return "支付宝";
  return null;
 }
 static boolean entry(String cls,String label){
  return label.matches("(扫一扫|扫码付|付款码|支付码|收付款|收付钱|向商家付款|出示付款码)(，?按钮)?")
   ||cls.matches(".*[.](BaseScanUI|ScannerUI|ScanQRCodeUI|WalletOfflineCoinPurseUI|OfflinePayActivity|PayCodeActivity|ScanActivity|CaptureActivity)");
 }
 public void onAccessibilityEvent(AccessibilityEvent e){
  if(e==null||e.isPassword())return;
  String ch=channel(String.valueOf(e.getPackageName()));
  if(ch==null)return;
  int type=e.getEventType();
  if(type!=AccessibilityEvent.TYPE_VIEW_CLICKED&&type!=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)return;
  Store db=Store.get(this);
  if(!PayReview.enabled(db))return;
  String cls=String.valueOf(e.getClassName());
  boolean start=entry(cls,""),success=false;
  List<CharSequence> labels=new ArrayList<>(e.getText());
  labels.add(e.getContentDescription());
  for(CharSequence value:labels)if(value!=null&&value.length()<=20){
   String text=value.toString().trim();
   start|=entry("",text);
   if(type==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED&&text.matches("支付成功|付款成功|支付完成|付款完成"))success=true;
  }
  long now=System.currentTimeMillis();
  if(success&&PayReview.armed(db,ch,now)){
   PayReview.success(db,ch,now);
  }else if(start)PayReview.arm(db,ch,now);
 }
}
