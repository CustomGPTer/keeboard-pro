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
    private void load(){data=new JSONObject();File f=new File(context.getFilesDir(),"private.bin");if(!f.exists())return;
        try{byte[] bytes=read(f,4*1024*1024);Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Arrays.copyOf(bytes,12)));data=new JSONObject(new String(c.doFinal(bytes,12,bytes.length-12),StandardCharsets.UTF_8));}
        catch(Exception e){error="Private data could not be unlocked. Restore an encrypted backup, or reset private data in Privacy.";}
    }
    private synchronized void save(){
        if(!error.isEmpty())return;try{Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());byte[] encrypted=c.doFinal(data.toString().getBytes(StandardCharsets.UTF_8));File f=new File(context.getFilesDir(),"private.bin"),tmp=new File(context.getFilesDir(),"private.tmp");try(FileOutputStream out=new FileOutputStream(tmp)){out.write(c.getIV());out.write(encrypted);out.getFD().sync();}if(!tmp.renameTo(f))throw new IOException("Atomic save failed");}catch(Exception e){error="Private data could not be saved. Please check free storage.";}
    }
    /** Re-encrypts what is left under a brand-new key, then destroys the old key. Old copies of the file left on flash storage become unreadable. */
    public synchronized boolean rotate(){
        String oldAlias=alias();int n;try{n=Integer.parseInt(oldAlias.substring(oldAlias.lastIndexOf('.')+1));}catch(Exception e){n=1;}
        String next="keeboardpro.store."+(n+1);
        try{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);if(ks.containsAlias(next))ks.deleteEntry(next);createKey(ks,next);
            if(!state().edit().putString("store_alias",next).commit())return false;
            error="";save();if(!error.isEmpty()){state().edit().putString("store_alias",oldAlias).commit();try{ks.deleteEntry(next);}catch(Exception ignored){}return false;}
            if(ks.containsAlias(oldAlias))ks.deleteEntry(oldAlias);return true;
        }catch(Exception e){return false;}
    }
    /** Removes the named sections (or everything) and rotates the key. */
    public synchronized boolean shred(Collection<String> keys,boolean everything){
        if(everything||!error.isEmpty())data=new JSONObject();else for(String k:keys)data.remove(k);
        error="";return rotate();
    }
    /** Removes items and rotates the key in one step, for deletions that must not be recoverable. */
    public synchronized void putShredding(String k,Object v){if(!error.isEmpty())return;try{data.put(k,v);}catch(JSONException ignored){}rotate();}
    public synchronized String error(){return error;}
    public synchronized List<String> words(){List<String> list=new ArrayList<>();JSONArray a=data.optJSONArray("words");if(a!=null)for(int i=0;i<a.length();i++)list.add(a.optString(i));return list;}
    public synchronized void addWord(String s){s=s.trim();if(s.matches("[\\p{L}]+(?:['’][\\p{L}]+)?")&&s.length()<=40){List<String>w=words();if(!w.contains(s)&&w.size()<10000){w.add(s);put("words",new JSONArray(w));}}}
    public synchronized void removeWord(String s){List<String>w=words();w.remove(s);put("words",new JSONArray(w));}
    public synchronized JSONArray array(String k){try{return new JSONArray(data.optJSONArray(k)==null?"[]":data.optJSONArray(k).toString());}catch(JSONException e){return new JSONArray();}}
    public synchronized JSONObject object(String k){try{return new JSONObject(data.optJSONObject(k)==null?"{}":data.optJSONObject(k).toString());}catch(JSONException e){return new JSONObject();}}
    public synchronized void put(String k,Object v){try{data.put(k,v);save();}catch(JSONException ignored){}}
    public synchronized void clear(String k){data.remove(k);if(error.isEmpty())rotate();}
    public synchronized void reset(){error="";data=new JSONObject();rotate();}
    public synchronized void remember(String key,String value,int limit){JSONArray a=array(key),out=new JSONArray();out.put(value);for(int i=0;i<a.length()&&out.length()<limit;i++)if(!value.equals(a.optString(i)))out.put(a.optString(i));put(key,out);}
    public synchronized void toggleFavourite(String value){JSONArray a=array("emoji_favourites"),out=new JSONArray();boolean found=false;for(int i=0;i<a.length();i++){String s=a.optString(i);if(s.equals(value))found=true;else out.put(s);}if(!found)out.put(value);put("emoji_favourites",out);}
    public static byte[] read(File f,int max)throws IOException{try(InputStream in=new FileInputStream(f)){return read(in,max);}}
    public static byte[] read(InputStream in,int max)throws IOException{ByteArrayOutputStream o=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(o.size()+n>max)throw new IOException("File exceeds the supported size");o.write(b,0,n);}return o.toByteArray();}
}
