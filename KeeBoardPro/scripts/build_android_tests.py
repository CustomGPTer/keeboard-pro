# SPDX-License-Identifier: GPL-3.0-only
# KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
from pathlib import Path
import subprocess,zipfile,os
R=Path(__file__).resolve().parents[1];B=R/'toolchain/sdk/build-tools/37.0.0';J=R/'toolchain/jdk/bin';A=R/'toolchain/sdk/platforms/android-37.2/android.jar';T=R/'build/android-tests';T.mkdir(exist_ok=True)
def run(*a):subprocess.run(list(map(str,a)),check=True)
run(B/'aapt2','link','--manifest',R/'tests/android/AndroidManifest.xml','-I',A,'-o',T/'manifest.apk')
(T/'classes').mkdir(exist_ok=True)
run(J/'javac','-source','11','-target','11','-encoding','UTF-8','-classpath',os.pathsep.join(map(str,[A,R/'build/classes'])),'-d',T/'classes',*list((R/'tests/android').glob('*.java')))
with zipfile.ZipFile(T/'tests.jar','w') as z:
 for p in (T/'classes').rglob('*.class'):z.write(p,p.relative_to(T/'classes'))
(T/'dex').mkdir(exist_ok=True)
run(J/'java','-cp',B/'lib/d8.jar','com.android.tools.r8.D8','--min-api','29','--lib',A,'--classpath',R/'build/code.jar','--output',T/'dex',T/'tests.jar')
with zipfile.ZipFile(T/'manifest.apk') as a,zipfile.ZipFile(T/'unsigned.apk','w') as z:
 for n in a.namelist():z.writestr(n,a.read(n))
 for p in (T/'dex').glob('*.dex'):z.write(p,p.name)
run(B/'zipalign','-f','4',T/'unsigned.apk',T/'aligned.apk')
run(J/'java','-jar',B/'lib/apksigner.jar','sign','--ks',R/'signing/KeeBoardPro_Release.p12','--ks-key-alias','keeboardpro-release','--ks-pass','file:'+str(R/'signing/password.txt'),'--out',T/'KeeBoard_Validation.apk',T/'aligned.apk')
print(T/'KeeBoard_Validation.apk')
