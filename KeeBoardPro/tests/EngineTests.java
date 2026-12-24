// SPDX-License-Identifier: GPL-3.0-only
// KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.keeboardpro;
import java.io.*;import java.util.*;
public final class EngineTests {
 static int passed=0;static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);passed++;System.out.println("PASS "+name);}
 public static void main(String[] args)throws Exception{
  LanguageEngine uk=new LanguageEngine();uk.load(new FileReader(args[0]+"/assets/en_GB.txt"));LanguageEngine us=new LanguageEngine();us.load(new FileReader(args[0]+"/assets/en_US.txt"));
  check(uk.size()>100000,"UK dictionary exceeds 100,000 forms");check(us.size()>100000,"US dictionary exceeds 100,000 forms");
  for(String word:new String[]{"colour","organise","travelling","dictionary","privacy","keyboard","can't","shouldn't","comprehensive","unbelievably","recorder"})check(uk.contains(word),"UK recognises "+word);
  for(String word:new String[]{"color","organize","traveling"})check(us.contains(word),"US recognises "+word);
  check(LanguageEngine.normalize("CAN’T").equals("can't"),"Curly apostrophes normalised");
  check(LanguageEngine.trailingWord("Hello, wor").equals("wor"),"Trailing word after punctuation");check(LanguageEngine.trailingWord("hello ").isEmpty(),"Word boundary after space");
  check(uk.suggest("helo",3).contains("hello"),"One-edit correction");check(uk.suggest("teh",3).contains("the"),"Transposition correction");check(uk.suggest("keyb",3).contains("keyboard"),"Dictionary completion");
  uk.setPersonal(Arrays.asList("KeeBoard"));check(uk.contains("keeboard"),"Explicit personal word");check(uk.suggest("keeb",3).get(0).equals("KeeBoard"),"Personal word ranks first, written as it was added");uk.loadCase(new FileReader(args[0]+"/assets/en_GB_case.txt"));check(uk.suggest("londo",3).contains("London"),"Place names keep their capital");check(uk.suggest("i",3).get(0).equals("I"),"The pronoun I is a capital");check(uk.suggest("im",3).contains("I'm"),"I'm is offered with a capital");check(uk.suggest("mond",3).contains("Monday"),"Day names keep their capital");check(uk.display("bill").equals("bill"),"Words that are also ordinary words stay lower case");check(uk.display("ibm").equals("IBM"),"Initialisms keep their capitals");check(uk.suggest("dont",3).contains("don't"),"A missing apostrophe is suggested");check(LanguageEngine.distance("teh","the",1)==1,"Swapped letters count as one edit for auto-correction");check(LanguageEngine.distance("helo","hello",1)==1&&LanguageEngine.distance("abc","xyz",1)==2,"Edit distance otherwise unchanged");
  check(!uk.contains("zzzznonwordzzzz"),"Unknown words stay unknown");check(uk.suggest("",3).isEmpty(),"No implicit context learning");
  check(uk.nextWords("thank ").get(0).equals("you"),"Optional simple next-word rules");check(!uk.grammar("the the test").isEmpty(),"Repeated word grammar");check(!uk.grammar("your welcome").isEmpty(),"Basic grammar advice");
  for(String word:new String[]{"hello","world","keyboard","privacy"}){List<float[]> path=new ArrayList<>();for(char c:word.toCharArray())path.add(LanguageEngine.coord(c));List<String> result=uk.glide(path,3);check(result.contains(word),"Original swipe engine recognises "+word+" in "+result);}
  check(LanguageEngine.distance("cat","cut",1)==1,"Edit distance substitution");check(LanguageEngine.distance("cat","cats",1)==1,"Edit distance insertion");check(LanguageEngine.distance("a","zzzz",1)>1,"Edit distance rejects far words");
  Random rnd=new Random(2026);long start=System.nanoTime();for(int i=0;i<250;i++){StringBuilder s=new StringBuilder();for(int j=0;j<1+rnd.nextInt(15);j++)s.append((char)('a'+rnd.nextInt(26)));List<String> results=uk.suggest(s.toString(),3);check(results.size()<=3,"Random input bounded "+i);}System.out.println("250 random queries ms="+(System.nanoTime()-start)/1000000);
  // Strict default-on auto-correct (1.0.2): only obvious misspellings with one clear fix.
  LanguageEngine oc=new LanguageEngine();oc.load(new FileReader(args[0]+"/assets/en_GB.txt"));try{oc.loadCase(new FileReader(args[0]+"/assets/en_GB_case.txt"));}catch(IOException ignored){}
  for(String[] pair:new String[][]{{"teh","the"},{"becuase","because"},{"recieve","receive"},{"definately","definitely"},{"adn","and"}}){String got=oc.obviousCorrection(pair[0]);System.out.println("  obvious "+pair[0]+" -> "+got);}
  check("the".equals(oc.obviousCorrection("teh")),"Obvious: teh -> the");check("because".equals(oc.obviousCorrection("becuase")),"Obvious: becuase -> because");check("receive".equals(oc.obviousCorrection("recieve")),"Obvious: recieve -> receive");check("until".equals(oc.obviousCorrection("untill")),"Obvious: untill -> until");check("separate".equals(oc.obviousCorrection("seperate")),"Obvious: seperate -> separate");
  for(String w:new String[]{"hello","colour","the","keyboard"})check(oc.obviousCorrection(w)==null,"Real word left alone: "+w);
  for(String w:new String[]{"wierd","wich","dosent","ab","qzxv","dont1","e-mail","noone","alot"})check(oc.obviousCorrection(w)==null,"Unclear or not letters, left alone: "+w);
  oc.setPersonal(Arrays.asList("Torus"));check(oc.obviousCorrection("torus")==null,"Personal word left alone");
  // 1.0.3 / Pro 1.0.5: word frequencies and next-word pairs, typo-tolerant suggestions (from Jon's typing video of 17 Dec 2026).
  LanguageEngine m=new LanguageEngine();m.load(new FileReader(args[0]+"/assets/en_GB.txt"));m.loadCase(new FileReader(args[0]+"/assets/en_GB_case.txt"));
  m.loadModel(new FileReader(args[0]+"/assets/en_freq.txt"),new FileReader(args[0]+"/assets/en_next.txt"));check(m.hasModel(),"Frequency and next-word model loads");
  String[][] want={{"me","tyoing","typing"},{"predictive","csn","can"},{"be","mae","made"},{"be","mas","made"},{"that","sho","should"},{"error","someti","sometimes"},{"sometimes","wh","when"},{"the","spac","space"},{"space","ba","bar"},{"this","fir","for"},{"i","videod","video"},{"made","bett","better"},{"","helo","hello"},{"","keyb","keyboard"}};
  for(String[] w:want){List<String> got=m.suggest(w[1],3,w[0]);check(got.contains(w[2]),"'"+w[0]+" "+w[1]+"' offers "+w[2]+" in "+got);}
  for(String[] w:new String[][]{{"bottom","ba","Ba"},{"the","spac","PAC"},{"me","tyo","Ty"},{"that","sh","Shea"},{"be","mae","Mae"}}){List<String> got=m.suggest(w[1],3,w[0]);check(!got.contains(w[2]),"'"+w[1]+"' does not offer the name "+w[2]+": "+got);}
  check(m.suggest("tyoing",3,"me").get(0).equals("typing"),"Neighbouring-key slip ranked first: tyoing -> typing");
  check(m.suggest("Lond",3,null).get(0).equals("London"),"Capitalised start still offers names first");
  check(m.nextWords("the bottom ").contains("of"),"Next words after 'bottom': "+m.nextWords("the bottom "));check(m.nextWords("I can ").get(0).equals("be"),"Next words after 'can' start with be");
  check(m.nextWords("thank ").get(0).equals("you"),"Next words after thank: you");check(m.nextWords("Done. ").get(0).equals("I"),"Sentence start offers I first");check(!m.nextWords("sometimes ").isEmpty(),"Every word gets next-word offers");
  check(LanguageEngine.previousWord("where the bottom ba").equals("bottom"),"Previous word while typing");check(LanguageEngine.previousWord("where the bottom ").equals("bottom"),"Previous word after a space");check(LanguageEngine.previousWord("Hello. Th").isEmpty(),"No previous word across a full stop");
  check("can".equals(m.obviousCorrection("csn","predictive")),"Auto-correct: csn -> can");check("the".equals(m.obviousCorrection("teh",null)),"Auto-correct still fixes teh");check(m.obviousCorrection("fir","this")==null,"Real words are never auto-corrected: fir");
  check(m.obviousCorrection("shodv","that")==null,"Unclear typo left alone: shodv");check("weird".equals(m.obviousCorrection("wierd",null)),"With word frequencies: wierd -> weird (far more common than wired)");
  for(String w:new String[]{"wich","dosent","ab","qzxv","noone","alot","tyoing","hello","colour","gonna","lol"})check(m.obviousCorrection(w,null)==null,"With word frequencies, left alone: "+w);
  for(String[] pr:new String[][]{{"teh","the"},{"becuase","because"},{"recieve","receive"},{"untill","until"},{"seperate","separate"},{"definately","definitely"},{"jsut","just"},{"freind","friend"},{"thier","their"},{"goverment","government"}})check(pr[1].equals(m.obviousCorrection(pr[0],null)),"With word frequencies: "+pr[0]+" -> "+pr[1]);
  // 1.0.8: real names and words missing from the dictionary are never auto-corrected; typos and missing apostrophes still are.
  LanguageEngine us8=new LanguageEngine();us8.load(new FileReader(args[0]+"/assets/en_US.txt"));us8.loadCase(new FileReader(args[0]+"/assets/en_US_case.txt"));us8.loadModel(new FileReader(args[0]+"/assets/en_freq.txt"),new FileReader(args[0]+"/assets/en_next.txt"));
  for(LanguageEngine e:new LanguageEngine[]{m,us8})e.loadKeep(new FileReader(args[0]+"/assets/en_keep.txt"));
  for(LanguageEngine e:new LanguageEngine[]{m,us8}){
   for(String w:new String[]{"theo","Theo","idris","seamus","hailey","tennant","gough","southwark","anfield","harrogate","stockport","penzance","yoghurt","grandad","aunty","siri","crypto","vlog","repo","rebar","coshh","iplayer","skoda","keeboard","renewables","adhd"})check(e.obviousCorrection(w,null)==null,"Real name or word left alone: "+w);
   for(String[] pr:new String[][]{{"teh","the"},{"becuase","because"},{"recieve","receive"},{"jsut","just"},{"wierd","weird"},{"occured","occurred"},{"dont","don't"},{"couldnt","couldn't"},{"csn","can"}})check(pr[1].equals(e.obviousCorrection(pr[0],null)),"Typo still corrected: "+pr[0]+" -> "+pr[1]);
  }
  check("colour".equals(m.obviousCorrection("color",null)),"UK dictionary still offers the UK spelling: color -> colour");check("color".equals(us8.obviousCorrection("colour",null)),"US dictionary still offers the US spelling: colour -> color");
  int kept=0;try(BufferedReader k=new BufferedReader(new FileReader(args[0]+"/assets/en_keep.txt"))){String w;while((w=k.readLine())!=null){kept++;if(m.obviousCorrection(w,null)!=null||us8.obviousCorrection(w,null)!=null)throw new AssertionError("Changed: "+w);}}check(kept>1500,"All "+kept+" listed names and words left alone in both dictionaries");
  check(LanguageEngine.trailingWord("said 'hel").equals("hel"),"An opening quote mark is not part of the word");check(LanguageEngine.trailingWord("don't").equals("don't")&&LanguageEngine.trailingWord("it’s").equals("it’s"),"An apostrophe inside a word is");check(LanguageEngine.trailingWord("it '").isEmpty(),"A quote mark alone is no word");
  long t0=System.nanoTime();for(String w:new String[]{"t","ty","typ","typi","typin","typing","s","so","som","some","somet","someti","sometim","sometime","sometimes"})m.suggest(w,3,"the");long ms=(System.nanoTime()-t0)/1000000;check(ms<400,"15 keystrokes answered in "+ms+" ms");
  System.out.println("TOTAL PASSED: "+passed);
 }
}
