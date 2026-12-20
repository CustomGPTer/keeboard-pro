# SPDX-License-Identifier: GPL-3.0-only
# KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
from pathlib import Path
import re,json,hashlib
R=Path(__file__).resolve().parents[1]
counts={}
for lang in ['en_GB','en_US']:
 aff={};cross={};bad=set()
 for line in (R/f'deps/{lang}.aff').read_text().splitlines():
  p=line.split()
  if len(p)>1 and p[0] in ['ONLYINCOMPOUND','FORBIDDENWORD']:bad.add(p[1])
  if len(p)==4 and p[0] in ['PFX','SFX'] and p[2] in ['Y','N']:cross[(p[0],p[1])]=p[2]=='Y'
  if len(p)>=5 and p[0] in ['PFX','SFX']:
   kind,flag,strip,add,cond=p[:5];aff.setdefault(flag,[]).append((kind,'' if strip=='0' else strip,'' if add=='0' else add.split('/')[0],cond))
 def apply(w,rule):
  kind,strip,add,cond=rule
  try:
   if not re.search(('^'+cond) if kind=='PFX' else (cond+'$'),w):return None
  except re.error:return None
  if strip and not (w.startswith(strip) if kind=='PFX' else w.endswith(strip)):return None
  return add+w[len(strip):] if kind=='PFX' else w[:len(w)-len(strip) if strip else len(w)]+add
 words=set();cased={}
 for line in (R/f'deps/{lang}.dic').read_text().splitlines()[1:]:
  term=line.split()[0];bits=term.split('/',1);w=bits[0];flags=bits[1] if len(bits)>1 else ''
  if any(x in flags for x in bad):continue
  forms={w}
  for flag in flags:
   for rule in aff.get(flag,[]):
    new=apply(w,rule)
    if new:forms.add(new)
    if new and rule[0]=='PFX' and cross.get(('PFX',flag)):
     for sf in flags:
      if cross.get(('SFX',sf)):
       for sr in aff.get(sf,[]):
        if sr[0]=='SFX':
         n=apply(new,sr)
         if n:forms.add(n)
  for f in forms:
   if re.fullmatch("[A-Za-z]+(?:'[A-Za-z]+)?",f) and 1<=len(f)<=32:words.add(f.lower());cased.setdefault(f.lower(),set()).add(f)
 # Useful contractions that must not be expanded/corrected as unrelated words.
 words.update("I'm I've I'll I'd you're you've you'll you'd he's she's it's we're we've we'll we'd they're they've they'll they'd isn't aren't wasn't weren't haven't hasn't hadn't don't doesn't didn't won't wouldn't can't couldn't shouldn't mustn't let's that's there's here's what's who's where's how's why's".lower().split())
 (R/f'assets/{lang}.txt').write_text('\n'.join(sorted(words))+'\n')
 # Words that are only ever written with capitals (London, Monday, IBM, I'm): shown that way in suggestions.
 for c in "I I'm I've I'll I'd".split():cased.setdefault(c.lower(),set()).add(c);cased[c.lower()].discard(c.lower())
 case=sorted(min(forms,key=lambda f:(f!=f.capitalize(),f)) for low,forms in cased.items() if low in words and low not in forms)
 (R/f'assets/{lang}_case.txt').write_text('\n'.join(case)+'\n')
 counts[lang]=len(words)
# Unicode fully-qualified catalog; keep all tone and joined variants searchable.
cat='';sub='';em=[]
for line in (R/'deps/emoji-test.txt').read_text().splitlines():
 if line.startswith('# group:'):cat=line.split(':',1)[1].strip()
 elif line.startswith('# subgroup:'):sub=line.split(':',1)[1].strip()
 elif '; fully-qualified' in line:
  left,right=line.split('#',1);codes=left.split(';')[0].strip().split();seq=''.join(chr(int(x,16)) for x in codes)
  m=re.search(r'E[0-9.]+ (.+)',right)
  if m:em.append({'e':seq,'n':m.group(1),'c':cat,'s':sub})
(R/'assets/emoji.json').write_text(json.dumps(em,ensure_ascii=False,separators=(',',':')))
counts['emoji_sequences']=len(em)
(R/'docs/DATA_COUNTS.json').write_text(json.dumps(counts,indent=2))
print(counts)

# Re-apply already bundled CLDR annotations after a dictionary/catalog refresh.
keys={}
for file in (R/"deps").glob("cldr-annotations*.json"):
 j=json.loads(file.read_text());c=j.get("annotations",j.get("annotationsDerived",{}))
 for emoji,o in c.get("annotations",{}).items():keys[emoji.replace("\ufe0f","") ]=" ".join(o.get("default",[]))
if keys:
 for o in em:o["k"]=keys.get(o["e"].replace("\ufe0f",""),"")
 (R/"assets/emoji.json").write_text(json.dumps(em,ensure_ascii=False,separators=(",",":")))
