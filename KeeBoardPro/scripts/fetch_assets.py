# SPDX-License-Identifier: GPL-3.0-only
# KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
from pathlib import Path
from concurrent.futures import ThreadPoolExecutor
import urllib.request,hashlib,json,zipfile
root=Path(__file__).resolve().parents[1]
items={
'deps/vosk.aar':'https://repo.maven.apache.org/maven2/com/alphacephei/vosk-android/0.3.75/vosk-android-0.3.75.aar',
'deps/jna.aar':'https://repo.maven.apache.org/maven2/net/java/dev/jna/jna/5.18.1/jna-5.18.1.aar',
'assets/voice-model.zip':'https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip',
'assets/NotoColorEmoji.ttf':'https://raw.githubusercontent.com/googlefonts/noto-emoji/main/2D/fonts/NotoColorEmoji.ttf',
'deps/emoji-test.txt':'https://unicode.org/Public/emoji/latest/emoji-test.txt',
'deps/en_GB.dic':'https://raw.githubusercontent.com/wooorm/dictionaries/main/dictionaries/en-GB/index.dic',
'deps/en_GB.aff':'https://raw.githubusercontent.com/wooorm/dictionaries/main/dictionaries/en-GB/index.aff',
'deps/en_US.dic':'https://raw.githubusercontent.com/wooorm/dictionaries/main/dictionaries/en/index.dic',
'deps/en_US.aff':'https://raw.githubusercontent.com/wooorm/dictionaries/main/dictionaries/en/index.aff',
'licenses/English_UK.txt':'https://raw.githubusercontent.com/wooorm/dictionaries/main/dictionaries/en-GB/license',
'licenses/English_US.txt':'https://raw.githubusercontent.com/wooorm/dictionaries/main/dictionaries/en/license',
'licenses/Noto_Emoji.txt':'https://raw.githubusercontent.com/googlefonts/noto-emoji/main/LICENSE',
'licenses/Vosk.txt':'https://raw.githubusercontent.com/alphacep/vosk-api/master/COPYING',
'licenses/JNA.txt':'https://raw.githubusercontent.com/java-native-access/jna/master/LICENSE',
'licenses/Unicode.txt':'https://www.unicode.org/license.txt',
'deps/jna.pom':'https://repo.maven.apache.org/maven2/net/java/dev/jna/jna/5.18.1/jna-5.18.1.pom',
'deps/vosk.pom':'https://repo.maven.apache.org/maven2/com/alphacephei/vosk-android/0.3.75/vosk-android-0.3.75.pom',
}
def fetch(item):
 name,url=item;p=root/name
 if p.exists() and p.stat().st_size>0:return (name,url,p.stat().st_size,hashlib.sha256(p.read_bytes()).hexdigest())
 try:
  with urllib.request.urlopen(url,timeout=90) as r:data=r.read()
  p.write_bytes(data)
  print(name,len(data),flush=True)
  return (name,url,len(data),hashlib.sha256(data).hexdigest())
 except Exception as e:print('FAILED',name,str(e),flush=True);return(name,url,0,str(e))
with ThreadPoolExecutor(max_workers=5) as pool:out=list(pool.map(fetch,items.items()))
(root/'docs/ASSET_SOURCES.json').write_text(json.dumps(out,indent=2))
for name in ['jna','vosk']:
 p=root/f'deps/{name}.aar'
 if p.exists():
  with zipfile.ZipFile(p) as z:z.extractall(root/f'deps/{name}')
