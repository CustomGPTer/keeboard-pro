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
 // Every read-and-write of the saved list holds the store's own lock: the keyboard, the settings and the burn timers each have a
 // vault object, and one must not write back a list read before another changed it.
 public ClipboardVault(Context c){context=c.getApplicationContext();store=SecureStore.get(context);prefs=new Prefs(context);}
 private long cutoff(){return prefs.b("clip_expiry_on")?System.currentTimeMillis()-prefs.n("clipboard_expiry")*60000L:Long.MIN_VALUE;}
 public JSONArray items(){synchronized(store){
  JSONArray old=store.array("clipboard"),out=new JSONArray();long cutoff=cutoff(),now=System.currentTimeMillis();
  for(int i=0;i<old.length();i++){JSONObject o=old.optJSONObject(i);if(o==null)continue;
   // Copied "in the future": the phone's clock was moved back. Count from now, or it would outlive its timer.
   if(o.optLong("time")>now+60_000)try{o.put("time",now);store.put("clipboard",old);}catch(JSONException ignored){}
   if(o.optBoolean("pin")||o.optLong("time")>=cutoff)out.put(o);else deleteFile(o);}
  if(out.length()!=old.length())store.putShredding("clipboard",out);return out;
 }}
 /** Saved items with anything held in memory first, newest first within each. */
 public JSONArray everything(){synchronized(store){JSONArray out=new JSONArray();for(JSONObject o:memoryItems())out.put(o);JSONArray a=items();for(int i=0;i<a.length();i++)out.put(a.opt(i));return out;}}
 /** The time the next unpinned item expires, or 0. */
 public long nextExpiry(){synchronized(store){if(!prefs.b("clip_expiry_on"))return 0;JSONArray a=store.array("clipboard");long best=0;int minutes=prefs.n("clipboard_expiry");for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o==null||o.optBoolean("pin"))continue;best=BurnClock.earliest(best,BurnClock.clipDue(o.optLong("time"),minutes));}return best;}}
 /** Capture for clipboard history (KeeBoard behaviour): only when history is on and the clip isn't marked sensitive. */
 public void capture(ClipData clip){if(prefs.b("clipboard_history")&&!sensitive(clip))save(clip);}
 public static boolean sensitive(ClipData clip){return clip!=null&&clip.getDescription().getExtras()!=null&&clip.getDescription().getExtras().getBoolean("android.content.extra.IS_SENSITIVE",false);}
 public static boolean empty(ClipData clip){if(clip==null||clip.getItemCount()==0)return true;ClipData.Item item=clip.getItemAt(0);return (item.getText()==null||item.getText().length()==0)&&item.getUri()==null&&item.getHtmlText()==null;}
 /** Saves a copy to the encrypted vault, every part of it. Returns true when it is safely stored (or there was nothing to store). */
 public boolean save(ClipData clip){
  if(empty(clip))return true;
  List<String> files=new ArrayList<>();try{
   StringBuilder text=new StringBuilder();List<Uri> pictures=new ArrayList<>();
   for(int i=0;i<clip.getItemCount();i++){ClipData.Item item=clip.getItemAt(i);String part=plain(item);if(!part.isEmpty()){if(text.length()>0)text.append('\n');text.append(part);continue;}
    Uri uri=item.getUri();if(uri==null){if(item.getIntent()!=null)return false;continue;}
    String mime="content".equals(uri.getScheme())?context.getContentResolver().getType(uri):null;if(mime==null||!mime.startsWith("image/"))return false;pictures.add(uri);}
   if(text.length()>20000||(text.length()==0&&pictures.isEmpty()))return false;
   for(Uri uri:pictures)files.add(MediaProvider.importUri(context,uri,"clip_"));
   synchronized(store){for(int i=files.size()-1;i>=0;i--)add("",files.get(i));if(text.length()>0)add(text.toString(),"");return store.error().isEmpty();}
  }catch(Exception e){for(String f:files)BurnManager.shredFile(new File(MediaProvider.directory(context),f));}
  return false;
 }
 /** Plain text of a copy: its text, or the words of copied HTML. */
 static String plain(ClipData.Item item){if(item.getText()!=null&&item.getText().length()>0)return item.getText().toString();if(item.getHtmlText()!=null)return android.text.Html.fromHtml(item.getHtmlText(),android.text.Html.FROM_HTML_MODE_COMPACT).toString().trim();return "";}
 /** Holds text in memory only (never written to storage) for MEMORY_LIFE. */
 public static synchronized boolean hold(ClipData clip,boolean sensitive){
  if(empty(clip))return true;StringBuilder t=new StringBuilder();for(int i=0;i<clip.getItemCount();i++){ClipData.Item item=clip.getItemAt(i);String part=plain(item);if(part.isEmpty()){if(item.getUri()!=null||item.getIntent()!=null)return false;continue;}if(t.length()>0)t.append('\n');t.append(part);}if(t.length()==0||t.length()>20000)return false;
  try{JSONObject o=new JSONObject();o.put("id","mem_"+UUID.randomUUID());o.put("text",t.toString());o.put("file","");o.put("time",System.currentTimeMillis());o.put("pin",false);o.put("memory",true);o.put("sensitive",sensitive);
   for(Iterator<JSONObject> it=memory.iterator();it.hasNext();)if(t.toString().equals(it.next().optString("text")))it.remove();
   memory.add(0,o);while(memory.size()>5)memory.remove(memory.size()-1);return true;}catch(JSONException e){return false;}
 }
 public static synchronized List<JSONObject> memoryItems(){long now=System.currentTimeMillis();memory.removeIf(o->now-o.optLong("time")>=MEMORY_LIFE);return new ArrayList<>(memory);}
 public static synchronized long nextMemoryExpiry(){long best=0;for(JSONObject o:memory)best=BurnClock.earliest(best,o.optLong("time")+MEMORY_LIFE);return best;}
 public static synchronized void forgetMemory(){memory.clear();}
 /** The newest item of all, for a quick paste. */
 public JSONObject newest(){JSONArray a=everything();JSONObject best=null;for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&(best==null||o.optLong("time")>best.optLong("time")))best=o;}return best;}
 private void add(String text,String file)throws JSONException{
  JSONArray a=items(),out=new JSONArray();JSONObject o=new JSONObject();o.put("id",UUID.randomUUID().toString());o.put("text",text);o.put("file",file);o.put("time",System.currentTimeMillis());o.put("pin",false);out.put(o);
  for(int i=0;i<a.length();i++){JSONObject old=a.getJSONObject(i);if(!text.isEmpty()&&text.equals(old.optString("text"))){if(old.optBoolean("pin")){o.put("pin",true);}continue;}if(out.length()<100||old.optBoolean("pin"))out.put(old);else deleteFile(old);}
  store.put("clipboard",out);
 }
 public void pin(String id){synchronized(store){JSONArray a=items();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&id.equals(o.optString("id")))try{o.put("pin",!o.optBoolean("pin"));}catch(Exception ignored){}}store.put("clipboard",a);}}
 public void remove(String id){synchronized(store){synchronized(ClipboardVault.class){memory.removeIf(o->id.equals(o.optString("id")));}if(id.startsWith("mem_"))return;JSONArray a=items(),out=new JSONArray();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null){if(id.equals(o.optString("id")))deleteFile(o);else out.put(o);}}store.putShredding("clipboard",out);}}
 /** Copied pictures only: Burn > Imported pictures and GIFs, when Clipboard itself isn't ticked. */
 public void removePictures(){synchronized(store){JSONArray a=store.array("clipboard"),out=new JSONArray();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;if(o.optString("file").isEmpty())out.put(o);else deleteFile(o);}if(out.length()!=a.length())store.putShredding("clipboard",out);}}
 public void clear(){synchronized(store){forgetMemory();JSONArray a=store.array("clipboard");for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null)deleteFile(o);}store.clear("clipboard");}}
 private void deleteFile(JSONObject o){String name=o.optString("file");if(name.startsWith("clip_")&&name.matches("[a-zA-Z0-9_.-]+"))BurnManager.shredFile(new File(MediaProvider.directory(context),name));}
 public List<String> extract(String text){LinkedHashSet<String> found=new LinkedHashSet<>();String[] patterns={"https?://[^\\s<>]+","(?<![\\w.+-])[\\w.+-]{1,64}@[\\w.-]+\\.[A-Za-z]{2,}","(?<!\\w)(?:\\+?\\d[\\d ()-]{7,}\\d)(?!\\w)","\\b\\d+[A-Za-z]?\\s+[\\w ]{2,50}\\s(?:Road|Street|Lane|Avenue|Drive|Close|Way|Court)\\b","\\b[A-Z]{1,2}[0-9][A-Z0-9]?\\s?[0-9][A-Z]{2}\\b"};
  for(String p:patterns){Matcher m=Pattern.compile(p,Pattern.CASE_INSENSITIVE).matcher(text);while(m.find()&&found.size()<12)found.add(m.group());}return new ArrayList<>(found);
 }
}
