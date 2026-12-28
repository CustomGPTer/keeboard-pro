// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import android.content.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class Lexicons {
    private static final Map<String,LanguageEngine> engines=new HashMap<>();
    public static synchronized LanguageEngine get(Context c,String lang)throws IOException{
        if(!lang.equals("en_US"))lang="en_GB";
        if(!engines.containsKey(lang)){LanguageEngine e=new LanguageEngine();e.load(new InputStreamReader(c.getAssets().open(lang+".txt"),StandardCharsets.UTF_8));try{e.loadExtra(new InputStreamReader(c.getAssets().open("en_site.txt"),StandardCharsets.UTF_8));e.loadQuiet(new InputStreamReader(c.getAssets().open("en_quiet.txt"),StandardCharsets.UTF_8));e.loadNextFirst(new InputStreamReader(c.getAssets().open("en_next_first.txt"),StandardCharsets.UTF_8));}catch(IOException ignored){}try{e.loadCase(new InputStreamReader(c.getAssets().open(lang+"_case.txt"),StandardCharsets.UTF_8));}catch(IOException ignored){}try{e.loadModel(new InputStreamReader(c.getAssets().open("en_freq.txt"),StandardCharsets.UTF_8),new InputStreamReader(c.getAssets().open("en_next.txt"),StandardCharsets.UTF_8));}catch(IOException|RuntimeException ignored){}try{e.loadKeep(new InputStreamReader(c.getAssets().open("en_keep.txt"),StandardCharsets.UTF_8));}catch(IOException ignored){}engines.put(lang,e);}LanguageEngine e=engines.get(lang);e.setPersonal(SecureStore.get(c).allWords());return e;
    }
    private static EmojiWords emojis;
    public static synchronized EmojiWords emojiWords(Context c)throws IOException{if(emojis==null){EmojiWords e=new EmojiWords();e.load(new InputStreamReader(c.getAssets().open("emoji_words.txt"),StandardCharsets.UTF_8));emojis=e;}return emojis;}
}
