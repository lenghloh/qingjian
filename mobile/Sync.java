package cn.qingjian.book;
import android.app.job.*;
import android.database.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.CertificateFactory;
import javax.net.ssl.*;
import org.json.*;
public class Sync extends JobService{
 final java.util.Set<JobParameters> runs=java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<JobParameters,Boolean>());
 public boolean onStartJob(JobParameters p){
  if(!Store.get(this).syncEnabled())return false;
  runs.add(p);
  new Thread(()->{boolean retry=send(Store.get(this));if(runs.remove(p))jobFinished(p,retry&&p.getJobId()==71);}).start();return true;
 }
 public boolean onStopJob(JobParameters p){runs.remove(p);return Store.get(this).syncEnabled()&&p.getJobId()==71;}
 static String read(InputStream in)throws IOException{
  try(InputStream src=in;ByteArrayOutputStream b=new ByteArrayOutputStream()){
   byte[] buf=new byte[2048];int n;while((n=src.read(buf))!=-1){b.write(buf,0,n);if(b.size()>262144)throw new IOException();}return b.toString("UTF-8");
  }
 }
 static SSLSocketFactory factory(JSONObject pair)throws Exception{
  byte[] der=android.util.Base64.decode(pair.getString("cert"),0);
  KeyStore ks=KeyStore.getInstance(KeyStore.getDefaultType());ks.load(null,null);
  ks.setCertificateEntry("pc",CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(der)));
  TrustManagerFactory tm=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());tm.init(ks);
  SSLContext ssl=SSLContext.getInstance("TLS");ssl.init(null,tm.getTrustManagers(),null);return ssl.getSocketFactory();
 }
 static class Link{
  boolean external;
  Store db;JSONObject pair;String host;SSLSocketFactory sf;
  Link(Store d,JSONObject p,String s)throws Exception{db=d;pair=p;host=s;sf=factory(p);}
  String post(String path,String body)throws Exception{
   if(!db.prefs.getString("pair","").equals(pair.toString()))throw new IOException();
   if(host.startsWith("100.")&&!external){
    return Mesh.request(db,host,pair,path,body);
   }
   HttpsURLConnection h=(HttpsURLConnection)new URL("https://"+host+":28473"+path).openConnection(Proxy.NO_PROXY);
   try{
    h.setSSLSocketFactory(sf);h.setConnectTimeout(2500);h.setReadTimeout(27000);h.setInstanceFollowRedirects(false);
    h.setRequestMethod("POST");h.setRequestProperty("Authorization","Bearer "+pair.getString("token"));h.setDoOutput(true);
    if(path.equals("/image")){
     File f=Inbox.file(db,body);h.setFixedLengthStreamingMode(f.length());
     try(InputStream in=new FileInputStream(f);OutputStream out=h.getOutputStream()){Inbox.copy(in,out,6000000);}
    }else{
     byte[] payload=body.getBytes(StandardCharsets.UTF_8);h.setFixedLengthStreamingMode(payload.length);
     try(OutputStream out=h.getOutputStream()){out.write(payload);}
    }
    int status=h.getResponseCode();
    if(status!=200)throw new Rejected(status);
    return read(h.getInputStream());
   }finally{h.disconnect();}
  }
 }
 // 先上传本机新记录、再提交本机修改/删除，最后拉取电脑端增量
 static final class Rejected extends Exception{
  final int status;
  Rejected(int code){status=code;}
  String message(){
   if(status==403)return "电脑拒绝了配对凭证，请确认配对状态。";
   if(status==400)return "电脑无法处理这次请求，请检查待同步账单。修改仍保留在手机。";
   return "电脑同步服务返回错误（"+status+"），请稍后重试。";
  }
 }
 static final class EditRejected extends Exception{}
 static final class InvalidInvite extends Exception{}
 static void deferEdit(Store db,Object[] row){
  db.getWritableDatabase().execSQL("UPDATE edits SET stamp=? WHERE pc=? AND op=? AND fields=? AND stamp=?",
    new Object[]{System.currentTimeMillis(),row[0],row[1],row[2],row[3]});
 }
 static boolean push(Store db,Link link)throws Exception{
  JSONObject p=link.pair;
  if(p.has("invite")){
   JSONObject response=new JSONObject(link.post("/activate",new JSONObject().put("code",p.getString("invite")).toString()));
   synchronized(db){
   if(!p.toString().equals(db.prefs.getString("pair","")))throw new IOException();
   if(!response.optBoolean("ok"))throw new InvalidInvite();
   p.remove("invite");
   if(!db.prefs.edit().putString("pair",p.toString()).commit())throw new IOException();
   }
  }
  while(true){
  JSONArray batch=new JSONArray();java.util.ArrayList<String> ids=new java.util.ArrayList<>(),sent=new java.util.ArrayList<>();
  try(Cursor c=db.getReadableDatabase().rawQuery("SELECT id,data FROM entries WHERE "+Store.LOCAL_ROWS+" ORDER BY stamp LIMIT 30",null)){
   while(c.moveToNext()){
    JSONObject o=new JSONObject(c.getString(1));sent.add(o.toString());
    if(o.optString("amount").isEmpty()&&o.optLong("cents")>0)
     o.put("amount",String.format(java.util.Locale.US,"%.2f",o.getLong("cents")/100.0));
    o.put("confirmDistinct",true);
    batch.put(o);ids.add(c.getString(0));
   }
  }
  if(batch.length()==0)break;
  JSONArray ack=new JSONArray(link.post("/append",batch.toString()));
  if(ack.length()!=batch.length())throw new IOException();
  if(!link.pair.toString().equals(db.prefs.getString("pair","")))throw new IOException();
  for(int i=0;i<ack.length();i++){
   JSONObject r=ack.getJSONObject(i);String id=ids.get(i);JSONObject data=batch.getJSONObject(i);
   if("ok".equals(r.optString("r"))&&r.optLong("id")>0)db.confirmLocal(id,r.getLong("id"),data,sent.get(i));
   else if("check".equals(r.optString("r")))throw new EditRejected();
   else throw new IOException();
  }
  if(batch.length()<30)break;
  }
  // 先关闭游标再联网。逐条确认，只清理已经收到回执且此后未再编辑的版本。
  java.util.ArrayList<Object[]> edits=new java.util.ArrayList<>();
  try(Cursor c=db.getReadableDatabase().rawQuery("SELECT pc,op,fields,stamp FROM edits ORDER BY stamp LIMIT 60",null)){
   while(c.moveToNext())edits.add(new Object[]{c.getLong(0),c.getString(1),c.getString(2),c.getLong(3)});
  }
  boolean rejected=false;
  for(Object[] row:edits){
   JSONObject body=new JSONObject((String)row[2]).put("id",row[0]).put("op",row[1]);
   JSONObject r;
   try{r=new JSONObject(link.post("/edit",body.toString()));}
   catch(Rejected e){if(e.status!=400)throw e;deferEdit(db,row);rejected=true;continue;}
   if(!r.optBoolean("ok")){deferEdit(db,row);rejected=true;continue;}
   if(!link.pair.toString().equals(db.prefs.getString("pair","")))throw new IOException();
   db.getWritableDatabase().execSQL("DELETE FROM edits WHERE pc=? AND op=? AND fields=? AND stamp=?",row);
  }
  Inbox.refresh(db,link);
  if(rejected)throw new EditRejected();
  return true;
 }
 static synchronized boolean send(Store db){return send(db,false);}
 // 保存后的自动同步与手动同步都优先使用局域网。
 static synchronized boolean send(Store db,boolean quick){
  if(!db.syncEnabled())return false;
  JSONObject pair;JSONArray hosts;
  try{pair=new JSONObject(db.prefs.getString("pair",""));hosts=pair.getJSONArray("hosts");}catch(Exception e){return false;}
  java.util.ArrayList<String> order=new java.util.ArrayList<>();
  for(int i=0;i<hosts.length();i++){String h=hosts.optString(i,"");if(h.matches("[0-9.]{7,15}")&&h.matches("\\d{1,3}(\\.\\d{1,3}){3}")&&!h.startsWith("100."))order.add(h);}
  // 快速同步也把 Tailscale 地址放在最后尝试：未登录时远端会立即失败，代价很小，但后台同步不再漏掉私网
  for(int i=0;i<hosts.length();i++){String h=hosts.optString(i,"");if(h.matches("[0-9.]{7,15}")&&h.matches("\\d{1,3}(\\.\\d{1,3}){3}")&&h.startsWith("100."))order.add(h);}
  for(String host:order){
   boolean remote=host.startsWith("100.");
   try{
    Link link=new Link(db,pair,host);
    if(remote){
     android.net.ConnectivityManager cm=db.ctx.getSystemService(android.net.ConnectivityManager.class);
     android.net.LinkProperties props=cm.getLinkProperties(cm.getActiveNetwork());
     if(props!=null)for(android.net.LinkAddress a:props.getLinkAddresses())if(a.getAddress().getHostAddress().matches("100\\.(6[4-9]|[7-9][0-9]|1[01][0-9]|12[0-7])\\..*"))link.external=true;
    }
    boolean ok;
    if(remote){
     try{ok=push(db,link);}catch(IOException failure){
      if(!link.external)throw failure;
      link.external=false;ok=push(db,link);
     }
    }else ok=push(db,link);
    if(ok&&pair.toString().equals(db.prefs.getString("pair",""))){
     db.prefs.edit().remove("syncFailed").putString("msg",db.pending()?"部分修改等待下次同步":(remote?"Tailscale 私网":"局域网")+" · 已同步").apply();
     if(remote)db.prefs.edit().putBoolean("tailscaleReady",true).apply();
     return db.pending();
    }
   }catch(Rejected e){
    if(!pair.toString().equals(db.prefs.getString("pair","")))return false;
    db.prefs.edit().putBoolean("syncFailed",true).putString("msg",e.message()).apply();return false;
   }catch(InvalidInvite e){
    if(!pair.toString().equals(db.prefs.getString("pair","")))return false;
    db.prefs.edit().putBoolean("syncFailed",true).putString("msg","邀请已过期或已被替换，请重新扫码。").apply();return false;
   }catch(EditRejected e){
    if(!pair.toString().equals(db.prefs.getString("pair","")))return false;
    db.prefs.edit().putBoolean("syncFailed",true).putString("msg","部分账单未被电脑接受，请核对待同步的修改。").apply();return false;
   }catch(org.json.JSONException|android.database.SQLException e){
    if(!pair.toString().equals(db.prefs.getString("pair","")))return false;
    db.prefs.edit().putBoolean("syncFailed",true).putString("msg","处理账单数据失败，请检查手机存储空间和待同步账单。").apply();return false;
   }catch(Exception|LinkageError ignored){}
  }
  if(pair.toString().equals(db.prefs.getString("pair","")))db.prefs.edit().putBoolean("syncFailed",true).putString("msg","无法连接电脑。请确认手机和电脑在同一 Wi-Fi（或已登录电脑所在的 Tailscale），电脑同步服务正在运行。本地记录不受影响。").apply();
  return db.pending();
 }
}
