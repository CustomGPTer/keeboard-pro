# SPDX-License-Identifier: GPL-3.0-only
# KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
from pathlib import Path
import urllib.request,json,hashlib
R=Path(__file__).resolve().parents[1];keywords={};sources=[]
for name in ['cldr-annotations-full','cldr-annotations-derived-full']:
 url='https://raw.githubusercontent.com/unicode-org/cldr-json/main/cldr-json/'+name+'/annotations/en/annotations.json'
 if 'derived' in name:url=url.replace('/annotations/en/annotations.json','/annotationsDerived/en/annotations.json')
 try:
  with urllib.request.urlopen(url,timeout=45) as f:data=f.read()
  (R/('deps/'+name+'.json')).write_bytes(data)
  j=json.loads(data);container=j.get('annotations',j.get('annotationsDerived',{}));entries=container.get('annotations',{})
  for emoji,o in entries.items():keywords[emoji.replace('\ufe0f','')]=' '.join(o.get('default',[]))
  sources.append({'url':url,'bytes':len(data),'sha256':hashlib.sha256(data).hexdigest()})
 except Exception as e:print(name,str(e))
a=json.loads((R/'assets/emoji.json').read_text());updated=0
for o in a:
 k=keywords.get(o['e'].replace('\ufe0f',''),'')
 if k:o['k']=k;updated+=1
(R/'assets/emoji.json').write_text(json.dumps(a,ensure_ascii=False,separators=(',',':')))
(R/'docs/EMOJI_KEYWORD_SOURCES.json').write_text(json.dumps(sources,indent=2));print('Search keywords added to',updated,'emoji sequences')
