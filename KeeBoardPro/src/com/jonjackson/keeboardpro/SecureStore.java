// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import android.content.*;
import android.security.keystore.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** KeeBoard private encrypted data. Android backup is excluded by the manifest. */
public final class SecureStore {
    private static SecureStore singleton;
    private final Context context;
    private JSONObject data;
    private String error="";
    /** The saved file is there but could not be opened. */
    private boolean locked;
    private static final String NOT_SAVED="Private data could not be saved. Please check free storage.";
    /** Larger than anything the keyboard writes: a file it has saved must always open again. */
    private static final int MAX_FILE=64*1024*1024;
    public static synchronized SecureStore get(Context c){if(singleton==null)singleton=new SecureStore(c.getApplicationContext());return singleton;}
    private SecureStore(Context c){context=c;load();}
    /** The store key lives in Android Keystore under a rotating alias. Burning rotates it, so data written under the old key can never be read again. */
    private SharedPreferences state(){return context.getSharedPreferences("keeboardpro_state",Context.MODE_PRIVATE);}
    private String alias(){return state().getString("store_alias","keeboardpro.store.1");}
    private static SecretKey createKey(KeyStore ks,String alias)throws Exception{
        if(!ks.containsAlias(alias)){KeyGenerator kg=KeyGenerator.getInstance("AES","AndroidKeyStore");kg.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());kg.generateKey();}
        return ((KeyStore.SecretKeyEntry)ks.getEntry(alias,null)).getSecretKey();
    }
    private SecretKey key()throws Exception{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);return createKey(ks,alias());}
    private File file(String name){return new File(context.getFilesDir(),name);}
    private JSONObject open(File f)throws Exception{byte[] bytes=read(f,MAX_FILE);Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Arrays.copyOf(bytes,12)));return new JSONObject(new String(c.doFinal(bytes,12,bytes.length-12),StandardCharsets.UTF_8));}
    private void load(){data=new JSONObject();File f=file("private.bin"),tmp=file("private.tmp");
        // A complete private.tmp under the current key is the newest copy: the app was closed just before it replaced private.bin.
        if(tmp.isFile())try{data=open(tmp);tmp.renameTo(f);dropOldKeys();return;}catch(Exception e){data=new JSONObject();}
        if(!f.exists())return;
        try{data=open(f);tmp.delete();dropOldKeys();}
        catch(Exception e){locked=true;error="Private data could not be unlocked. Restore an encrypted backup, or reset private data in Privacy.";}
    }
    /** Everything, encrypted under this key: 12-byte IV, then the data. */
    private byte[] sealed(SecretKey k)throws Exception{Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,k);byte[] encrypted=c.doFinal(data.toString().getBytes(StandardCharsets.UTF_8));ByteArrayOutputStream o=new ByteArrayOutputStream(encrypted.length+12);o.write(c.getIV());o.write(encrypted);return o.toByteArray();}
    private void write(File f,SecretKey k)throws Exception{byte[] b=sealed(k);try(FileOutputStream out=new FileOutputStream(f)){out.write(b);out.getFD().sync();}}
    /** A failed save is reported but tried again next time. Data that could not be opened is never overwritten here. */
    private synchronized boolean save(){
        if(locked)return false;File tmp=file("private.tmp");try{write(tmp,key());if(!tmp.renameTo(file("private.bin")))throw new IOException("Atomic save failed");error="";return true;}catch(Exception e){tmp.delete();error=NOT_SAVED;return false;}
    }
    /** Only the key in use is kept: one left behind by an interrupted change is destroyed too. */
    private void dropOldKeys(){try{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);String now=alias();for(String a:Collections.list(ks.aliases()))if(a.startsWith("keeboardpro.store.")&&!a.equals(now))ks.deleteEntry(a);}catch(Exception ignored){}}
    /** Re-encrypts what is left under a brand-new key, then destroys the old key. Old copies of the file left on flash storage become unreadable.
     *  The new copy is complete on disk before the new key is recorded, so being closed at any moment never leaves data that can't be opened. */
    public synchronized boolean rotate(){
        if(locked)return false;
        String oldAlias=alias();int n;try{n=Integer.parseInt(oldAlias.substring(oldAlias.lastIndexOf('.')+1));}catch(Exception e){n=1;}
        String next="keeboardpro.store."+(n+1);File tmp=file("private.tmp");
        try{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);if(ks.containsAlias(next))ks.deleteEntry(next);
            try{write(tmp,createKey(ks,next));if(!state().edit().putString("store_alias",next).commit()||!tmp.renameTo(file("private.bin")))throw new IOException("Key change failed");}
            catch(Exception e){tmp.delete();if(!alias().equals(oldAlias))state().edit().putString("store_alias",oldAlias).commit();try{ks.deleteEntry(next);}catch(Exception ignored){}throw e;}
            error="";dropOldKeys();return true;
        }catch(Exception e){error=NOT_SAVED;return false;}
    }
    /** No room for a second copy (storage full): writes over the old file where it is, so what was removed can't come back. */
    private boolean overwrite(){try(RandomAccessFile r=new RandomAccessFile(file("private.bin"),"rws")){byte[] b=sealed(key());r.write(b);r.setLength(b.length);error="";return true;}catch(Exception e){return false;}}
    /** Goes up with every burn, so a word typed before one is never counted after it. */
    private int burns;
    public synchronized int burns(){return burns;}
    /** Removes the named sections (or everything) and rotates the key. */
    public synchronized boolean shred(Collection<String> keys,boolean everything){
        burns++;
        if(everything||locked)data=new JSONObject();else for(String k:keys)data.remove(k);
        locked=false;error="";if(rotate()||overwrite())return true;
        // Neither worked: destroy the key and the file, so nothing burned is left, then try to save what remains.
        try{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);ks.deleteEntry(alias());}catch(Exception ignored){}
        file("private.bin").delete();return save();
    }
    /** Removes items and rotates the key in one step, for deletions that must not be recoverable. */
    public synchronized void putShredding(String k,Object v){if(locked)return;try{data.put(k,v);}catch(JSONException ignored){}if(!rotate())overwrite();}
    /** Puts a restored backup in place, starting afresh if the saved data could not be opened. Returns false if it could not be saved. */
    public synchronized boolean restore(JSONArray words,JSONArray shortcuts,JSONArray learned){if(locked)shred(Collections.emptyList(),true);try{data.put("words",words);data.put("shortcuts",shortcuts);if(learned!=null)data.put(LEARNED,learned);}catch(JSONException e){return false;}return save();}
    /** True when the saved data exists but could not be opened. */
    public synchronized boolean locked(){return locked;}
    public synchronized String error(){return error;}
    public synchronized List<String> words(){List<String> list=new ArrayList<>();JSONArray a=data.optJSONArray("words");if(a!=null)for(int i=0;i<a.length();i++)list.add(a.optString(i));return list;}
    /** Learned words: the words themselves, the counts of words not learned yet, and words the user said never to learn. */
    public static final String LEARNED="learned",COUNTING="learning",NEVER="never_learn";
    public static final List<String> LEARNING=Collections.unmodifiableList(Arrays.asList(LEARNED,COUNTING,NEVER));
    private List<String> list(String k){List<String> out=new ArrayList<>();JSONArray a=data.optJSONArray(k);if(a!=null)for(int i=0;i<a.length();i++)out.add(a.optString(i));return out;}
    public synchronized List<String> learned(){return list(LEARNED);}
    /** Every word the keyboard should know besides its dictionary: added by hand, then learned. */
    public synchronized List<String> allWords(){List<String> out=words();out.addAll(learned());return out;}
    private static boolean holds(List<String> words,String w){for(String s:words)if(LanguageEngine.normalize(s).equals(LanguageEngine.normalize(w)))return true;return false;}
    /** Counts one use of a word the dictionary doesn't know. True when that made it a learned word. */
    public synchronized boolean learn(String word,boolean sentenceStart,long day,int typedAt){
        if(locked||typedAt!=burns||holds(words(),word)||holds(learned(),word)||holds(list(NEVER),word))return false;
        JSONObject o=object(COUNTING);Map<String,String> counting=new LinkedHashMap<>();for(Iterator<String> it=o.keys();it.hasNext();){String k=it.next();counting.put(k,o.optString(k));}
        String spelling=WordLearner.count(counting,word,sentenceStart,day);
        try{data.put(COUNTING,new JSONObject(counting));if(spelling!=null){List<String> l=learned();l.add(spelling);while(l.size()>WordLearner.MAX_LEARNED)l.remove(0);data.put(LEARNED,new JSONArray(l));}}catch(JSONException e){return false;}
        save();return spelling!=null;
    }
    /** Removes a learned word, and keeps it from being learned again if asked. */
    public synchronized void unlearn(String word,boolean never){
        List<String> l=learned();l.removeIf(s->LanguageEngine.normalize(s).equals(LanguageEngine.normalize(word)));
        try{data.put(LEARNED,new JSONArray(l));if(never){List<String> n=list(NEVER);if(!holds(n,word))n.add(LanguageEngine.normalize(word));while(n.size()>WordLearner.MAX_BLOCKED)n.remove(0);data.put(NEVER,new JSONArray(n));}}catch(JSONException ignored){}
        if(!locked&&!rotate())overwrite();
    }
    public synchronized void forgetLearned(){for(String k:LEARNING)data.remove(k);if(!locked&&!rotate())overwrite();}
    /** Learning was switched off: the counts go, the words already learned stay until they are removed. */
    public synchronized void stopLearning(){if(data.has(COUNTING))clear(COUNTING);}
    /** Returns false when the word was not added: not letters and apostrophes, too long, dictionary full, or not saved. */
    public synchronized boolean addWord(String s){s=s.trim();if(!s.matches("[\\p{L}]+(?:['’][\\p{L}]+)?")||s.length()>40)return false;List<String>w=words();if(w.contains(s))return true;if(w.size()>=10000)return false;w.add(s);
        // Added by hand now, so it no longer needs its learned entry.
        List<String> l=learned();if(l.removeIf(x->LanguageEngine.normalize(x).equals(LanguageEngine.normalize(w.get(w.size()-1)))))try{data.put(LEARNED,new JSONArray(l));}catch(JSONException ignored){}
        put("words",new JSONArray(w));return error.isEmpty();}
    public synchronized void removeWord(String s){List<String>w=words();w.remove(s);put("words",new JSONArray(w));}
    public synchronized JSONArray array(String k){try{return new JSONArray(data.optJSONArray(k)==null?"[]":data.optJSONArray(k).toString());}catch(JSONException e){return new JSONArray();}}
    public synchronized JSONObject object(String k){try{return new JSONObject(data.optJSONObject(k)==null?"{}":data.optJSONObject(k).toString());}catch(JSONException e){return new JSONObject();}}
    public synchronized void put(String k,Object v){try{data.put(k,v);save();}catch(JSONException ignored){}}
    public synchronized void clear(String k){data.remove(k);if(!locked&&!rotate())overwrite();}
    public synchronized void reset(){shred(Collections.emptyList(),true);}
    public synchronized void remember(String key,String value,int limit){JSONArray a=array(key),out=new JSONArray();out.put(value);for(int i=0;i<a.length()&&out.length()<limit;i++)if(!value.equals(a.optString(i)))out.put(a.optString(i));put(key,out);}
    public synchronized void toggleFavourite(String value){JSONArray a=array("emoji_favourites"),out=new JSONArray();boolean found=false;for(int i=0;i<a.length();i++){String s=a.optString(i);if(s.equals(value))found=true;else out.put(s);}if(!found)out.put(value);put("emoji_favourites",out);}
    public static byte[] read(File f,int max)throws IOException{try(InputStream in=new FileInputStream(f)){return read(in,max);}}
    public static byte[] read(InputStream in,int max)throws IOException{ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(o.size()+n>max)throw new IOException("File exceeds the supported size");o.write(b,0,n);}return o.toByteArray();}
}
