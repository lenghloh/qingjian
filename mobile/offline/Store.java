package cn.qingjian.book;
import android.content.Context;
import org.json.JSONObject;

// 独立包名下只有本机记录，没有任务调度、配对凭证或远程账本。
final class Store extends LocalStore{
 Store(Context context){super(context);}
 @Override void schedule(){}
 JSONObject mirrorRow(long id){return null;}
 void editMirror(long id,JSONObject fields,boolean remove){throw new IllegalStateException("本机账本没有远程记录");}
}
