// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.graphics.*;
import java.io.*;
import java.util.*;
public final class MediaProvider extends ContentProvider {
 public static final String AUTHORITY="com.jonjackson.keeboardpro.media";
 public static File directory(Context c){File d=new File(c.getFilesDir(),"media");d.mkdirs();return d;}
 public static Uri uri(String name){return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("media").appendPath(name).build();}
 private File resolve(Uri uri)throws FileNotFoundException{
  if(uri.getPathSegments().size()!=2||!"media".equals(uri.getPathSegments().get(0)))throw new FileNotFoundException();
  String name=uri.getLastPathSegment();if(name==null||!name.matches("[a-zA-Z0-9_.-]+")||name.startsWith("."))throw new FileNotFoundException();
  File f=new File(directory(getContext()),name);if(!f.isFile())throw new FileNotFoundException();return f;
 }
 public static String type(String name){String s=name.toLowerCase(Locale.ROOT);return s.endsWith(".gif")?"image/gif":s.endsWith(".webp")?"image/webp":s.endsWith(".jpg")||s.endsWith(".jpeg")?"image/jpeg":"image/png";}
 public static String importUri(Context c,Uri uri,String prefix)throws IOException{
  byte[] bytes;try(InputStream in=c.getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Cannot read image");bytes=SecureStore.read(in,12*1024*1024);}
  BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);if(opts.outWidth<1||opts.outHeight<1||opts.outWidth>8192||opts.outHeight>8192)throw new IOException("Unsupported image size");
  String mime=opts.outMimeType;String ext="image/gif".equals(mime)?".gif":"image/webp".equals(mime)?".webp":"image/jpeg".equals(mime)?".jpg":"image/png".equals(mime)?".png":null;if(ext==null)throw new IOException("Unsupported image format");
  String name=prefix+UUID.randomUUID().toString()+ext;File dest=new File(directory(c),name);try(FileOutputStream out=new FileOutputStream(dest)){out.write(bytes);}catch(IOException e){dest.delete();throw e;}return name;
 }
 public static File bundled(Context c,String asset)throws IOException{
  String name=asset.substring(asset.lastIndexOf('/')+1);File dest=new File(directory(c),name),part=new File(directory(c),name+".part");
  // Copied to a side file first: an interrupted copy (storage full, app closed) never leaves a broken picture behind, and one that is there is replaced.
  try(InputStream in=c.getAssets().open(asset)){if(dest.isFile()&&dest.length()==in.available())return dest;try(FileOutputStream out=new FileOutputStream(part)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}if(!part.renameTo(dest))throw new IOException("Could not prepare the picture");}catch(IOException e){part.delete();throw e;}return dest;
 }
 @Override public boolean onCreate(){return true;}
 @Override public String getType(Uri u){return type(u.getLastPathSegment()==null?"":u.getLastPathSegment());}
 @Override public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{if(!"r".equals(mode))throw new FileNotFoundException("Read only");return ParcelFileDescriptor.open(resolve(u),ParcelFileDescriptor.MODE_READ_ONLY);}
 @Override public Cursor query(Uri u,String[] projection,String s,String[] args,String sort){try{File f=resolve(u);String[] columns=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;MatrixCursor c=new MatrixCursor(columns);Object[] row=new Object[columns.length];for(int i=0;i<columns.length;i++)row[i]=OpenableColumns.DISPLAY_NAME.equals(columns[i])?f.getName():OpenableColumns.SIZE.equals(columns[i])?f.length():null;c.addRow(row);return c;}catch(FileNotFoundException e){return null;}}
 @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
 @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
}
