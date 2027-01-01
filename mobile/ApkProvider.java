package cn.qingjian.book;
import android.content.*;import android.database.*;import android.database.Cursor;import android.net.Uri;import android.os.*;import android.provider.OpenableColumns;import java.io.*;
// 只读暴露已下载并校验的更新包，供系统安装器读取
public class ApkProvider extends ContentProvider{
 static Uri uri(Context c){return Uri.parse("content://"+c.getPackageName()+".updates/update.apk");}
 static File file(Context c){return new File(c.getFilesDir(),"update.apk");}
 private File resolve(Uri uri)throws FileNotFoundException{
  if("/update.apk".equals(uri.getPath()))return file(getContext());
  if("/release.apk".equals(uri.getPath()))return new File(getContext().getFilesDir(),"release.apk");
  throw new FileNotFoundException();
 }
 public boolean onCreate(){return true;}
 public String getType(Uri u){return "application/vnd.android.package-archive";}
 public Cursor query(Uri u,String[] projection,String selection,String[] args,String sort){
  File f;try{f=resolve(u);}catch(FileNotFoundException e){return null;}if(!f.isFile())return null;
  String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
  MatrixCursor c=new MatrixCursor(cols);Object[] row=new Object[cols.length];
  for(int i=0;i<cols.length;i++){
   if(OpenableColumns.DISPLAY_NAME.equals(cols[i]))row[i]="Qingjian-update.apk";
   else if(OpenableColumns.SIZE.equals(cols[i]))row[i]=f.length();
  }
  c.addRow(row);return c;
 }
 public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
  File f=resolve(u);if(!f.isFile())throw new FileNotFoundException();
  return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);
 }
 public int update(Uri u,ContentValues v,String s,String[] a){return 0;}
 public int delete(Uri u,String s,String[] a){return 0;}
 public Uri insert(Uri u,ContentValues v){return null;}
}
