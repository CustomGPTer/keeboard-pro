// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import android.content.*;
import android.net.Uri;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.regex.*;
public final class ClipboardVault {
 /** How long sensitive copies (such as passwords) and incognito copies are held in memory only. */
 public static final long MEMORY_LIFE=2*60_000L;
 private static final List<JSONObject> memory=new ArrayList<>();
 private final Context context;private final SecureStore store;private final Prefs prefs;
 public ClipboardVault(Context c){context=c.getApplicationContext();store=SecureStore.get(context);prefs=new Prefs(context);}
 private long cutoff(){return prefs.b("clip_expiry_on")?System.currentTimeMillis()-prefs.n("clipboard_expiry")*60000L:Long.MIN_VALUE;}
 public synchronized JSONArray items(){
  JSONArray old=store.array("clipboard"),out=new JSONArray();long cutoff=cutoff();
  for(int i=0;i<old.length();i++){JSONObject o=old.optJSONObject(i);if(o==null)continue;if(o.optBoolean("pin")||o.optLong("time")>=cutoff)out.put(o);else deleteFile(o);}
  if(out.length()!=old.length())store.putShredding("clipboard",out);return out;
 }
 /** Saved items with anything held in memory first, newest first within each. */
 public synchronized JSONArray everything(){JSONArray out=new JSONArray();for(JSONObject o:memoryItems())out.put(o);JSONArray a=items();for(int i=0;i<a.length();i++)out.put(a.opt(i));return out;}
 /** The time the next unpinned item expires, or 0. */
 public synchronized long nextExpiry(){if(!prefs.b("clip_expiry_on"))return 0;JSONArray a=store.array("clipboard");long best=0;int minutes=prefs.n("clipboard_expiry");for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o==null||o.optBoolean("pin"))continue;best=BurnClock.earliest(best,BurnClock.clipDue(o.optLong("time"),minutes));}return best;}
 /** Capture for clipboard history (KeeBoard behaviour): only when history is on and the clip isn't marked sensitive. */
 public synchronized void capture(ClipData clip){if(prefs.b("clipboard_history")&&!sensitive(clip))save(clip);}
 public static boolean sensitive(ClipData clip){return clip!=null&&clip.getDescription().getExtras()!=null&&clip.getDescription().getExtras().getBoolean("android.content.extra.IS_SENSITIVE",false);}
 public static boolean empty(ClipData clip){if(clip==null||clip.getItemCount()==0)return true;ClipData.Item item=clip.getItemAt(0);return (item.getText()==null||item.getText().length()==0)&&item.getUri()==null&&item.getHtmlText()==null;}
 /** Saves a copy to the encrypted vault. Returns true when it is safely stored (or there was nothing to store). */
 public synchronized boolean save(ClipData clip){
  if(empty(clip))return true;
  ClipData.Item item=clip.getItemAt(0);try{
   String text=plain(item);
   if(text.length()>0&&text.length()<=20000){add(text,"");return store.error().isEmpty();}
   if(text.length()>20000)return false;
   Uri uri=item.getUri();String mime=uri==null?null:context.getContentResolver().getType(uri);
   if(uri!=null&&"content".equals(uri.getScheme())&&mime!=null&&mime.startsWith("image/")){
    String name=MediaProvider.importUri(context,uri,"clip_");add("",name);return store.error().isEmpty();
   }
  }catch(Exception ignored){}
  return false;
 }
 /** Plain text of a copy: its text, or the words of copied HTML. */
 static String plain(ClipData.Item item){if(item.getText()!=null&&item.getText().length()>0)return item.getText().toString();if(item.getHtmlText()!=null)return android.text.Html.fromHtml(item.getHtmlText(),android.text.Html.FROM_HTML_MODE_COMPACT).toString().trim();return "";}
 /** Holds text in memory only (never written to storage) for MEMORY_LIFE. */
 public static synchronized boolean hold(ClipData clip,boolean sensitive){
  if(empty(clip))return true;CharSequence t=plain(clip.getItemAt(0));if(t==null||t.length()==0||t.length()>20000)return false;
  try{JSONObject o=new JSONObject();o.put("id","mem_"+UUID.randomUUID());o.put("text",t.toString());o.put("file","");o.put("time",System.currentTimeMillis());o.put("pin",false);o.put("memory",true);o.put("sensitive",sensitive);
   for(Iterator<JSONObject> it=memory.iterator();it.hasNext();)if(t.toString().equals(it.next().optString("text")))it.remove();
   memory.add(0,o);while(memory.size()>5)memory.remove(memory.size()-1);return true;}catch(JSONException e){return false;}
 }
 public static synchronized List<JSONObject> memoryItems(){long now=System.currentTimeMillis();memory.removeIf(o->now-o.optLong("time")>=MEMORY_LIFE);return new ArrayList<>(memory);}
 public static synchronized long nextMemoryExpiry(){long best=0;for(JSONObject o:memory)best=BurnClock.earliest(best,o.optLong("time")+MEMORY_LIFE);return best;}
 public static synchronized void forgetMemory(){memory.clear();}
 /** The newest item of all, for a quick paste. */
 public synchronized JSONObject newest(){JSONArray a=everything();JSONObject best=null;for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&(best==null||o.optLong("time")>best.optLong("time")))best=o;}return best;}
 private void add(String text,String file)throws JSONException{
  JSONArray a=items(),out=new JSONArray();JSONObject o=new JSONObject();o.put("id",UUID.randomUUID().toString());o.put("text",text);o.put("file",file);o.put("time",System.currentTimeMillis());o.put("pin",false);out.put(o);
  for(int i=0;i<a.length();i++){JSONObject old=a.getJSONObject(i);if(!text.isEmpty()&&text.equals(old.optString("text"))){if(old.optBoolean("pin")){o.put("pin",true);}continue;}if(out.length()<100||old.optBoolean("pin"))out.put(old);else deleteFile(old);}
  store.put("clipboard",out);
 }
 public synchronized void pin(String id){JSONArray a=items();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&id.equals(o.optString("id")))try{o.put("pin",!o.optBoolean("pin"));}catch(Exception ignored){}}store.put("clipboard",a);}
 public synchronized void remove(String id){synchronized(ClipboardVault.class){memory.removeIf(o->id.equals(o.optString("id")));}if(id.startsWith("mem_"))return;JSONArray a=items(),out=new JSONArray();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null){if(id.equals(o.optString("id")))deleteFile(o);else out.put(o);}}store.putShredding("clipboard",out);}
 public synchronized void clear(){forgetMemory();JSONArray a=store.array("clipboard");for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)deleteFile(o);}store.clear("clipboard");}
 private void deleteFile(JSONObject o){String name=o.optString("file");if(name.startsWith("clip_")&&name.matches("[a-zA-Z0-9_.-]+"))BurnManager.shredFile(new File(MediaProvider.directory(context),name));}
 public List<String> extract(String text){LinkedHashSet<String> found=new LinkedHashSet<>();String[] patterns={"https?://[^\\s<>]+","[\\w.+-]+@[\\w.-]+\\.[A-Za-z]{2,}","(?<!\\w)(?:\\+?\\d[\\d ()-]{7,}\\d)(?!\\w)","\\b\\d+[A-Za-z]?\\s+[\\w ]{2,50}\\s(?:Road|Street|Lane|Avenue|Drive|Close|Way|Court)\\b","\\b[A-Z]{1,2}[0-9][A-Z0-9]?\\s?[0-9][A-Z]{2}\\b"};
  for(String p:patterns){Matcher m=Pattern.compile(p,Pattern.CASE_INSENSITIVE).matcher(text);while(m.find()&&found.size()<12)found.add(m.group());}return new ArrayList<>(found);
 }
}
