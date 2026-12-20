// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import android.service.textservice.SpellCheckerService;
import android.view.textservice.*;
import java.util.*;
public final class KeeSpellService extends SpellCheckerService {
 @Override public Session createSession(){return new Session(){
  private LanguageEngine engine;
  @Override public void onCreate(){try{engine=Lexicons.get(KeeSpellService.this,getLocale()!=null&&getLocale().contains("US")?"en_US":"en_GB");}catch(Exception ignored){}}
  @Override public SuggestionsInfo onGetSuggestions(TextInfo info,int limit){
   if(engine==null||!new Prefs(KeeSpellService.this).b("spellcheck"))return new SuggestionsInfo(0,new String[0]);
   String text=info.getText();if(engine.contains(text))return new SuggestionsInfo(SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY,new String[0]);
   if(!text.matches("[\\p{L}'’]+"))return new SuggestionsInfo(0,new String[0]);
   List<String>s=engine.suggest(text,Math.min(limit,5));return new SuggestionsInfo(SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO,s.toArray(new String[0]));
  }
 };}
}
