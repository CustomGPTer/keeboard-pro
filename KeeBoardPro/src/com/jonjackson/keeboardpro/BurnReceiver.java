// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;

import android.content.*;

/** Wakes up for burn timers, phone restarts, app updates and clock changes. Not exported: only Android and this app can reach it. */
public final class BurnReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){
        String action=intent==null?null:intent.getAction();if(action==null)return;
        PendingResult result=goAsync();
        new Thread(()->{
            try{
                Context c=context.getApplicationContext();
                if(Intent.ACTION_BOOT_COMPLETED.equals(action)&&new Prefs(c).b("burn_restart"))BurnManager.burn(c,"Phone restart");
                if(Intent.ACTION_TIME_CHANGED.equals(action)||Intent.ACTION_TIMEZONE_CHANGED.equals(action))BurnManager.clockChanged(c);
                BurnManager.check(c);
            }catch(Exception ignored){}
            finally{result.finish();}
        },"burn").start();
    }
}
