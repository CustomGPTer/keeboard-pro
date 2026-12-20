// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;

import android.app.Activity;
import android.hardware.biometrics.BiometricPrompt;
import android.os.*;

/** Shows Android's fingerprint prompt for the keyboard (a keyboard can't show it itself), then closes. */
public final class UnlockActivity extends Activity {
    private CancellationSignal cancel;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        if(!LockManager.enabled(this)){finish();return;}
        cancel=new CancellationSignal();
        prompt(this,cancel,()->{LockManager.grantFingerprint();finish();},this::finish);
    }
    @Override protected void onDestroy(){if(cancel!=null)cancel.cancel();super.onDestroy();}

    /** Fingerprint (or face, where the phone offers it as strong enough) prompt. onFail runs on cancel or error. */
    public static void prompt(Activity a,CancellationSignal cancel,Runnable onOk,Runnable onFail){
        try{
            BiometricPrompt.Builder b=new BiometricPrompt.Builder(a).setTitle("Unlock KeeBoard Pro").setSubtitle("Clipboard and privacy settings");
            if(Build.VERSION.SDK_INT>=30)b.setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK);
            b.setNegativeButton("Use PIN",a.getMainExecutor(),(d,w)->onFail.run());
            b.build().authenticate(cancel,a.getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){
                @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r){onOk.run();}
                @Override public void onAuthenticationError(int code,CharSequence msg){onFail.run();}
            });
        }catch(Exception e){onFail.run();}
    }
}
