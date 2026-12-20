// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import android.content.Context;
import android.media.*;
import android.os.*;
import org.json.JSONObject;
import org.vosk.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.zip.*;
/** Original push-to-talk capture. Recognition uses the credited bundled Vosk engine. */
public final class VoiceController {
 public interface Listener{void status(String message);void text(String text);void stopped();}
 private final Context context;private final Handler main=new Handler(Looper.getMainLooper());
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private volatile boolean running=false;private volatile int generation=0;private volatile AudioRecord recorder;private Model model;
 public VoiceController(Context c){context=c.getApplicationContext();}
 public boolean running(){return running;}
 public void start(Listener listener){
  if(running)return;running=true;final int ticket=++generation;
  worker.execute(()->{
   Recognizer recognizer=null;AudioRecord audio=null;
   try{
    post(ticket,()->listener.status("Preparing bundled offline voice…"));
    if(model==null){File dir=unpack();LibVosk.setLogLevel(LogLevel.WARNINGS);model=new Model(dir.getAbsolutePath());}
    if(!running||ticket!=generation)return;
    recognizer=new Recognizer(model,16000f);
    int size=Math.max(8192,AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)*2);
    audio=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,size);
    if(audio.getState()!=AudioRecord.STATE_INITIALIZED)throw new IOException("Microphone could not be started");
    recorder=audio;audio.startRecording();post(ticket,()->listener.status("Listening offline · tap Stop when finished"));
    short[] buffer=new short[2048];long until=SystemClock.elapsedRealtime()+120000;
    while(running&&ticket==generation&&SystemClock.elapsedRealtime()<until){
     int n=audio.read(buffer,0,buffer.length);if(n<0){if(running)throw new IOException("Microphone interrupted");else break;}
     if(n>0){if(recognizer.acceptWaveForm(buffer,n)){String text=new JSONObject(recognizer.getResult()).optString("text");if(!text.isEmpty())post(ticket,()->listener.text(text));}else{String partial=new JSONObject(recognizer.getPartialResult()).optString("partial");if(!partial.isEmpty())post(ticket,()->listener.status(partial));}}
    }
    String tail=new JSONObject(recognizer.getFinalResult()).optString("text");if(!tail.isEmpty())post(ticket,()->listener.text(tail));
   }catch(Throwable e){String message="Offline voice unavailable: "+(e.getMessage()==null?e.getClass().getSimpleName():e.getMessage());post(ticket,()->listener.status(message));}
   finally{if(audio!=null){try{audio.stop();}catch(Exception ignored){}audio.release();}recorder=null;if(recognizer!=null)recognizer.close();if(ticket==generation){running=false;main.post(listener::stopped);}}
  });
 }
 private void post(int ticket,Runnable task){main.post(()->{if(ticket==generation)task.run();});}
 public void stop(boolean discard){running=false;if(discard)generation++;AudioRecord r=recorder;if(r!=null)try{r.stop();}catch(Exception ignored){}}
 public void close(){stop(true);worker.execute(()->{if(model!=null){model.close();model=null;}});worker.shutdown();}
 private File unpack()throws IOException{
  File base=new File(context.getNoBackupFilesDir(),"voice"),dest=new File(base,"vosk-model-small-en-us-0.15");File marker=new File(base,"ready-v1");if(marker.isFile()&&new File(dest,"am/final.mdl").isFile())return dest;
  base.mkdirs();long total=0;try(ZipInputStream z=new ZipInputStream(context.getAssets().open("voice-model.zip"))){ZipEntry e;byte[] b=new byte[16384];String prefix=base.getCanonicalPath()+File.separator;while((e=z.getNextEntry())!=null){File f=new File(base,e.getName());if(!f.getCanonicalPath().startsWith(prefix))throw new IOException("Invalid bundled model entry");if(e.isDirectory()){f.mkdirs();continue;}f.getParentFile().mkdirs();try(FileOutputStream out=new FileOutputStream(f)){int n;while((n=z.read(b))!=-1){total+=n;if(total>200*1024*1024)throw new IOException("Bundled model exceeds limit");out.write(b,0,n);}}}}
  try(FileOutputStream out=new FileOutputStream(marker)){out.write(1);}return dest;
 }
}
