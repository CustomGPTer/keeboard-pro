// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro.validation;
import android.app.*;
import android.content.*;
import android.os.*;
import java.io.*;
import com.jonjackson.keeboardpro.*;

/** Burn checks that need the app to be closed, the phone restarted or the keyboard switched. Run with -e phase NAME. */
public final class LifecycleChecks extends Instrumentation {
 private final StringBuilder report=new StringBuilder();private Bundle args;
 private void check(boolean pass,String label){report.append(pass?"PASS ":"FAIL ").append(label).append('\n');if(!pass)throw new AssertionError(label);}
 @Override public void onCreate(Bundle a){super.onCreate(a);args=a;start();}
 private void shell(String command)throws Exception{ParcelFileDescriptor fd=getUiAutomation().executeShellCommand(command);try(InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(fd)){while(in.read()!=-1){}}}
 @Override public void onStart(){
  Bundle result=new Bundle();Context c=getTargetContext();Prefs prefs=new Prefs(c);SecureStore st=SecureStore.get(c);SharedPreferences state=BurnManager.state(c);String phase=args.getString("phase","");
  try{
   switch(phase){
    case "prepare_idle":
     st.addWord("ClosedAppWord");prefs.put("burn_inactivity",true);prefs.put("inactivity_minutes",1);BurnManager.settingsChanged(c);BurnManager.used(c);
     state.edit().putLong("prepared_at",System.currentTimeMillis()).commit();check(st.words().contains("ClosedAppWord"),"Prepared: word saved, 1-minute inactivity timer on");break;
    case "verify_idle":
     long prepared=state.getLong("prepared_at",0);long burned=state.getLong("last_burn_time",0);
     check("Inactivity".equals(state.getString("last_burn_reason",""))&&burned>prepared,"Inactivity burn ran by alarm while the app was closed");
     check(!st.words().contains("ClosedAppWord"),"Word destroyed by the timer");
     report.append("Burn happened ").append((burned-prepared)/1000).append(" s after the timer was set (timer: 60 s)\n");
     prefs.put("burn_inactivity",false);BurnManager.settingsChanged(c);break;
    case "prepare_boot":
     st.addWord("RestartWord");prefs.put("burn_inactivity",false);prefs.put("burn_repeat",false);prefs.put("burn_restart",true);BurnManager.settingsChanged(c);state.edit().putLong("prepared_at",System.currentTimeMillis()).commit();check(st.words().contains("RestartWord"),"Prepared: word saved, burn on restart on");break;
    case "verify_boot":
     check("Phone restart".equals(state.getString("last_burn_reason",""))&&state.getLong("last_burn_time",0)>state.getLong("prepared_at",0),"Burn ran on phone restart");
     check(!st.words().contains("RestartWord"),"Word destroyed by the restart burn");prefs.put("burn_restart",false);break;
    case "switch":
     st.addWord("SwitchWord");prefs.put("burn_switch",true);
     shell("ime enable com.jonjackson.keeboardpro/.KeeBoardService");shell("ime set com.jonjackson.keeboardpro/.KeeBoardService");
     Activity a=startActivitySync(new Intent(c,SettingsActivity.class).putExtra("page","test").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
     long until=SystemClock.uptimeMillis()+60000;while(KeeBoardService.currentInstance()==null&&SystemClock.uptimeMillis()<until){runOnMainSync(()->{android.widget.EditText e=find(a.getWindow().getDecorView());if(e!=null){e.requestFocus();((android.view.inputmethod.InputMethodManager)c.getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(e,android.view.inputmethod.InputMethodManager.SHOW_FORCED);}});SystemClock.sleep(500);}
     check(KeeBoardService.currentInstance()!=null,"KeeBoard Pro running as the keyboard");
     shell("ime set com.android.inputmethod.latin/.LatinIME");
     until=SystemClock.uptimeMillis()+30000;while((st.words().contains("SwitchWord")||!"Keyboard switched".equals(state.getString("last_burn_reason","")))&&SystemClock.uptimeMillis()<until)SystemClock.sleep(300);// the reason is written last, once the burn has finished
     check(!st.words().contains("SwitchWord")&&"Keyboard switched".equals(state.getString("last_burn_reason","")),"Switching to another keyboard burns straight away");
     prefs.put("burn_switch",false);shell("ime set com.jonjackson.keeboardpro/.KeeBoardService");a.finish();break;
    case "prepare_update":{
     // Run on the previous version, then install the new one over it and run verify_update.
     st.reset();st.addWord("UpdatedWord");st.addWord("O'Neill");st.put("shortcuts",new org.json.JSONArray().put(new org.json.JSONObject().put("key","addr").put("text","1 Test Street")));st.remember("emoji_recent","🔥",100);st.toggleFavourite("😀");
     long t=System.currentTimeMillis();st.put("clipboard",new org.json.JSONArray().put(new org.json.JSONObject().put("id","a").put("text","kept clip").put("file","").put("time",t).put("pin",false)).put(new org.json.JSONObject().put("id","b").put("text","pinned clip").put("file","").put("time",t-86400000L).put("pin",true)));
     prefs.put("clipboard_history",true);prefs.put("private_clipboard",true);prefs.put("height",300);prefs.put("appearance","light");prefs.put("language","en_US");prefs.put("burn_repeat",true);prefs.put("repeat_time",240);prefs.put("burn_panic",true);BurnManager.settingsChanged(c);LockManager.setPin(c,"1357");state.edit().putLong("prepared_due",BurnManager.repeatDue(c)).commit();check(st.words().size()==2,"Prepared: words, shortcut, emojis, clips, settings, timer and PIN on "+c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName);break;}
    case "verify_update":{
     report.append("Now running ").append(c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName).append('\n');check(st.error().isEmpty(),"Private data opens after the update");check(st.words().contains("UpdatedWord")&&st.words().contains("O'Neill"),"Personal words kept");check("1 Test Street".equals(st.array("shortcuts").getJSONObject(0).getString("text")),"Text shortcut kept");check(st.array("emoji_recent").toString().contains("🔥")&&st.array("emoji_favourites").toString().contains("😀"),"Recent and favourite emojis kept");
     String clips=new ClipboardVault(c).items().toString();check(clips.contains("kept clip")&&clips.contains("pinned clip"),"Clipboard and pinned items kept");check(prefs.n("height")==300&&prefs.s("appearance").equals("light")&&prefs.s("language").equals("en_US")&&prefs.b("private_clipboard")&&prefs.b("burn_panic"),"Settings kept");check(BurnManager.repeatDue(c)==state.getLong("prepared_due",-1),"Repeating burn keeps its time");check(LockManager.enabled(c)&&LockManager.check(c,"0000")==LockManager.Result.WRONG&&LockManager.check(c,"1357")==LockManager.Result.OK,"The same PIN still works");
     check(!prefs.b("learn_words")&&st.learned().isEmpty(),"Learned words is off after the update, with nothing learned");check(prefs.b("emoji_suggestions"),"Emoji suggestions are on after the update");
     LockManager.remove(c);prefs.p.edit().clear().commit();st.reset();break;}
    case "screens":{
     LockManager.setPin(c,"2468");shell("ime set com.jonjackson.keeboardpro/.KeeBoardService");
     Activity a2=startActivitySync(new Intent(c,SettingsActivity.class).putExtra("page","test").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
     long until2=SystemClock.uptimeMillis()+60000;while((KeeBoardService.currentInstance()==null||!KeeBoardService.currentInstance().isInputViewShown())&&SystemClock.uptimeMillis()<until2){runOnMainSync(()->{android.widget.EditText e=find(a2.getWindow().getDecorView());if(e!=null){e.requestFocus();((android.view.inputmethod.InputMethodManager)c.getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(e,android.view.inputmethod.InputMethodManager.SHOW_FORCED);}});SystemClock.sleep(500);}
     KeeBoardService ks=KeeBoardService.currentInstance();java.lang.reflect.Method m=KeeBoardService.class.getDeclaredMethod("clipboardPanel");m.setAccessible(true);runOnMainSync(()->{try{m.invoke(ks);}catch(Exception e){throw new RuntimeException(e);}});SystemClock.sleep(3000);shot(c,"pinpad");
     LockManager.remove(c);a2.finish();check(true,"Screens taken");break;}
    default:check(false,"Unknown phase "+phase);
   }
   prefs.p.edit().commit();state.edit().commit();
   result.putString("stream",report.toString());finish(Activity.RESULT_OK,result);
  }catch(Throwable e){report.append("ERROR ").append(android.util.Log.getStackTraceString(e));result.putString("stream",report.toString());finish(Activity.RESULT_CANCELED,result);}
 }
 private void shot(Context c,String name)throws Exception{android.graphics.Bitmap b=getUiAutomation().takeScreenshot();File d=new File(c.getExternalFilesDir(null),"validation");d.mkdirs();try(FileOutputStream o=new FileOutputStream(new File(d,name+".png"))){b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,o);}}
 private static android.widget.EditText find(android.view.View v){if(v instanceof android.widget.EditText)return (android.widget.EditText)v;if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++){android.widget.EditText e=find(g.getChildAt(i));if(e!=null)return e;}}return null;}
}
