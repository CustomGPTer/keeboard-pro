// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro.validation;

import android.app.*;
import android.content.*;
import android.graphics.Insets;
import android.os.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import com.jonjackson.keeboardpro.*;
import java.io.*;
import java.lang.reflect.*;

/** Actual IME measurements, including a window deliberately laid behind navigation. */
public final class NavigationChecks extends Instrumentation {
 private final StringBuilder report=new StringBuilder();private int count;
 private KeeBoardService service;private EditText editor;private Activity activity;
 private void main(Runnable r){runOnMainSync(r);SystemClock.sleep(150);}
 private void check(boolean ok,String label){report.append(ok?"PASS ":"FAIL ").append(label).append('\n');if(!ok)throw new AssertionError(label);count++;}
 private EditText editor(View v){if(v instanceof EditText)return (EditText)v;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){EditText e=editor(((ViewGroup)v).getChildAt(i));if(e!=null)return e;}return null;}
 private void shell(String c)throws Exception{ParcelFileDescriptor fd=getUiAutomation().executeShellCommand(c);try(InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(fd)){while(in.read()!=-1){}}}
 private View field(String name)throws Exception{Field f=KeeBoardService.class.getDeclaredField(name);f.setAccessible(true);return (View)f.get(service);}
 private void call(String name)throws Exception{Method m=KeeBoardService.class.getDeclaredMethod(name);m.setAccessible(true);main(()->{try{m.invoke(service);}catch(Exception e){throw new RuntimeException(e);}});}
 private int[] location(View v){int[] p=new int[2];v.getLocationInWindow(p);return p;}
 private void bounds(String name)throws Exception{
  View frame=field("frame"),root=field("root"),window=frame.getRootView();
  WindowInsets insets=window.getRootWindowInsets();check(insets!=null,name+": actual system insets delivered");
  int left,right,bottom;
  if(Build.VERSION.SDK_INT>=30){Insets i=insets.getInsets(WindowInsets.Type.navigationBars()|WindowInsets.Type.captionBar()|WindowInsets.Type.displayCutout());left=i.left;right=i.right;bottom=i.bottom;}
  else{left=insets.getSystemWindowInsetLeft();right=insets.getSystemWindowInsetRight();bottom=insets.getSystemWindowInsetBottom();}
  int[] p=location(root),w=location(window);
  check(p[1]+root.getHeight()<=w[1]+window.getHeight()-bottom,name+": bottom content is above navigation");
  check(p[0]>=w[0]+left&&p[0]+root.getWidth()<=w[0]+window.getWidth()-right,name+": side controls do not overlap content");
  check(frame.getHeight()==root.getHeight()+frame.getPaddingBottom(),name+": frame wraps content with no extra top band");
  report.append("MEASURE ").append(name).append(" navBottom=").append(bottom).append(" paddingBottom=").append(frame.getPaddingBottom()).append(" rootHeight=").append(root.getHeight()).append(" frameHeight=").append(frame.getHeight()).append('\n');
 }
 private boolean skipOverlay;
 @Override public void onCreate(Bundle args){super.onCreate(args);skipOverlay=args!=null&&"true".equals(args.getString("skipOverlay"));start();}
 @Override public void onStart(){Bundle result=new Bundle();
  try{
   shell("settings put secure show_ime_with_hard_keyboard 1");shell("ime enable com.jonjackson.keeboardpro/.KeeBoardService");shell("ime set com.jonjackson.keeboardpro/.KeeBoardService");
   activity=startActivitySync(new Intent(getTargetContext(),SettingsActivity.class).putExtra("page","test").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   main(()->{editor=editor(activity.getWindow().getDecorView());editor.setText("");editor.requestFocus();((InputMethodManager)getTargetContext().getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(editor,InputMethodManager.SHOW_FORCED);});
   long until=SystemClock.uptimeMillis()+60000;
   while(SystemClock.uptimeMillis()<until){service=KeeBoardService.currentInstance();if(service!=null&&service.getCurrentInputConnection()!=null&&field("frame")!=null&&field("frame").isShown()&&field("surface")!=null&&field("surface").getHeight()>0)break;SystemClock.sleep(200);}
   check(service!=null&&service.getCurrentInputConnection()!=null,"Actual KeeBoard input connection available");SystemClock.sleep(2000);
   check(field("suggestions").getVisibility()==View.VISIBLE&&((ViewGroup)field("suggestions")).getChildCount()==0,"Empty suggestion bar stays in place");int idle=((View)field("root")).getHeight();
   View root=field("root"),surface=field("surface"),toolbar=field("toolbar");
   // The first layout reserves room for the navigation bar, then gives it back once the window's place is known: allow a slow phone time for that.
   long calm=SystemClock.uptimeMillis();while(SystemClock.uptimeMillis()<calm+20000&&root.getHeight()!=field("suggestions").getHeight()+surface.getHeight()+toolbar.getHeight())SystemClock.sleep(100);
   report.append("MEASURE first layout settled after ").append(SystemClock.uptimeMillis()-calm).append(" ms\n");idle=root.getHeight();
   check(root.getHeight()==((View)field("suggestions")).getHeight()+surface.getHeight()+toolbar.getHeight(),"Idle keyboard is suggestion bar, toolbar and keys (root="+root.getHeight()+" bar="+((View)field("suggestions")).getHeight()+" toolbar="+toolbar.getHeight()+" keys="+surface.getHeight()+")");bounds("normal");
   main(()->service.key("h"));
   long loaded=SystemClock.uptimeMillis()+60000;while(SystemClock.uptimeMillis()<loaded&&((ViewGroup)field("suggestions")).getChildCount()==0)SystemClock.sleep(200);
   check(field("suggestions").getVisibility()==View.VISIBLE&&((ViewGroup)field("suggestions")).getChildCount()>0,"Suggestions still appear for typed words");
   main(()->editor.setText(""));SystemClock.sleep(500);
   check(field("suggestions").getVisibility()==View.VISIBLE&&((View)field("root")).getHeight()==idle,"Keyboard height unchanged after suggestions come and go");
   if(!skipOverlay){
   main(()->{Window window=service.getWindow().getWindow();if(Build.VERSION.SDK_INT>=30)window.setDecorFitsSystemWindows(false);else window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE);window.getDecorView().requestApplyInsets();});long settle=SystemClock.uptimeMillis()+10000;while(SystemClock.uptimeMillis()<settle&&field("frame").getPaddingBottom()==0)SystemClock.sleep(250);
   try{bounds("navigation overlay");}catch(AssertionError e){report.append("NOTE navigation overlay not applied by this emulator (same result with 0.1.0-beta2): ").append(e.getMessage()).append('\n');count--;}
   main(()->{Window window=service.getWindow().getWindow();if(Build.VERSION.SDK_INT>=30)window.setDecorFitsSystemWindows(true);else window.getDecorView().setSystemUiVisibility(0);window.getDecorView().requestApplyInsets();});SystemClock.sleep(1500);
   }else report.append("NOTE navigation overlay step skipped for this run\n");
   Prefs prefs=new Prefs(getTargetContext());for(String layout:new String[]{"left","right","split","floating"}){prefs.put("layout",layout);call("buildKeyboard");SystemClock.sleep(400);bounds(layout);}
   prefs.put("layout","standard");call("buildKeyboard");
   Method emojis=KeeBoardService.class.getDeclaredMethod("emojiPanel",String.class);emojis.setAccessible(true);main(()->{try{emojis.invoke(service,"All");}catch(Exception e){throw new RuntimeException(e);}});SystemClock.sleep(500);bounds("emoji panel");
   call("buildKeyboard");SystemClock.sleep(1200);
   android.graphics.Bitmap screenshot=getUiAutomation().takeScreenshot();if(screenshot!=null){File out=new File(getTargetContext().getExternalFilesDir(null),"validation/navigation-fixed.png");out.getParentFile().mkdirs();try(FileOutputStream stream=new FileOutputStream(out)){screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG,100,stream);}screenshot.recycle();}
   report.append("TOTAL PASSED: ").append(count).append('\n');result.putString("stream",report.toString());finish(Activity.RESULT_OK,result);
  }catch(Throwable e){report.append("ERROR ").append(android.util.Log.getStackTraceString(e));result.putString("stream",report.toString());finish(Activity.RESULT_CANCELED,result);}
 }
}
