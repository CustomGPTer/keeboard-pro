# SPDX-License-Identifier: GPL-3.0-only
# KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
import urllib.request,zipfile,xml.etree.ElementTree as E,os,sys
from pathlib import Path
base=Path('/tmp/keeboard-android-test');base.mkdir(exist_ok=True)
api=sys.argv[1] if len(sys.argv)>1 else '29'
def get(url,name):
 p=base/name
 if not p.exists():
  with urllib.request.urlopen(url,timeout=60) as r,open(p,'wb') as f:
   import shutil;shutil.copyfileobj(r,f)
 print(name,p.stat().st_size,flush=True);return p
try:
 p=get('https://dl.google.com/android/repository/emulator-linux_x64-14433334.zip','emulator.zip')
 with zipfile.ZipFile(p) as z:z.extractall(base)
 p.unlink()
 xml=get('https://dl.google.com/android/repository/sys-img/android/sys-img2-3.xml','images.xml')
 tree=E.parse(xml)
 package=next(x for x in tree.getroot() if x.tag.endswith('remotePackage') and x.attrib.get('path')==f'system-images;android-{api};default;x86_64')
 urls=[x.text for x in package.iter() if x.tag=='url'];url=next((u for u in urls if u.endswith('-linux.zip')),urls[0])
 print(url,flush=True)
 p=get('https://dl.google.com/android/repository/sys-img/android/'+url,'system-image.zip')
 with zipfile.ZipFile(p) as z:z.extractall(base/'system-image')
 p.unlink()
except Exception as e:print(type(e).__name__,str(e),flush=True)
