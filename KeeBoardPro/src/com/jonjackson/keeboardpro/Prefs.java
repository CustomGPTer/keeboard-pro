// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import android.content.*;
import org.json.*;
import java.util.*;
public final class Prefs {
    /** Theme presets: name, appearance, background, keys, key text, accent. */
    public static final String[][] PRESETS={
        {"Dark","dark","#202124","#37383A","#E5E5E5","#A8C7FA"},
        {"Light","light","#202124","#37383A","#E5E5E5","#A8C7FA"},
        {"Torus","dark","#070E1B","#16233A","#E8EEF8","#7FB2FF"},
        {"Torus Pro","dark","#000000","#1C1C1E","#F2F2F2","#F6CB52"},
        {"Midnight","dark","#0D0D17","#1F1F30","#E4E4F0","#B9AEFF"},
        {"Slate","dark","#263238","#37474F","#ECEFF1","#80CBC4"},
        {"Forest","dark","#13201A","#23362C","#E3EFE6","#8FD5A6"},
        {"Ocean","dark","#0A2230","#133749","#E1F2F8","#7FD3F0"}};
    public boolean presetInUse(String[] t){return s("appearance").equals(t[1])&&(t[1].equals("light")||(s("background").equalsIgnoreCase(t[2])&&s("key_colour").equalsIgnoreCase(t[3])&&s("text_colour").equalsIgnoreCase(t[4])&&s("accent").equalsIgnoreCase(t[5])));}
    public void applyPreset(String[] t){p.edit().putString("appearance",t[1]).putString("background",t[2]).putString("key_colour",t[3]).putString("text_colour",t[4]).putString("accent",t[5]).apply();}
    public final SharedPreferences p;
    public Prefs(Context c){p=c.getSharedPreferences("keeboard",Context.MODE_PRIVATE);}
    /** Learned aim: two averages and a count per letter for each layout. Never exported, backed up or mixed with the settings. */
    public static SharedPreferences aim(Context c){return c.getSharedPreferences("aim",Context.MODE_PRIVATE);}
    public boolean b(String k){return p.getBoolean(k,DEFAULT_ON.contains(k));}
    public int n(String k){return p.getInt(k,defaultInt(k));}
    public String s(String k){return p.getString(k,defaultString(k));}
    public void put(String k,boolean v){p.edit().putBoolean(k,v).apply();}
    public void put(String k,int v){p.edit().putInt(k,v).apply();}
    public void put(String k,String v){p.edit().putString(k,v).apply();}
    public static final Set<String> DEFAULT_ON=new HashSet<>(Arrays.asList("autocorrect","number_row","emoji_key","comma_key","period_key","auto_caps","spellcheck","suggestions","word_suggestions","next_words","emoji_suggestions","double_space","tidy_spaces","learn_aim","apostrophe_switch","haptic","popup","voice","clipboard_extract","grammar","space_cursor","delete_swipe","burn_clipboard","burn_words","burn_shortcuts","burn_emoji","burn_media","clip_expiry_on","lock_fingerprint"));
    public static int defaultInt(String k){switch(k){case "height":return 265;case "key_height":return 85;case "landscape_height":return 205;case "font_size":return 23;case "emoji_size":return 29;case "longpress":return 300;case "haptic_strength":return 16;case "clipboard_expiry":return 60;case "inactivity_minutes":return 1440;case "repeat_minutes":return 1440;case "repeat_time":return 180;case "private_grace_seconds":return 10;case "key_spacing":return 4;case "floating_width":return 82;case "float_offset":return 40;case "glide_sensitivity":return 50;case "font":return 0;default:return 0;}}
    public static String defaultString(String k){switch(k){case "language":return "en_GB";case "autofill":return "forms";case "repeat_mode":return "daily";case "appearance":return "dark";case "settings_theme":return "system";case "layout":return "standard";case "accent":return "#A8C7FA";case "background":return "#202124";case "key_colour":return "#37383A";case "text_colour":return "#E5E5E5";case "symbols":return "£ € $ ° @ # & % + = / ( ) [ ] { } < > _ - : ; ! ? \\ | ~ ^ * • … ✓ ✗ → ← ↑ ↓ × ÷ ± ≈ ≠ ≤ ≥ © ® ™";default:return "";}}
    public JSONObject exportSettings()throws JSONException{JSONObject j=new JSONObject();for(Map.Entry<String,?> e:p.getAll().entrySet())if(!e.getKey().startsWith("temp_"))j.put(e.getKey(),e.getValue());return j;}
    public static JSONObject validateSettings(JSONObject j)throws JSONException{
        Set<String> bools=new HashSet<>(DEFAULT_ON);bools.addAll(Arrays.asList("learn_words","autocorrect","next_words","clipboard_history","glide","sound","flick","auto_space_punctuation","symbols_long","filter_offensive","private_clipboard","private_grace","burn_settings","burn_inactivity","burn_repeat","burn_panic","burn_restart","burn_switch","burn_wrong_pin"));
        String[] ints={"height","landscape_height","font_size","emoji_size","longpress","haptic_strength","clipboard_expiry","key_spacing","floating_width","float_offset","glide_sensitivity","font","inactivity_minutes","repeat_minutes","repeat_time","private_grace_seconds","key_height"};
        int[] lows={180,130,14,20,150,1,1,0,60,0,0,0,1,5,0,1,70},highs={420,330,38,54,800,50,BurnClock.MAX_MINUTES,10,100,100,100,3,BurnClock.MAX_MINUTES,BurnClock.MAX_MINUTES,1439,60,120};
        Set<String> strings=new HashSet<>(Arrays.asList("autofill","repeat_mode","language","appearance","settings_theme","layout","accent","background","key_colour","text_colour","symbols"));
        JSONObject out=new JSONObject();
        for(Iterator<String> it=j.keys();it.hasNext();){String k=it.next();Object v=j.get(k);
            if(bools.contains(k)){if(!(v instanceof Boolean))throw new JSONException("Invalid boolean setting: "+k);out.put(k,v);}
            else if(Arrays.asList(ints).contains(k)){if(!(v instanceof Number))throw new JSONException("Invalid numeric setting: "+k);int i=Arrays.asList(ints).indexOf(k);out.put(k,Math.max(lows[i],Math.min(highs[i],((Number)v).intValue())));}
            else if(strings.contains(k)){if(!(v instanceof String)||((String)v).length()>10000)throw new JSONException("Invalid text setting: "+k);String text=(String)v;
                if(k.equals("repeat_mode")&&!Arrays.asList("daily","interval").contains(text))throw new JSONException("Unsupported repeat");
                if(k.equals("autofill")&&!Arrays.asList("forms","everywhere","off").contains(text))throw new JSONException("Unsupported autofill setting");
                if(k.equals("language")&&!Arrays.asList("en_GB","en_US").contains(text))throw new JSONException("Unsupported dictionary");
                if(k.equals("appearance")&&!Arrays.asList("dark","light","system").contains(text))throw new JSONException("Unsupported appearance");
                if(k.equals("settings_theme")&&!Arrays.asList("dark","light","system").contains(text))throw new JSONException("Unsupported settings theme");
                if(k.equals("layout")&&!Arrays.asList("standard","left","right","floating","split").contains(text))throw new JSONException("Unsupported layout");
                if(Arrays.asList("accent","background","key_colour","text_colour").contains(k))try{android.graphics.Color.parseColor(text);}catch(IllegalArgumentException e){throw new JSONException("Invalid colour");}
                out.put(k,text);
            }
        }return out;
    }
    public void importSettings(JSONObject j)throws JSONException{
        JSONObject validated=validateSettings(j);SharedPreferences.Editor e=p.edit();for(Iterator<String> it=validated.keys();it.hasNext();){String k=it.next();Object v=validated.get(k);if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);else if(v instanceof Number)e.putInt(k,((Number)v).intValue());else e.putString(k,(String)v);}e.apply();
    }
    private void clamp(String k,int lo,int hi){if(p.contains(k))put(k,Math.max(lo,Math.min(hi,n(k))));}
}
