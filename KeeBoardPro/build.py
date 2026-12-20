#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
"""KeeBoard Pro self-contained offline Android build, written for this project.
Requires only Python 3 and the bundled Linux x86_64 JDK / Android build tools.
No Gradle repositories, network access, Android Studio, or external signing keys.
"""
from pathlib import Path
import subprocess,os,zipfile,shutil,hashlib,json,secrets,sys
R=Path(__file__).resolve().parent;T=R/'toolchain';B=T/'sdk/build-tools/37.0.0';J=T/'jdk/bin';A=T/'sdk/platforms/android-37.2/android.jar';O=R/'build';O.mkdir(exist_ok=True)
for folder in [J,B]:
 for p in folder.iterdir():
  if p.is_file() and not p.suffix:p.chmod(p.stat().st_mode|0o111)
def run(*a,stdout=None):subprocess.run(list(map(str,a)),check=True,cwd=R,stdout=stdout)
for name in ['vosk','jna']:
 dest=R/'deps'/name
 if not (dest/'classes.jar').is_file():
  with zipfile.ZipFile(R/f'deps/{name}.aar') as z:z.extractall(dest)
sign=R/'signing';sign.mkdir(exist_ok=True);key=sign/'KeeBoardPro_Release.p12';password=sign/'password.txt'
if not key.exists():
 if password.exists():raise RuntimeError('Restore the original key; refusing to generate a new key for an existing identity')
 password.write_text(secrets.token_urlsafe(32)+'\n');password.chmod(0o600)
 run(J/'keytool','-genkeypair','-storetype','PKCS12','-keystore',key,'-storepass:file',password,'-alias','keeboardpro-release','-keyalg','RSA','-keysize','3072','-validity','10000','-dname','CN=KeeBoard Pro, O=Jonathan Jackson, C=GB');key.chmod(0o600)
key.chmod(0o600);password.chmod(0o600)
run(B/'aapt2','compile','--dir',R/'res','-o',O/'resources.zip')
run(B/'aapt2','link','--manifest',R/'AndroidManifest.xml','-I',A,'--min-sdk-version','29','--target-sdk-version','36','--java',O/'generated','-A',R/'assets','-0','ttf','-0','zip','-o',O/'resources.apk',O/'resources.zip')
classes=O/'classes';shutil.rmtree(classes,ignore_errors=True);classes.mkdir()
libs=[R/'deps/vosk/classes.jar',R/'deps/jna/classes.jar']
sources=list((R/'src').rglob('*.java'))+list((O/'generated').rglob('*.java'))
run(J/'javac','-source','11','-target','11','-encoding','UTF-8','-Xlint:-options','-classpath',os.pathsep.join(map(str,[A]+libs)),'-d',classes,*sources)
with zipfile.ZipFile(O/'code.jar','w') as z:
 for p in classes.rglob('*.class'):z.write(p,p.relative_to(classes))
dex=O/'dex';dex.mkdir(exist_ok=True)
run(J/'java','-Xmx1g','-cp',B/'lib/d8.jar','com.android.tools.r8.D8','--release','--min-api','29','--lib',A,'--output',dex,O/'code.jar',*libs)
with zipfile.ZipFile(O/'resources.apk') as source,zipfile.ZipFile(O/'unsigned.apk','w') as out:
 for n in source.namelist():out.writestr(n,source.read(n),compress_type=zipfile.ZIP_STORED if (n.endswith(('.ttf','.zip')) or n=='resources.arsc') else zipfile.ZIP_DEFLATED)
 for p in dex.glob('classes*.dex'):out.write(p,p.name,compress_type=zipfile.ZIP_DEFLATED)
 for abi in ['arm64-v8a','armeabi-v7a','x86_64']:
  for name in ['vosk','jna']:
   for p in (R/f'deps/{name}/jni/{abi}').glob('*.so'):out.write(p,f'lib/{abi}/{p.name}',compress_type=zipfile.ZIP_STORED)
run(B/'zipalign','-f','-P','16','4',O/'unsigned.apk',O/'aligned.apk')
import re
VERSION=re.search(r'android:versionName="([^"]+)"',(R/'AndroidManifest.xml').read_text()).group(1)
apk=R/('KeeBoardPro_'+VERSION.replace('.','_').replace('-','_')+'.apk')
run(J/'java','-jar',B/'lib/apksigner.jar','sign','--ks',key,'--ks-key-alias','keeboardpro-release','--ks-pass','file:'+str(password),'--v1-signing-enabled','true','--v2-signing-enabled','true','--v3-signing-enabled','true','--out',apk,O/'aligned.apk')
(R/'docs').mkdir(exist_ok=True)
with open(R/'docs/APK_VERIFICATION.txt','w') as f:run(J/'java','-jar',B/'lib/apksigner.jar','verify','--verbose','--print-certs',apk.name,stdout=f)
with open(R/'docs/ALIGNMENT.txt','w') as f:run(B/'zipalign','-c','-P','16','-v','4',apk.name,stdout=f)
with open(R/'docs/PACKAGE.txt','w') as f:run(B/'aapt2','dump','badging',apk.name,stdout=f)
(R/'docs/SHA256.txt').write_text(hashlib.sha256(apk.read_bytes()).hexdigest()+'  '+apk.name+'\n')
print('Built and verified:',apk,apk.stat().st_size,'bytes')
