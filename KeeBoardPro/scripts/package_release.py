# SPDX-License-Identifier: GPL-3.0-only
# KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
from pathlib import Path
import zipfile,sys
R=Path(__file__).resolve().parents[1];D=R.parent/'deliverables';D.mkdir(exist_ok=True)
private='--private' in sys.argv
import re;TAG=re.search(r'android:versionName="([^"]+)"',(R/'AndroidManifest.xml').read_text()).group(1).replace('.','_').replace('-','_')
name=f'KeeBoard_PRIVATE_Recovery_{TAG}.zip' if private else f'KeeBoard_Source_Code_{TAG}.zip'
with zipfile.ZipFile(D/name,'w',zipfile.ZIP_DEFLATED,compresslevel=6) as z:
 for p in sorted(R.rglob('*')):
  rel=p.relative_to(R)
  if not p.is_file() or rel.parts[0] in ['build','toolchain'] or '__pycache__' in rel.parts or p.name.endswith('.idsig') or (len(rel.parts)>1 and rel.parts[0]=='deps' and rel.parts[1] in ['jna','vosk']):continue
  if not private and (rel.parts[0]=='signing' or p.suffix=='.apk'):continue
  z.write(p,'KeeBoard/'+str(rel))
 if private:
  tc=(R/'toolchain').resolve()
  for p in sorted(tc.rglob('*')):
   if p.is_file():z.write(p,'KeeBoard/toolchain/'+str(p.relative_to(tc)))
print(str(D/name),(D/name).stat().st_size,flush=True)
