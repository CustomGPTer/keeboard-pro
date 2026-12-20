// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro.validation;
import android.app.*;import android.content.*;import android.os.*;import android.graphics.*;import com.jonjackson.keeboardpro.*;import org.json.*;import java.io.*;import java.lang.reflect.*;
/** Independent model/font/backup checks; no instrumentation-to-IME static bridge required. */
public final class NativeChecks extends Instrumentation{
 private StringBuilder out=new StringBuilder();private int n;
 private void ok(boolean pass,String message){out.append(pass?"PASS ":"FAIL ").append(message).append('\n');if(!pass)throw new AssertionError(message);n++;}
 @Override public void onCreate(Bundle b){super.onCreate(b);start();}
 @Override public void onStart(){Bundle result=new Bundle();try{
 Context c=getTargetContext();Typeface font=Typeface.createFromAsset(c.getAssets(),"NotoColorEmoji.ttf");Paint paint=new Paint();paint.setTypeface(font);ok(paint.hasGlyph("😀"),"Bundled emoji font loads and renders smile glyph on Android 10");ok(paint.hasGlyph("👨‍👩‍👧‍👦"),"Bundled font supports joined family glyph");
 LanguageEngine gb=Lexicons.get(c,"en_GB"),us=Lexicons.get(c,"en_US");ok(gb.contains("colour")&&us.contains("color"),"Both English dictionaries load on Android");
 VoiceController voice=new VoiceController(c);Method unpack=VoiceController.class.getDeclaredMethod("unpack");unpack.setAccessible(true);File directory=(File)unpack.invoke(voice);ok(new File(directory,"am/final.mdl").isFile(),"Bundled speech model prepares locally without downloads");
 Class<?> modelType=Class.forName("org.vosk.Model"),recognizerType=Class.forName("org.vosk.Recognizer");Object model=modelType.getConstructor(String.class).newInstance(directory.getAbsolutePath());Object recognizer=recognizerType.getConstructor(modelType,float.class).newInstance(model,16000f);short[] silence=new short[16000];recognizerType.getMethod("acceptWaveForm",short[].class,int.class).invoke(recognizer,silence,silence.length);String text=(String)recognizerType.getMethod("getFinalResult").invoke(recognizer);ok(new JSONObject(text).has("text"),"Native offline engine processes audio and returns a recognition result");recognizerType.getMethod("close").invoke(recognizer);modelType.getMethod("close").invoke(model);voice.close();
 out.append("TOTAL PASSED: ").append(n).append('\n');result.putString("stream",out.toString());finish(Activity.RESULT_OK,result);
 }catch(Throwable e){out.append(android.util.Log.getStackTraceString(e));result.putString("stream",out.toString());finish(Activity.RESULT_CANCELED,result);}}
}
