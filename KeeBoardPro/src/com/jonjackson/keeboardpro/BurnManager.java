// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.*;
import android.provider.Settings;
import java.io.*;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.*;

/** Burn timers: what is destroyed, when, and the record of the last burn. All work is on this phone. */
public final class BurnManager {
    private BurnManager(){}
    public static final String ACTION_CHECK="com.jonjackson.keeboardpro.BURN_CHECK";

    /** What can burn: preference key, label. Ticked by default except settings. */
    public static final String[][] SCOPE={
        {"burn_clipboard","Clipboard","Every copied item, pinned items too, and anything held in memory"},
        {"burn_words","Personal words","Words you added to the dictionary, learned words and your learned aim"},
        {"burn_shortcuts","Text shortcuts","Your reusable text snippets"},
        {"burn_emoji","Emoji history","Recent and favourite emojis"},
        {"burn_media","Imported pictures and GIFs","Pictures and GIFs you added, and copied images"},
        {"burn_settings","Settings, theme and background","Keyboard look and typing settings. Burn, privacy and lock settings are kept"}};

    /** Settings that a settings burn never resets, so a burn can't switch off future burns or the lock. */
    public static final Set<String> KEPT=new HashSet<>(Arrays.asList(
        "burn_clipboard","burn_words","burn_shortcuts","burn_emoji","burn_media","burn_settings",
        "clip_expiry_on","clipboard_expiry","burn_inactivity","inactivity_minutes","burn_repeat","repeat_mode","repeat_minutes","repeat_time",
        "burn_panic","burn_restart","burn_switch","burn_wrong_pin","lock_on","lock_fingerprint",
        "private_clipboard","private_grace","private_grace_seconds","clipboard_history"));

    public static SharedPreferences state(Context c){return c.getSharedPreferences("keeboardpro_state",Context.MODE_PRIVATE);}

    /** Destroys everything ticked in Burn. Returns a short description of what went. */
    public static synchronized String burn(Context context,String reason){return burn(context,reason,ticked(new Prefs(context)));}

    public static List<String> ticked(Prefs prefs){List<String> out=new ArrayList<>();for(String[] s:SCOPE)if(prefs.b(s[0]))out.add(s[0]);return out;}

    public static synchronized String burn(Context context,String reason,Collection<String> scope){
        Context c=context.getApplicationContext();Prefs prefs=new Prefs(c);SecureStore store=SecureStore.get(c);
        List<String> keys=new ArrayList<>();List<String> names=new ArrayList<>();
        for(String[] s:SCOPE)if(scope.contains(s[0]))names.add(s[1]);
        if(scope.contains("burn_clipboard")){keys.add("clipboard");ClipboardVault.forgetMemory();deleteFiles(c,"clip_");wipeSystemClipboard(c);}
        if(scope.contains("burn_words")){keys.add("words");keys.addAll(SecureStore.LEARNING);Prefs.aim(c).edit().clear().commit();}
        if(scope.contains("burn_shortcuts"))keys.add("shortcuts");
        if(scope.contains("burn_emoji")){keys.add("emoji_recent");keys.add("emoji_favourites");}
        if(scope.contains("burn_media")){deleteFiles(c,"user_");if(!scope.contains("burn_clipboard"))new ClipboardVault(c).removePictures();deleteFiles(c,"clip_");}
        boolean all=scope.contains("burn_clipboard")&&scope.contains("burn_words")&&scope.contains("burn_shortcuts")&&scope.contains("burn_emoji");
        if(!keys.isEmpty()||all)store.shred(keys,all);
        if(scope.contains("burn_settings")){
            SharedPreferences.Editor e=prefs.p.edit();for(String k:new ArrayList<>(prefs.p.getAll().keySet()))if(!KEPT.contains(k))e.remove(k);e.commit();
            shredFile(new File(c.getFilesDir(),"background.img"));
        }
        String what=names.isEmpty()?"Nothing was ticked":String.join(", ",names);
        state(c).edit().putLong("last_burn_time",System.currentTimeMillis()).putString("last_burn_reason",reason).putString("last_burn_what",what).commit();
        KeeBoardService s=KeeBoardService.currentInstance();if(s!=null)s.afterBurn();
        schedule(c);return what;
    }

    /** "Never" or "16 Dec 2026, 10:42 · Inactivity · Clipboard, Personal words". */
    public static String lastBurn(Context c){SharedPreferences st=state(c);long t=st.getLong("last_burn_time",0);if(t==0)return "Never";
        return new SimpleDateFormat("d MMM yyyy, HH:mm",Locale.UK).format(new Date(t))+" · "+st.getString("last_burn_reason","")+"\n"+st.getString("last_burn_what","");}

    /** Records keyboard use for the inactivity timer. */
    public static void used(Context c){state(c).edit().putLong("last_used",System.currentTimeMillis()).apply();if(new Prefs(c).b("burn_inactivity"))schedule(c);}

    /** Call after any burn setting changes: starts or moves timers. */
    public static void settingsChanged(Context c){settingsChanged(c,true);}
    /** repeatChanged: the repeating timer itself was changed, so its next run is worked out again from now. */
    public static void settingsChanged(Context c,boolean repeatChanged){
        Prefs prefs=new Prefs(c);SharedPreferences st=state(c);SharedPreferences.Editor e=st.edit();long now=System.currentTimeMillis();
        // Counted from now: a shorter time chosen here must not burn at once because the keyboard was last open a while ago.
        if(prefs.b("burn_inactivity"))e.putLong("last_used",now);
        if(!prefs.b("burn_repeat"))e.remove("repeat_due");else if(repeatChanged||st.getLong("repeat_due",0)==0)e.putLong("repeat_due",firstRepeat(prefs,now));
        e.commit();schedule(c);
    }

    private static long firstRepeat(Prefs prefs,long now){return "daily".equals(prefs.s("repeat_mode"))?BurnClock.nextDaily(now,prefs.n("repeat_time"),TimeZone.getDefault()):now+prefs.n("repeat_minutes")*BurnClock.MINUTE;}

    /** The phone's clock or time zone changed: a daily burn moves to the new local time. Interval timers keep their rhythm. A clock moved back puts nothing off. */
    public static void clockChanged(Context c){Prefs prefs=new Prefs(c);long now=System.currentTimeMillis();if(state(c).getLong("last_used",0)>now)state(c).edit().putLong("last_used",now).commit();
        if(prefs.b("burn_repeat")&&"interval".equals(prefs.s("repeat_mode"))&&repeatDue(c)>0)state(c).edit().putLong("repeat_due",BurnClock.intervalAfterClockChange(repeatDue(c),now,prefs.n("repeat_minutes"))).commit();
        if(prefs.b("burn_repeat")&&"daily".equals(prefs.s("repeat_mode")))state(c).edit().putLong("repeat_due",BurnClock.dailyAfterClockChange(repeatDue(c),System.currentTimeMillis(),prefs.n("repeat_time"),TimeZone.getDefault())).commit();}

    public static long repeatDue(Context c){return state(c).getLong("repeat_due",0);}

    /** Runs every timer that is due. Called by the alarm, at start-up and before the keyboard shows anything.
     *  A timer is only marked as done once its burn has finished, so one cut short (app closed, battery out) runs again. */
    public static synchronized void check(Context context){
        Context c=context.getApplicationContext();Prefs prefs=new Prefs(c);SharedPreferences st=state(c);long now=System.currentTimeMillis();
        if(prefs.b("burn_switch")&&st.getBoolean("ime_selected",false)&&!selected(c)){burn(c,"Keyboard switched");st.edit().putBoolean("ime_selected",false).commit();}
        if(prefs.b("burn_inactivity")){long due=BurnClock.inactivityDue(st.getLong("last_used",0),prefs.n("inactivity_minutes"));if(BurnClock.isDue(due,now)){burn(c,"Inactivity");st.edit().putLong("last_used",now).commit();}}
        if(prefs.b("burn_repeat")){long due=st.getLong("repeat_due",0);if(due==0){st.edit().putLong("repeat_due",firstRepeat(prefs,now)).commit();}
            else if(BurnClock.isDue(due,now)){long next="daily".equals(prefs.s("repeat_mode"))?BurnClock.nextDaily(now,prefs.n("repeat_time"),TimeZone.getDefault()):BurnClock.nextInterval(due,prefs.n("repeat_minutes"),now);burn(c,"Schedule");st.edit().putLong("repeat_due",next).commit();}}
        ClipboardVault.memoryItems();new ClipboardVault(c).items();
        schedule(c);
    }

    /** Sets one inexact alarm for the next thing due. No exact-alarm permission is used, so Android may run it a little late; check() also runs whenever the keyboard opens. */
    public static synchronized void schedule(Context context){
        Context c=context.getApplicationContext();Prefs prefs=new Prefs(c);SharedPreferences st=state(c);
        long clip=prefs.b("clip_expiry_on")?new ClipboardVault(c).nextExpiry():0;
        long idle=prefs.b("burn_inactivity")?BurnClock.inactivityDue(st.getLong("last_used",0),prefs.n("inactivity_minutes")):0;
        long rep=prefs.b("burn_repeat")?st.getLong("repeat_due",0):0;
        long when=BurnClock.earliest(clip,ClipboardVault.nextMemoryExpiry(),idle,rep);
        AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi=PendingIntent.getBroadcast(c,7,new Intent(c,BurnReceiver.class).setAction(ACTION_CHECK),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        if(am==null)return;am.cancel(pi);
        if(when>0)am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,Math.max(when,System.currentTimeMillis()+1000),pi);
    }

    /** Android can shut the keyboard down a moment before it records the new keyboard: look again in a few seconds. */
    public static void checkSoon(Context context){Context c=context.getApplicationContext();AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);if(am==null)return;
        PendingIntent pi=PendingIntent.getBroadcast(c,8,new Intent(c,BurnReceiver.class).setAction(ACTION_CHECK),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+5000,pi);}
    public static boolean selected(Context c){String id=Settings.Secure.getString(c.getContentResolver(),Settings.Secure.DEFAULT_INPUT_METHOD);return id!=null&&id.startsWith(c.getPackageName()+"/");}

    private static void wipeSystemClipboard(Context c){try{ClipboardManager m=(ClipboardManager)c.getSystemService(Context.CLIPBOARD_SERVICE);if(m!=null&&m.hasPrimaryClip())m.clearPrimaryClip();}catch(Exception ignored){}}

    private static void deleteFiles(Context c,String prefix){File[] files=MediaProvider.directory(c).listFiles();if(files!=null)for(File f:files)if(f.getName().startsWith(prefix))shredFile(f);}

    /** Overwrites a file with random bytes before deleting it. Flash storage may still keep old blocks; this makes recovery much harder, not impossible. */
    public static void shredFile(File f){
        if(f==null||!f.isFile())return;
        try(RandomAccessFile r=new RandomAccessFile(f,"rws")){long len=r.length();byte[] b=new byte[8192];SecureRandom rnd=new SecureRandom();for(long done=0;done<len;done+=b.length){rnd.nextBytes(b);r.write(b,0,(int)Math.min(b.length,len-done));}}catch(IOException ignored){}
        f.delete();
    }
}
