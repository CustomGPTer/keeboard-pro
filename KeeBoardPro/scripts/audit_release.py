# SPDX-License-Identifier: GPL-3.0-only
# KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
from pathlib import Path
import json,zipfile,subprocess,re,hashlib
R=Path(__file__).resolve().parents[1];import re as _re;apk=R/('KeeBoardPro_'+_re.search(r'android:versionName="([^"]+)"',(R/'AndroidManifest.xml').read_text()).group(1).replace('.','_').replace('-','_')+'.apk');lines=[]
def check(value,label):
 lines.append(('PASS ' if value else 'FAIL ')+label)
 if not value:raise AssertionError(label)
with zipfile.ZipFile(apk) as z:
 names=z.namelist();check(z.getinfo('resources.arsc').compress_type==zipfile.ZIP_STORED,'Resource table stored uncompressed for Android 11+');check(not any('/signing/' in n or n.endswith(('.p12','.jks','.java')) or 'password.txt' in n for n in names),'No signing keys, passwords or source files in APK')
 emojis=json.loads(z.read('assets/emoji.json'));check(len(emojis)==3963,'3,963 complete emoji sequences bundled');check(sum('k' in e for e in emojis)==3963,'Offline search keywords bundled for every emoji')
 for lang in ['en_GB','en_US']:check(len(z.read('assets/'+lang+'.txt').splitlines())>120000,'Comprehensive bundled '+lang+' dictionary')
 check(len(json.loads(z.read('assets/media.json')))==60,'60 original offline media items')
 check('assets/voice-model.zip' in names,'Offline English voice model included for first use')
 check('assets/NotoColorEmoji.ttf' in names,'Emoji font bundled')
 for n in ['en_site.txt','en_quiet.txt','en_next_first.txt']:check('assets/'+n in names,n+' bundled')
 check(1500<len(z.read('assets/emoji_words.txt').splitlines())<3000,'Emoji suggestion words bundled')
 for name in ['libvosk.so','libjnidispatch.so']:
  n='lib/arm64-v8a/'+name;check(n in names,'ARM64 '+name+' included')
  data=z.read(n);import struct
  phoff=struct.unpack_from('<Q',data,32)[0];phentsize,phnum=struct.unpack_from('<HH',data,54);align=[]
  for i in range(phnum):
   off=phoff+i*phentsize
   if struct.unpack_from('<I',data,off)[0]==1:align.append(struct.unpack_from('<Q',data,off+48)[0])
  check(align and min(align)>=16384,name+' ELF supports 16 KB memory pages')
package=(R/'docs/PACKAGE.txt').read_text();check("minSdkVersion:'29'" in package,'Minimum Android 10');check("targetSdkVersion:'36'" in package,'Targets Android 16 APIs');perms=re.findall("uses-permission: name='([^']+)'",package);check(set(perms)=={'android.permission.RECORD_AUDIO','android.permission.VIBRATE','android.permission.RECEIVE_BOOT_COMPLETED','android.permission.USE_BIOMETRIC'},'Only microphone, vibration, start-up notice and fingerprint permissions');check('android.permission.INTERNET' not in perms,'No INTERNET permission');check('android.permission.SCHEDULE_EXACT_ALARM' not in perms and 'android.permission.USE_EXACT_ALARM' not in perms,'No exact-alarm permission');check("package: name='com.jonjackson.keeboardpro'" in package,'Package com.jonjackson.keeboardpro');check("application-label:'KeeBoard Pro'" in package,'App name KeeBoard Pro')
cert=subprocess.run([str(R/'toolchain/jdk/bin/java'),'-jar',str(R/'toolchain/sdk/build-tools/37.0.0/lib/apksigner.jar'),'verify','--print-certs',str(apk)],capture_output=True,text=True).stdout;check('CN=KeeBoard Pro' in cert,'Signed with the KeeBoard Pro key, not the KeeBoard key');check('38bc8b2048b91620d918994d4ddc25df08e6c1744d83c180c5896a9d02d4125b' not in cert,'KeeBoard signing certificate not reused')
check(not any('translat' in n.lower() for n in names if n.startswith('assets/')),'No bundled translation assets or models')
lines.append('SHA256 '+hashlib.sha256(apk.read_bytes()).hexdigest());(R/'docs/RELEASE_AUDIT.txt').write_text('\n'.join(lines)+'\n');print('\n'.join(lines))
