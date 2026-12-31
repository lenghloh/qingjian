#include <jni.h>
#include <stdlib.h>
extern char* bridge(char*,char*,char*,char*,char*,char*,char*);
JNIEXPORT jstring JNICALL Java_cn_qingjian_book_Mesh_call(JNIEnv* env,jclass cls,jobjectArray args){
 if((*env)->GetArrayLength(env,args)!=7)return NULL;
 jstring s[7];char* a[7];
 for(int i=0;i<7;i++){s[i]=(*env)->GetObjectArrayElement(env,args,i);a[i]=(char*)(*env)->GetStringUTFChars(env,s[i],0);}
 char* out=bridge(a[0],a[1],a[2],a[3],a[4],a[5],a[6]);
 for(int i=0;i<7;i++)(*env)->ReleaseStringUTFChars(env,s[i],a[i]);
 jstring result=(*env)->NewStringUTF(env,out);free(out);return result;
}
