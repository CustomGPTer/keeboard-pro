// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro.validation;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import org.json.*;
import com.jonjackson.keeboardpro.*;

/** Instrumentation installed separately; it is never included in the user's APK. */
public final class RuntimeChecks extends Instrumentation {
 private final StringBuilder report=new StringBuilder();private int count;private Activity activity;private EditText editor;private Context context;private KeeBoardService service;
 private void check(boolean pass,String label){report.append(pass?"PASS ":"FAIL ").append(label).append('\n');if(!pass)throw new AssertionError(label);count++;}
 @Override public void onCreate(Bundle args){super.onCreate(args);start();}
 private void main(Runnable action){runOnMainSync(action);SystemClock.sleep(100);}
 private void waitFor(java.util.concurrent.Callable<Boolean> condition,long milliseconds)throws Exception{long until=SystemClock.uptimeMillis()+milliseconds;while(SystemClock.uptimeMillis()<until){if(condition.call())return;SystemClock.sleep(100);}throw new AssertionError("Timed out waiting for Android state");}
 private EditText findEditor(View v){if(v instanceof EditText)return (EditText)v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){EditText e=findEditor(g.getChildAt(i));if(e!=null)return e;}}return null;}
 private void shell(String command)throws Exception{android.os.ParcelFileDescriptor fd=getUiAutomation().executeShellCommand(command);try(java.io.InputStream in=new android.os.ParcelFileDescriptor.AutoCloseInputStream(fd)){while(in.read()!=-1){}}}
 private boolean hasText(View v,String s){if(v instanceof TextView&&((TextView)v).getText().toString().contains(s))return true;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(hasText(g.getChildAt(i),s))return true;}return false;}
 private Object getFieldValue(String name){try{return field(name);}catch(Exception e){throw new RuntimeException(e);}}
 private String shellOut(String command)throws Exception{android.os.ParcelFileDescriptor fd=getUiAutomation().executeShellCommand(command);try(java.io.InputStream in=new android.os.ParcelFileDescriptor.AutoCloseInputStream(fd)){return new String(SecureStore.read(in,8*1024*1024),java.nio.charset.StandardCharsets.UTF_8);}}
 private void clear(){main(()->editor.setText(""));}
 private String text(){final String[] s={""};main(()->s[0]=editor.getText().toString());return s[0];}
 private void keys(String... values){for(String v:values)main(()->service.key(v));SystemClock.sleep(150);}
 private View findText(View v,String s){if(v instanceof TextView&&((TextView)v).getText().toString().equals(s))return v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View f=findText(g.getChildAt(i),s);if(f!=null)return f;}}return null;}
 @SuppressWarnings("unchecked") private void fakeChip(String label)throws Exception{final java.util.List<View> inline=(java.util.List<View>)field("inlineViews");main(()->{TextView t=new TextView(context);t.setText(label);inline.clear();inline.add(t);});}
 private void restartAs(int type,String hint){main(()->{editor.setInputType(type);editor.setHint(hint);((InputMethodManager)context.getSystemService(Context.INPUT_METHOD_SERVICE)).restartInput(editor);});SystemClock.sleep(600);}
 private void privateCall(String method)throws Exception{Method m=KeeBoardService.class.getDeclaredMethod(method);m.setAccessible(true);final Throwable[] err={null};main(()->{try{m.invoke(service);}catch(Throwable e){err[0]=e;}});if(err[0]!=null)throw new RuntimeException(err[0]);}
 private Object field(String name)throws Exception{Field f=KeeBoardService.class.getDeclaredField(name);f.setAccessible(true);return f.get(service);}
 private void screenshot(String name)throws Exception{Bitmap b=getUiAutomation().takeScreenshot();if(b!=null){File d=new File(context.getExternalFilesDir(null),"validation");d.mkdirs();try(FileOutputStream out=new FileOutputStream(new File(d,name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,out);}b.recycle();}}
 @Override public void onStart(){
  Bundle result=new Bundle();context=getTargetContext();
  try{
   Prefs prefs=new Prefs(context);PackageInfo info=context.getPackageManager().getPackageInfo(context.getPackageName(),PackageManager.GET_PERMISSIONS);Set<String> permissions=new HashSet<>(Arrays.asList(info.requestedPermissions));check(!permissions.contains("android.permission.INTERNET"),"APK has no internet permission");check(permissions.equals(new HashSet<>(Arrays.asList("android.permission.RECORD_AUDIO","android.permission.VIBRATE","android.permission.RECEIVE_BOOT_COMPLETED","android.permission.USE_BIOMETRIC"))),"Only microphone, vibration, start-up notice and fingerprint permissions");
   check(!prefs.b("glide"),"Glide disabled by default");check(prefs.b("autocorrect"),"Auto-correct on by default");check(!prefs.b("clipboard_history"),"Clipboard history opt-in");check(prefs.s("language").equals("en_GB"),"UK English default");
   JSONObject bad=new JSONObject();bad.put("height","invalid");boolean rejected=false;try{prefs.importSettings(bad);}catch(JSONException e){rejected=true;}check(rejected&&prefs.n("height")==265,"Invalid theme setting rejected without changing height");
   LanguageEngine engine=Lexicons.get(context,"en_GB");check(engine.size()==120943+259,"Full bundled UK lexicon and the site words load on Android");
   SecureStore store=SecureStore.get(context);store.addWord("KeePrivateValidation");check(store.words().contains("KeePrivateValidation"),"Explicit personal dictionary write");byte[] encrypted=SecureStore.read(new File(context.getFilesDir(),"private.bin"),4*1024*1024);check(!new String(encrypted,java.nio.charset.StandardCharsets.ISO_8859_1).contains("KeePrivateValidation"),"Private dictionary encrypted at rest");store.removeWord("KeePrivateValidation");
   shell("settings put secure show_ime_with_hard_keyboard 1");shell("ime enable com.jonjackson.keeboardpro/.KeeBoardService");shell("ime set com.jonjackson.keeboardpro/.KeeBoardService");
   activity=startActivitySync(new Intent(context,SettingsActivity.class).putExtra("page","test").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));main(()->{editor=findEditor(activity.getWindow().getDecorView());editor.requestFocus();((InputMethodManager)context.getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(editor,InputMethodManager.SHOW_FORCED);});
   waitFor(()->KeeBoardService.currentInstance()!=null&&KeeBoardService.currentInstance().getCurrentInputConnection()!=null,60000);service=KeeBoardService.currentInstance();SystemClock.sleep(1500);screenshot("keyboard");
   clear();keys("h","e","l","l","o","SPACE","w","o","r","l","d");check(text().equals("Hello world"),"Letters, automatic sentence capitalisation and space through real InputConnection");keys("BACK");check(text().equals("Hello worl"),"Backspace through InputConnection");
   clear();keys("h","e","l","l","o","SPACE","SPACE");check(text().equals("Hello. "),"Double-space punctuation");
   clear();keys("MODE","£","MODE");check(text().equals("£"),"UK symbol layer and return to letters");
   clear();keys("SHIFT","SHIFT","a","b");check(text().endsWith("AB"),"Double-shift caps lock");keys("CAPS");
   clear();keys("👨‍👩‍👧‍👦");check(text().equals("👨‍👩‍👧‍👦"),"Joined emoji insertion");keys("BACK");check(text().isEmpty(),"Joined emoji removed as a complete grapheme");
   Method ep=KeeBoardService.class.getDeclaredMethod("emojiPanel",String.class);ep.setAccessible(true);main(()->{try{ep.invoke(service,"All");}catch(Exception e){throw new RuntimeException(e);}});screenshot("emoji");check(field("emojiCatalog") instanceof JSONArray&&((JSONArray)field("emojiCatalog")).length()==3963,"3,963 emoji catalog loads");
   privateCall("buildKeyboard");privateCall("clipboardPanel");check(field("panel").equals("Clipboard"),"Clipboard opt-in panel opens");screenshot("clipboard");
   ClipboardVault vault=new ClipboardVault(context);prefs.put("clipboard_history",true);vault.capture(ClipData.newPlainText("validation","Private copied validation text"));check(vault.items().length()==1,"Clipboard text history opt-in");ClipData secret=ClipData.newPlainText("sensitive","Never store this");PersistableBundle extras=new PersistableBundle();extras.putBoolean("android.content.extra.IS_SENSITIVE",true);secret.getDescription().setExtras(extras);vault.capture(secret);check(vault.items().length()==1,"Sensitive clipboard flag respected");vault.clear();prefs.put("clipboard_history",false);
   main(()->{editor.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);editor.requestFocus();((InputMethodManager)context.getSystemService(Context.INPUT_METHOD_SERVICE)).restartInput(editor);});SystemClock.sleep(500);check((Boolean)field("secret"),"Password field recognised");check(field("suggestions")==null||((ViewGroup)field("suggestions")).getChildCount()==0,"Password field shows no suggestions");privateCall("clipboardPanel");screenshot("password");check(!new Prefs(context).b("clipboard_history"),"Private field does not enable clipboard");
   main(()->{editor.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);((InputMethodManager)context.getSystemService(Context.INPUT_METHOD_SERVICE)).restartInput(editor);});SystemClock.sleep(300);
      // 1.0.0 checks
   check("1.2.1".equals(info.versionName)&&info.versionCode==12,"Version 1.2.1, versionCode 12");
   // 1.0.5 (KeeBoard 1.0.3): frequency- and context-ranked suggestions, next words, typo fixes, lone i.
   clear();keys("t","h","a","t","SPACE","s","h","o");SystemClock.sleep(600);check(hasText((View)field("suggestions"),"should"),"Typing 'that sho' offers should");
   clear();keys("m","e","SPACE","t","y","o","i","n","g");SystemClock.sleep(600);check(hasText((View)field("suggestions"),"typing"),"Typo 'tyoing' offers typing");
   clear();keys("t","h","a","n","k","SPACE");SystemClock.sleep(600);check(hasText((View)field("suggestions"),"you"),"Next word after 'thank' offers you");
   clear();keys("w","e","SPACE","c","s","n","SPACE");check(text().equals("We can "),"Auto-correct csn -> can on space: "+text());
   clear();keys("y","e","s","SPACE","i","SPACE");check(text().equals("Yes I "),"Lone i becomes I: "+text());
check(Arrays.stream(Prefs.PRESETS).anyMatch(t->t[0].equals("Torus")),"Torus theme preset");check(Arrays.stream(Prefs.PRESETS).anyMatch(t->t[0].equals("Torus Pro"))==true,"Torus Pro theme included in Pro");{Object fr=field("frame");java.lang.reflect.Field nc=fr.getClass().getDeclaredField("navColour");nc.setAccessible(true);int bg=((KeySurface)field("surface")).backgroundColour();check(nc.getInt(fr)==(bg|0xff000000),"Navigation strip painted in the keyboard background");}check("com.jonjackson.keeboardpro".equals(context.getPackageName()),"Package com.jonjackson.keeboardpro (installs beside KeeBoard)");
   Intent tag=new Intent("uk.jj.torusapps.TORUS_APP").setPackage(context.getPackageName());check(!context.getPackageManager().queryIntentActivities(tag,0).isEmpty(),"Torus tag on the launcher activity");
   clear();keys("l","o","n","d","o");waitFor(()->{Object s=field("suggestions");if(!(s instanceof LinearLayout))return false;LinearLayout l=(LinearLayout)s;for(int i=0;i<l.getChildCount();i++)if(l.getChildAt(i) instanceof TextView&&"London".contentEquals(((TextView)l.getChildAt(i)).getText()))return true;return false;},15000);check(true,"Suggestions keep proper capitals (London)");
   clear();keys("i","m");waitFor(()->{Object s=field("suggestions");if(!(s instanceof LinearLayout))return false;LinearLayout l=(LinearLayout)s;for(int i=0;i<l.getChildCount();i++)if(l.getChildAt(i) instanceof TextView&&"I'm".contentEquals(((TextView)l.getChildAt(i)).getText()))return true;return false;},15000);check(true,"Missing apostrophe offered as I'm");
   prefs.put("autocorrect",true);
   clear();keys("t","e","h","SPACE");check(text().equals("The "),"Auto-correction still works in ordinary text");clear();keys("t","e","h","SPACE","BACK");check(text().equals("Teh"),"Backspace straight after undoes the correction");keys("SPACE");check(text().equals("Teh "),"Undone word is left alone");clear();keys("h","e","l","l","o","SPACE");check(text().equals("Hello "),"Real words are not changed");clear();keys("d","o","s","e","n","t","SPACE");check(text().equals("Dosent "),"Unclear misspellings are left alone");
   main(()->{editor.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);((InputMethodManager)context.getSystemService(Context.INPUT_METHOD_SERVICE)).restartInput(editor);});SystemClock.sleep(500);
   clear();keys("t","e","h","SPACE","SPACE");check(text().equals("teh  "),"No auto-correction or double-space full stop in web addresses");
   prefs.put("autocorrect",false);
   main(()->{editor.setInputType(InputType.TYPE_CLASS_PHONE);((InputMethodManager)context.getSystemService(Context.INPUT_METHOD_SERVICE)).restartInput(editor);});SystemClock.sleep(500);
   check(((Integer)field("mode"))==4,"Phone fields open the phone pad");
   clear();keys("+","4","4","*","#");check(text().equals("+44*#"),"Phone pad types + * and #");
   main(()->{editor.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);((InputMethodManager)context.getSystemService(Context.INPUT_METHOD_SERVICE)).restartInput(editor);});SystemClock.sleep(500);
   clear();keys("BACK","BACK");check(text().isEmpty(),"Backspace in an empty field is safe");
   prefs.put("layout","floating");prefs.put("float_offset",0);privateCall("buildKeyboard");SystemClock.sleep(600);
   float leftX=((View)field("root")).getTranslationX();
   prefs.put("float_offset",100);privateCall("buildKeyboard");SystemClock.sleep(600);
   float rightX=((View)field("root")).getTranslationX();
   check(leftX==0f&&rightX>0f,"Floating position: 0% is the left edge, 100% the right");
   prefs.put("layout","standard");prefs.put("float_offset",40);privateCall("buildKeyboard");SystemClock.sleep(300);
   Method nav=SettingsActivity.class.getDeclaredMethod("navigate",String.class);nav.setAccessible(true);Method back=SettingsActivity.class.getDeclaredMethod("goBack");back.setAccessible(true);Field pageField=SettingsActivity.class.getDeclaredField("page");pageField.setAccessible(true);
   main(()->{try{nav.invoke(activity,"about");}catch(Exception e){throw new RuntimeException(e);}});
   final boolean[] dev={false};main(()->dev[0]=hasText(activity.getWindow().getDecorView(),"Developed by Jonathan Jackson"));check(dev[0],"About says Developed by Jonathan Jackson");
   final boolean[] ver={false};main(()->ver[0]=hasText(activity.getWindow().getDecorView(),"KeeBoard Pro 1.2.1"));check(ver[0],"About shows the installed version");
   screenshot("settings_about");
   main(()->{try{back.invoke(activity);}catch(Exception e){throw new RuntimeException(e);}});check("test".equals(pageField.get(activity)),"Back returns to the previous settings page");
   main(()->{try{back.invoke(activity);}catch(Exception e){throw new RuntimeException(e);}});check("home".equals(pageField.get(activity)),"Back from a page returns to the settings home");
   for(String name:new String[]{"languages","preferences","theme","corrections","glide","voice","media","clipboard","dictionary","privacy","burn","backup","about","licences","help"}){final String page=name;Method show=SettingsActivity.class.getDeclaredMethod("show",String.class);show.setAccessible(true);main(()->{try{show.invoke(activity,page);}catch(Exception e){throw new RuntimeException(e);}});check(activity.getWindow().getDecorView().isShown(),"Settings page opens: "+name);if(name.equals("preferences")||name.equals("privacy"))screenshot("settings_"+name);}
   JSONArray media=new JSONArray(new String(SecureStore.read(context.getAssets().open("media.json"),1024*1024),java.nio.charset.StandardCharsets.UTF_8));check(media.length()==60,"60 original offline media items bundled");

   // ===== KeeBoard Pro: defaults
   {Method show=SettingsActivity.class.getDeclaredMethod("show",String.class);show.setAccessible(true);main(()->{try{show.invoke(activity,"test");}catch(Exception e){throw new RuntimeException(e);}editor=findEditor(activity.getWindow().getDecorView());editor.requestFocus();((InputMethodManager)context.getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(editor,InputMethodManager.SHOW_FORCED);});waitFor(()->service.isInputViewShown()&&service.getCurrentInputConnection()!=null,20000);SystemClock.sleep(800);}
   check(!prefs.b("private_clipboard"),"Private clipboard off by default");check(!prefs.b("private_grace")&&prefs.n("private_grace_seconds")==10,"Grace time off by default, 10 seconds when turned on");
   check(prefs.b("clip_expiry_on")&&prefs.n("clipboard_expiry")==60,"Clipboard items expire after 1 hour by default");
   check(prefs.b("burn_clipboard")&&prefs.b("burn_words")&&prefs.b("burn_shortcuts")&&prefs.b("burn_emoji")&&prefs.b("burn_media")&&!prefs.b("burn_settings"),"Burn ticks: clipboard and personal data on, settings off");
   check(!prefs.b("burn_inactivity")&&!prefs.b("burn_repeat"),"Inactivity and repeating burns off by default");
   check(!prefs.b("burn_panic")&&!prefs.b("burn_restart")&&!prefs.b("burn_switch")&&!prefs.b("burn_wrong_pin"),"Panic, restart, keyboard-switch and wrong-PIN burns all off by default");
   check(!LockManager.enabled(context),"Lock off by default");
   check(prefs.n("inactivity_minutes")==1440&&"daily".equals(prefs.s("repeat_mode"))&&prefs.n("repeat_time")==180,"Timer defaults: 24 hours inactivity, daily at 03:00");
   Intent boot=new Intent(Intent.ACTION_BOOT_COMPLETED).setPackage(context.getPackageName());check(!context.getPackageManager().queryBroadcastReceivers(boot,0).isEmpty(),"Start-up receiver registered for burn timers");
   ClipboardManager cm=(ClipboardManager)context.getSystemService(Context.CLIPBOARD_SERVICE);
   // ===== Private clipboard
   prefs.put("private_clipboard",true);prefs.put("clipboard_history",true);service.refreshClipboardListener();SystemClock.sleep(300);
   new ClipboardVault(context).clear();
   main(()->cm.setPrimaryClip(ClipData.newPlainText("t","Pro private copy one")));
   waitFor(()->{JSONArray a=new ClipboardVault(context).items();return a.length()>0&&"Pro private copy one".equals(a.optJSONObject(0).optString("text"));},10000);check(true,"Private clipboard keeps the copy in the encrypted vault");
   waitFor(()->{final boolean[] e={false};runOnMainSync(()->e[0]=ClipboardVault.empty(cm.getPrimaryClip()));return e[0];},5000);check(true,"Private clipboard wipes Android's clipboard straight away");
   byte[] raw=SecureStore.read(new File(context.getFilesDir(),"private.bin"),4*1024*1024);check(!new String(raw,java.nio.charset.StandardCharsets.ISO_8859_1).contains("Pro private copy one"),"Private copy encrypted at rest");
   // keyboard hidden: copies still captured
   main(()->((InputMethodManager)context.getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(editor.getWindowToken(),0));SystemClock.sleep(800);
   main(()->cm.setPrimaryClip(ClipData.newPlainText("t","Copied while keyboard hidden")));
   waitFor(()->new ClipboardVault(context).items().toString().contains("Copied while keyboard hidden"),10000);check(true,"Private clipboard captures while the keyboard is hidden");
   waitFor(()->{final boolean[] e={false};runOnMainSync(()->e[0]=ClipboardVault.empty(cm.getPrimaryClip()));return e[0];},5000);check(true,"Private clipboard wipes while the keyboard is hidden");
   main(()->{editor.requestFocus();((InputMethodManager)context.getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(editor,InputMethodManager.SHOW_FORCED);});waitFor(()->service.isInputViewShown(),15000);SystemClock.sleep(500);
   // Tools paste types the newest private item
   clear();privateCall("paste");SystemClock.sleep(2000);String pasted=text();check(pasted.equals("Copied while keyboard hidden"),"Tools › Paste types the newest private item"+(pasted.equals("Copied while keyboard hidden")?"":" (got: "+pasted+")"));
   main(()->{editor.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);((InputMethodManager)context.getSystemService(Context.INPUT_METHOD_SERVICE)).restartInput(editor);});SystemClock.sleep(600);
   clear();privateCall("paste");SystemClock.sleep(2000);check(text().equals("Copied while keyboard hidden"),"Private clipboard pastes into a password field");
   privateCall("clipboardPanel");check(field("panel").equals("Clipboard"),"Clipboard panel opens in a password field with private clipboard on");privateCall("buildKeyboard");
   main(()->{editor.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);((InputMethodManager)context.getSystemService(Context.INPUT_METHOD_SERVICE)).restartInput(editor);});SystemClock.sleep(600);
   // too-big copy: one message, left on Android's clipboard
   StringBuilder big=new StringBuilder();for(int i=0;i<21000;i++)big.append('x');main(()->cm.setPrimaryClip(ClipData.newPlainText("t",big.toString())));SystemClock.sleep(2000);
   final boolean[] bigLeft={false};main(()->{ClipData c=cm.getPrimaryClip();bigLeft[0]=c!=null&&c.getItemCount()>0&&c.getItemAt(0).getText()!=null&&c.getItemAt(0).getText().length()==21000;});check(bigLeft[0],"Copy over 20,000 characters is left on Android's clipboard, not lost");
   check(((Long)field("failedStamp"))!=-1L,"Too-big copy is remembered so the message isn't repeated");
   // grace time
   prefs.put("private_grace",true);prefs.put("private_grace_seconds",3);
   main(()->cm.setPrimaryClip(ClipData.newPlainText("t","Grace copy")));SystemClock.sleep(1200);
   final boolean[] still={false};main(()->{ClipData c=cm.getPrimaryClip();still[0]=c!=null&&c.getItemCount()>0&&"Grace copy".contentEquals(c.getItemAt(0).getText());});check(still[0],"Grace time leaves the copy on Android's clipboard briefly");
   waitFor(()->{final boolean[] e={false};runOnMainSync(()->e[0]=ClipboardVault.empty(cm.getPrimaryClip()));return e[0];},8000);check(true,"Grace time ends with Android's clipboard wiped");
   check(new ClipboardVault(context).items().toString().contains("Grace copy"),"Grace copy saved in the vault");
   prefs.put("private_grace",false);
   // sensitive copies: memory only
   ClipData pw=ClipData.newPlainText("pw","Sup3rSecretPassword");PersistableBundle sx=new PersistableBundle();sx.putBoolean("android.content.extra.IS_SENSITIVE",true);pw.getDescription().setExtras(sx);
   main(()->cm.setPrimaryClip(pw));
   waitFor(()->{for(JSONObject o:ClipboardVault.memoryItems())if("Sup3rSecretPassword".equals(o.optString("text")))return true;return false;},10000);check(true,"Sensitive copy held in memory");
   check(!new ClipboardVault(context).items().toString().contains("Sup3rSecretPassword"),"Sensitive copy never written to storage");
   waitFor(()->{final boolean[] e={false};runOnMainSync(()->e[0]=ClipboardVault.empty(cm.getPrimaryClip()));return e[0];},5000);check(true,"Sensitive copy wiped from Android's clipboard");
   privateCall("clipboardPanel");main(()->{});final boolean[] masked={false};main(()->masked[0]=hasText((View)getFieldValue("root"),"Sensitive copy")&&!hasText((View)getFieldValue("root"),"Sup3rSecretPassword"));check(masked[0],"Sensitive copy is masked in the clipboard panel");screenshot("pro_clipboard");
   privateCall("buildKeyboard");
   // turning off history turns off private clipboard is a settings rule; here turn private off and check Android clipboard is left alone
   prefs.put("private_clipboard",false);service.refreshClipboardListener();SystemClock.sleep(300);main(()->cm.setPrimaryClip(ClipData.newPlainText("t","Normal copy")));SystemClock.sleep(1500);
   final boolean[] normal={false};main(()->{ClipData c=cm.getPrimaryClip();normal[0]=c!=null&&c.getItemCount()>0&&"Normal copy".contentEquals(c.getItemAt(0).getText());});check(normal[0],"With private clipboard off, Android's clipboard is left alone");
   // ===== Clip expiry: unpinned expire, pinned stay
   SecureStore st=SecureStore.get(context);JSONArray clips=new JSONArray();long now=System.currentTimeMillis();
   clips.put(new JSONObject().put("id","old").put("text","Old clip").put("file","").put("time",now-3*60000L).put("pin",false));
   clips.put(new JSONObject().put("id","pinned").put("text","Pinned clip").put("file","").put("time",now-3*60000L).put("pin",true));
   clips.put(new JSONObject().put("id","new").put("text","New clip").put("file","").put("time",now).put("pin",false));
   st.put("clipboard",clips);prefs.put("clipboard_expiry",2);String alias0=BurnManager.state(context).getString("store_alias","keeboardpro.store.1");
   JSONArray left=new ClipboardVault(context).items();check(left.length()==2&&!left.toString().contains("Old clip")&&left.toString().contains("Pinned clip"),"Expired unpinned clip removed, pinned clip kept");
   check(!alias0.equals(BurnManager.state(context).getString("store_alias","")),"Expiry destroys the old encryption key");
   java.security.KeyStore ks=java.security.KeyStore.getInstance("AndroidKeyStore");ks.load(null);check(!ks.containsAlias(alias0),"Old key deleted from Android Keystore");
   prefs.put("clipboard_expiry",60);
   // ===== Burn now
   st.addWord("ProBurnWord");JSONArray sc=new JSONArray();sc.put(new JSONObject().put("key","bb").put("text","Burn shortcut"));st.put("shortcuts",sc);st.remember("emoji_recent","🔥",10);prefs.put("height",300);
   File userMedia=new File(MediaProvider.directory(context),"user_validation.png");try(FileOutputStream o=new FileOutputStream(userMedia)){o.write(new byte[]{1,2,3,4});}
   String alias1=BurnManager.state(context).getString("store_alias","");
   BurnManager.burn(context,"Validation");
   check(st.words().isEmpty()&&st.array("shortcuts").length()==0&&st.array("emoji_recent").length()==0,"Burn destroys personal words, shortcuts and emoji history");
   check(new ClipboardVault(context).everything().length()==0,"Burn destroys every clip, pinned and in memory");
   check(!userMedia.exists(),"Burn destroys imported pictures");
   check(prefs.n("height")==300,"Settings kept when not ticked");
   check(!ks.containsAlias(alias1)&&!alias1.equals(BurnManager.state(context).getString("store_alias","")),"Burn destroys the encryption key");
   check(BurnManager.lastBurn(context).contains("Validation"),"Last burn recorded");
   prefs.put("burn_settings",true);prefs.put("burn_inactivity",true);BurnManager.burn(context,"Validation settings");check(prefs.n("height")==265,"Ticked settings burn resets keyboard settings");check(prefs.b("burn_inactivity")&&prefs.b("burn_settings"),"Settings burn keeps the burn settings themselves");prefs.put("burn_settings",false);prefs.put("burn_inactivity",false);
   // ===== Inactivity
   st.addWord("IdleWord");prefs.put("burn_inactivity",true);prefs.put("inactivity_minutes",1);BurnManager.state(context).edit().putLong("last_used",System.currentTimeMillis()-2*60000L).commit();BurnManager.check(context);
   check(!st.words().contains("IdleWord")&&BurnManager.state(context).getString("last_burn_reason","").equals("Inactivity"),"Inactivity burn when the keyboard isn't used for the set time");
   prefs.put("inactivity_minutes",1440);BurnManager.used(context);
   String alarms=shellOut("dumpsys alarm");check(alarms.contains("com.jonjackson.keeboardpro"),"Inactivity timer sets an alarm");
   prefs.put("burn_inactivity",false);
   // ===== Repeating
   st.addWord("RepeatWord");prefs.put("burn_repeat",true);prefs.put("repeat_mode","interval");prefs.put("repeat_minutes",5);BurnManager.state(context).edit().putLong("repeat_due",System.currentTimeMillis()-1000).commit();BurnManager.check(context);
   check(!st.words().contains("RepeatWord")&&BurnManager.state(context).getString("last_burn_reason","").equals("Schedule"),"Repeating burn when due");
   check(BurnManager.repeatDue(context)>System.currentTimeMillis(),"Next repeating burn scheduled");
   prefs.put("burn_repeat",false);prefs.put("repeat_mode","daily");prefs.put("repeat_minutes",1440);BurnManager.settingsChanged(context);
   // ===== Lock
   LockManager.setPin(context,"2468");check(LockManager.enabled(context),"PIN lock turns on");
   check(LockManager.check(context,"1111")==LockManager.Result.WRONG,"Wrong PIN refused");check(LockManager.check(context,"2468")==LockManager.Result.OK,"Right PIN accepted");
   String stateText=BurnManager.state(context).getAll().toString();check(!stateText.contains("2468"),"PIN not stored as plain text");
   LockManager.relockKeyboard();privateCall("clipboardPanel");check(field("panel").equals("Unlock"),"Locked clipboard opens the PIN pad, not the items");screenshot("pro_pinpad");
   for(int i=0;i<4;i++)LockManager.check(context,"0000");check(LockManager.check(context,"0000")==LockManager.Result.WAIT,"5 wrong PINs make you wait (burn option off)");
   BurnManager.state(context).edit().remove("lock_wait").commit();
   st.addWord("PinWord");prefs.put("burn_wrong_pin",true);for(int i=0;i<4;i++)LockManager.check(context,"0000");check(LockManager.check(context,"0000")==LockManager.Result.BURNED&&!st.words().contains("PinWord"),"5 wrong PINs burn when that option is on");prefs.put("burn_wrong_pin",false);
   st.addWord("ForgotWord");LockManager.forgot(context);check(!LockManager.enabled(context)&&!st.words().contains("ForgotWord"),"Forgot PIN burns personal data and removes the lock");
   // ===== Panic button
   prefs.put("burn_panic",true);privateCall("buildKeyboard");final boolean[] flame={false};main(()->{LinearLayout tb=(LinearLayout)getFieldValue("toolbar");for(int i=0;i<tb.getChildCount();i++)if(String.valueOf(tb.getChildAt(i).getContentDescription()).startsWith("Panic burn"))flame[0]=true;});check(flame[0],"Panic flame appears on the toolbar when turned on");screenshot("pro_panic");
   prefs.put("burn_panic",false);privateCall("buildKeyboard");main(()->{LinearLayout tb=(LinearLayout)getFieldValue("toolbar");flame[0]=false;for(int i=0;i<tb.getChildCount();i++)if(String.valueOf(tb.getChildAt(i).getContentDescription()).startsWith("Panic burn"))flame[0]=true;});check(!flame[0],"No panic flame when turned off");
   // Import of a KeeBoard settings backup keeps working with Pro keys
   JSONObject imp=new JSONObject();imp.put("burn_inactivity",true);imp.put("inactivity_minutes",999999999);imp.put("lock_on",true);JSONObject v=Prefs.validateSettings(imp);check(v.optInt("inactivity_minutes")==525600&&!v.has("lock_on"),"Imported settings are range-checked and can't switch the lock on");
   prefs.put("clipboard_history",false);
   VoiceController voice=new VoiceController(context);Method unpack=VoiceController.class.getDeclaredMethod("unpack");unpack.setAccessible(true);File modelDirectory=(File)unpack.invoke(voice);check(new File(modelDirectory,"am/final.mdl").isFile(),"Bundled voice model unpacks without downloads");
   Class<?> modelClass=Class.forName("org.vosk.Model"),recognizerClass=Class.forName("org.vosk.Recognizer");Object model=modelClass.getConstructor(String.class).newInstance(modelDirectory.getAbsolutePath());Object recognizer=recognizerClass.getConstructor(modelClass,float.class).newInstance(model,16000f);short[] silence=new short[16000];recognizerClass.getMethod("acceptWaveForm",short[].class,int.class).invoke(recognizer,silence,silence.length);String recognised=(String)recognizerClass.getMethod("getFinalResult").invoke(recognizer);check(new JSONObject(recognised).has("text"),"Native offline speech engine loads and processes audio");recognizerClass.getMethod("close").invoke(recognizer);modelClass.getMethod("close").invoke(model);voice.close();
   // Autofill offers (chips never float; Form fields only / Everywhere / Off).
   {Method af=KeeBoardService.class.getDeclaredMethod("autofillField",EditorInfo.class);af.setAccessible(true);EditorInfo ei=new EditorInfo();
    ei.inputType=InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;ei.hintText="Write a message";check(!(Boolean)af.invoke(null,ei),"Autofill rule: chat box is not a form field");
    ei.hintText="Your name";check(!(Boolean)af.invoke(null,ei),"Autofill rule: a message box never counts from its wording");
    ei=new EditorInfo();ei.inputType=InputType.TYPE_CLASS_TEXT;ei.hintText="Search";check(!(Boolean)af.invoke(null,ei),"Autofill rule: search box is not a form field");
    ei.hintText="Shipping notes";check(!(Boolean)af.invoke(null,ei),"Autofill rule: shipping does not count as PIN");
    ei.hintText="Username";check((Boolean)af.invoke(null,ei),"Autofill rule: Username box");
    ei.hintText="Enter PIN";check((Boolean)af.invoke(null,ei),"Autofill rule: PIN box");
    ei.hintText=null;ei.inputType=InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;check((Boolean)af.invoke(null,ei),"Autofill rule: email box");
    ei.inputType=InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD;check((Boolean)af.invoke(null,ei),"Autofill rule: password box");
    ei.inputType=InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PERSON_NAME;check((Boolean)af.invoke(null,ei),"Autofill rule: name box");
    ei.inputType=InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS;check((Boolean)af.invoke(null,ei),"Autofill rule: address box");
    ei.inputType=InputType.TYPE_CLASS_PHONE;check((Boolean)af.invoke(null,ei),"Autofill rule: phone box");
    Prefs ap=new Prefs(context);check(ap.s("autofill").equals("forms"),"Autofill offers default to Form fields only");
    // Fresh test page with its box focused, whatever page earlier checks left open.
    activity=startActivitySync(new Intent(context,SettingsActivity.class).putExtra("page","test").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));main(()->{editor=findEditor(activity.getWindow().getDecorView());editor.requestFocus();((InputMethodManager)context.getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(editor,InputMethodManager.SHOW_FORCED);});
    waitFor(()->KeeBoardService.currentInstance()!=null&&KeeBoardService.currentInstance().getCurrentInputConnection()!=null&&KeeBoardService.currentInstance().isInputViewShown(),60000);service=KeeBoardService.currentInstance();SystemClock.sleep(1000);
    // Strip off: chips take the toolbar row, same height, with a cross.
    restartAs(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,"Email");ap.put("suggestions",false);privateCall("buildKeyboard");SystemClock.sleep(1000);
    final int toolbarHeight=((View)field("toolbar")).getHeight();fakeChip("Test chip");privateCall("refreshSuggestions");SystemClock.sleep(1000);
    check(field("suggestions")==null,"Strip off: no suggestion bar");
    check((Boolean)field("toolbarChips")&&hasText((View)field("toolbar"),"Test chip"),"Strip off: autofill chip shown in the toolbar row");
    final int chipHeight=((View)field("toolbar")).getHeight();check(toolbarHeight>0&&chipHeight==toolbarHeight,"Strip off: toolbar row keeps its height with chips ("+toolbarHeight+" px)");screenshot("autofill-toolbar");
    final View close=findText((View)field("toolbar"),"✕");check(close!=null,"Strip off: cross to hide offers");main(close::performClick);
    check(!(Boolean)field("toolbarChips")&&!hasText((View)field("toolbar"),"Test chip")&&((ViewGroup)field("toolbar")).getChildCount()>=5,"Cross hides offers and brings the tools back");
    fakeChip("Test chip");ap.put("autofill","off");privateCall("refreshSuggestions");check(!(Boolean)field("toolbarChips")&&!hasText((View)field("toolbar"),"Test chip"),"Off: offers never shown");
    // Strip on: chips in the suggestion bar.
    ap.put("autofill","forms");ap.p.edit().remove("suggestions").apply();privateCall("buildKeyboard");fakeChip("Test chip");privateCall("refreshSuggestions");
    check(field("suggestions")!=null&&hasText((View)field("suggestions"),"Test chip")&&!(Boolean)field("toolbarChips"),"Strip on: chip shown in the suggestion bar in an email box");screenshot("autofill-bar");
    // Form fields only: nothing in a message box; Everywhere: shown.
    restartAs(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,"Message");fakeChip("Test chip");privateCall("refreshSuggestions");
    check(!hasText((View)field("suggestions"),"Test chip"),"Form fields only: no offers in a message box");
    ap.put("autofill","everywhere");privateCall("refreshSuggestions");check(hasText((View)field("suggestions"),"Test chip"),"Everywhere: offers shown in a message box");
    ap.p.edit().remove("autofill").apply();((java.util.List<?>)field("inlineViews")).clear();restartAs(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,"");}
   report.append("TOTAL PASSED: ").append(count).append('\n');result.putString("stream",report.toString());finish(Activity.RESULT_OK,result);
  }catch(Throwable e){report.append("ERROR ").append(android.util.Log.getStackTraceString(e));result.putString("stream",report.toString());finish(Activity.RESULT_CANCELED,result);}
  finally{try{File d=new File(context.getExternalFilesDir(null),"validation");d.mkdirs();try(FileOutputStream out=new FileOutputStream(new File(d,"runtime-report.txt"))){out.write(report.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}}catch(Exception ignored){}}
 }
}
