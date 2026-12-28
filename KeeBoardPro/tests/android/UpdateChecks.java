// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro.validation;
import android.app.*;
import android.content.*;
import android.os.*;
import com.jonjackson.keeboardpro.*;
import java.util.*;
import org.json.*;

/** What an update has to keep. Run with -e mode save on the old version, install the new one over it, then run with -e mode read. */
public final class UpdateChecks extends Instrumentation {
 private String mode;
 @Override public void onCreate(Bundle b){super.onCreate(b);mode=b==null?"read":b.getString("mode","read");start();}
 @Override public void onStart(){StringBuilder r=new StringBuilder();Context c=getTargetContext();SecureStore s=SecureStore.get(c);Prefs p=new Prefs(c);
  try{
   if(mode.equals("save")){s.reset();for(String w:new String[]{"Ebrora","Zoë","O'Rourke"})s.addWord(w);
    s.put("shortcuts",new JSONArray().put(new JSONObject().put("key","omw").put("text","On my way")));
    long now=System.currentTimeMillis();JSONArray a=new JSONArray();a.put(new JSONObject().put("id","a").put("text","pinned £5 😀").put("file","").put("time",now-86400_000L*20).put("pin",true));a.put(new JSONObject().put("id","b").put("text","recent").put("file","").put("time",now).put("pin",false));s.put("clipboard",a);
    s.remember("emoji_recent","😀",30);s.toggleFavourite("🎉");p.put("height",300);p.put("appearance","light");p.put("clipboard_history",true);p.put("clipboard_expiry",1440);p.put("autocorrect",false);p.p.edit().commit();r.append("SAVED ").append(s.error());}
   else{Map<String,Object> want=new LinkedHashMap<>();
    want.put("words",s.words().toString().equals("[Ebrora, Zoë, O'Rourke]"));want.put("shortcut",s.array("shortcuts").toString().contains("On my way"));
    JSONArray a=new ClipboardVault(c).items();want.put("clips",a.length()==2&&a.getJSONObject(0).getString("text").equals("pinned £5 😀")&&a.getJSONObject(0).getBoolean("pin"));
    want.put("recent emoji",s.array("emoji_recent").toString().contains("😀"));want.put("favourite emoji",s.array("emoji_favourites").toString().contains("🎉"));
    want.put("settings",p.n("height")==300&&p.s("appearance").equals("light")&&p.b("clipboard_history")&&p.n("clipboard_expiry")==1440&&!p.b("autocorrect"));want.put("no error",s.error().isEmpty());
    for(Map.Entry<String,Object> e:want.entrySet())r.append(Boolean.TRUE.equals(e.getValue())?"PASS ":"FAIL ").append(e.getKey()).append('\n');}
  }catch(Throwable e){r.append("ERROR ").append(e);}
  Bundle b=new Bundle();b.putString("stream","\n"+r+"\n");finish(Activity.RESULT_OK,b);
 }
}
