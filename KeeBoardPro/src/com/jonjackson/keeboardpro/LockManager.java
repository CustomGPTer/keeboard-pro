// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;

import android.content.*;
import java.security.*;
import java.security.spec.KeySpec;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Optional PIN (with fingerprint) lock for the clipboard panel and the Clipboard, Burn, Privacy and Backup settings. */
public final class LockManager {
    private LockManager(){}
    public static final int MAX_FAILS=5;
    /** Unlocked inside the keyboard until it hides. */
    private static volatile boolean keyboardUnlocked;
    /** A fingerprint unlock made outside the keyboard, valid for a short moment so the keyboard can pick it up. */
    private static volatile long fingerprintGrant;

    public static boolean enabled(Context c){return new Prefs(c).b("lock_on")&&BurnManager.state(c).contains("lock_hash");}
    public static boolean fingerprint(Context c){return new Prefs(c).b("lock_fingerprint");}
    public static boolean keyboardLocked(Context c){return enabled(c)&&!keyboardUnlocked;}
    /** True once, right after a fingerprint unlock made for the keyboard. */
    public static boolean consumeGrant(){boolean ok=fingerprintGrant>System.currentTimeMillis();fingerprintGrant=0;return ok;}
    public static void relockKeyboard(){keyboardUnlocked=false;}
    public static void unlockKeyboard(){keyboardUnlocked=true;}
    public static void grantFingerprint(){fingerprintGrant=System.currentTimeMillis()+30_000L;}

    public static boolean validPin(String pin){return pin!=null&&pin.matches("\\d{4,12}");}

    public static void setPin(Context c,String pin){
        byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);
        BurnManager.state(c).edit().putString("lock_salt",hex(salt)).putString("lock_hash",hex(hash(pin,salt))).putInt("lock_fails",0).putLong("lock_until",0).commit();
        new Prefs(c).put("lock_on",true);
    }
    public static void remove(Context c){BurnManager.state(c).edit().remove("lock_salt").remove("lock_hash").remove("lock_fails").remove("lock_until").commit();new Prefs(c).put("lock_on",false);keyboardUnlocked=false;}

    /** Milliseconds the user must wait before another try, after repeated wrong PINs (when burn-after-wrong-PINs is off). */
    public static long waitLeft(Context c){return Math.max(0,BurnManager.state(c).getLong("lock_until",0)-System.currentTimeMillis());}
    public static int fails(Context c){return BurnManager.state(c).getInt("lock_fails",0);}

    public enum Result{OK,WRONG,WAIT,BURNED}

    /** Checks a PIN. Five wrong tries in a row burn (if that option is on) or make the user wait 30 seconds, doubling each time. */
    public static synchronized Result check(Context c,String pin){
        SharedPreferences st=BurnManager.state(c);
        if(waitLeft(c)>0)return Result.WAIT;
        byte[] salt=unhex(st.getString("lock_salt",""));byte[] want=unhex(st.getString("lock_hash",""));
        if(pin!=null&&salt.length>0&&MessageDigest.isEqual(want,hash(pin,salt))){st.edit().putInt("lock_fails",0).putInt("lock_rounds",0).commit();return Result.OK;}
        int fails=st.getInt("lock_fails",0)+1;
        if(fails>=MAX_FAILS){
            if(new Prefs(c).b("burn_wrong_pin")){st.edit().putInt("lock_fails",0).commit();BurnManager.burn(c,"Wrong PIN "+MAX_FAILS+" times");return Result.BURNED;}
            int rounds=st.getInt("lock_rounds",0);long wait=30_000L<<Math.min(rounds,6);
            st.edit().putInt("lock_fails",0).putInt("lock_rounds",rounds+1).putLong("lock_until",System.currentTimeMillis()+wait).commit();return Result.WAIT;
        }
        st.edit().putInt("lock_fails",fails).commit();return Result.WRONG;
    }

    /** Forgotten PIN: every personal item is burned (whatever is ticked), then the lock is removed. */
    public static void forgot(Context c){
        java.util.List<String> scope=new java.util.ArrayList<>(java.util.Arrays.asList("burn_clipboard","burn_words","burn_shortcuts","burn_emoji","burn_media"));
        if(new Prefs(c).b("burn_settings"))scope.add("burn_settings");
        BurnManager.burn(c,"Forgotten PIN",scope);remove(c);
    }

    private static byte[] hash(String pin,byte[] salt){
        try{KeySpec spec=new PBEKeySpec(pin.toCharArray(),salt,120_000,256);return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    private static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format("%02x",x));return s.toString();}
    private static byte[] unhex(String s){if(s==null||s.length()%2!=0)return new byte[0];byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(2*i,2*i+2),16);return b;}
}
