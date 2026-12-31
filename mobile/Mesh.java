package cn.qingjian.book;
import android.net.*;
import java.io.*;
import org.json.*;
final class Mesh {
 static {System.loadLibrary("qingmesh");}
 static native String call(String[] args);
 static String request(Store db,String host,JSONObject pair,String route,String data)throws Exception{
  if(!route.equals("stop")&&!db.syncEnabled())throw new IOException();
  db.meshUsed=!route.equals("stop");
  ConnectivityManager cm=db.ctx.getSystemService(ConnectivityManager.class);
  LinkProperties p=cm.getLinkProperties(cm.getActiveNetwork());
  String ip="";
  if(p!=null)for(LinkAddress a:p.getLinkAddresses()){
   if(a.getAddress().isLinkLocalAddress()||a.getAddress().isLoopbackAddress())continue;
   ip=a.getAddress().getHostAddress();if(a.getAddress() instanceof java.net.Inet4Address)break;
  }
  if(ip.isEmpty()&&!route.equals("stop"))throw new IOException();
  String out=call(new String[]{db.ctx.getDir("mesh",0).getPath(),ip,host,pair.optString("token"),pair.optString("cert"),route,data});
  if(out==null||out.equals("ERR"))throw new IOException();
  if(route.startsWith("/")&&!route.equals("/apk"))return new String(android.util.Base64.decode(out,0),"UTF-8");
  return out;
 }
}
