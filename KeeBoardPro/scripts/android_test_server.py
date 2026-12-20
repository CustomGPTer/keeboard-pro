# SPDX-License-Identifier: GPL-3.0-only
# KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
from pathlib import Path
import os,time,json,subprocess,urllib.request,zipfile
R=Path(__file__).resolve().parents[1];base=Path('/tmp/keeboard-android-test');control=R.parent/'android-control';control.mkdir(exist_ok=True)
p=base/'platform-tools/adb'
if not p.exists():
 with urllib.request.urlopen('https://dl.google.com/android/repository/platform-tools-latest-linux.zip',timeout=90) as r:data=r.read()
 z=base/'platform-tools.zip';z.write_bytes(data)
 with zipfile.ZipFile(z) as archive:archive.extractall(base)
 z.unlink()
for folder in ['emulator','platform-tools']:
 for f in (base/folder).rglob('*'):
  if f.is_file():
   with f.open('rb') as h:head=h.read(4)
   if head==b'\x7fELF':f.chmod(0o755)
sdk=next((line.split('=',1)[1] for line in (base/'system-image/x86_64/build.prop').read_text().splitlines() if line.startswith('ro.build.version.sdk=')),'29')
avds=base/'avd';avd=avds/'KeeTest.avd';avd.mkdir(parents=True,exist_ok=True)
(avds/'KeeTest.ini').write_text(f'avd.ini.encoding=UTF-8\npath={avd}\ntarget=android-{sdk}\n')
(avd/'config.ini').write_text(f'''avd.ini.encoding=UTF-8
abi.type=x86_64
hw.cpu.arch=x86_64
hw.cpu.ncore=2
hw.ramSize=1024
hw.lcd.width=1080
hw.lcd.height=1920
hw.lcd.density=420
hw.keyboard=yes
hw.mainKeys=no
hw.gpu.enabled=yes
hw.gpu.mode=swiftshader_indirect
image.sysdir.1={base}/system-image/x86_64/
disk.dataPartition.size=2147483648
showDeviceFrame=no
PlayStore.enabled=false
fastboot.forceColdBoot=yes
''')
user=avd/'userdata-qemu.img'
if not user.exists():
 with user.open('wb') as f:f.truncate(2*1024**3)
 subprocess.run([str(base/'emulator/bin64/mkfs.ext4'),'-F','-q',str(user)],check=True)
env=os.environ.copy();env.update(ANDROID_AVD_HOME=str(avds),ANDROID_SDK_ROOT=str(base))
log=open(control/'emulator.log','w')
cmd=[str(base/'emulator/emulator'),'-avd','KeeTest','-data',str(user),'-no-window','-no-audio','-no-snapshot','-no-boot-anim','-show-kernel','-accel','off','-gpu','swiftshader_indirect','-memory','1024','-no-metrics','-port','5554']
emu=subprocess.Popen(cmd,env=env,stdout=log,stderr=subprocess.STDOUT)
adb=str(base/'platform-tools/adb');subprocess.run([adb,'start-server'],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
start=time.monotonic();ready=False
try:
 while emu.poll() is None:
  if not ready:
   r=subprocess.run([adb,'shell','getprop','sys.boot_completed'],capture_output=True,timeout=12)
   if r.stdout.strip()==b'1':ready=True;print('ANDROID_BOOT_READY',flush=True)
   (control/'status.json').write_text(json.dumps({'ready':ready,'elapsed_seconds':int(time.monotonic()-start),'emulator_pid':emu.pid}))
  if not ready:
   time.sleep(1);continue
  for path in sorted(control.glob('command-*.json')):
   target=path.with_suffix('.out')
   if target.exists():continue
   data=json.loads(path.read_text())
   if data.get('shutdown'):target.write_text('stopped');raise KeyboardInterrupt
   try:
    args=data['args'];r=subprocess.run([adb]+args,capture_output=True,timeout=data.get('timeout',120))
    if data.get('binary'):Path(data['binary']).write_bytes(r.stdout);target.write_text(json.dumps({'code':r.returncode,'bytes':len(r.stdout),'stderr':r.stderr.decode(errors='replace')}))
    else:target.write_text(json.dumps({'code':r.returncode,'stdout':r.stdout.decode(errors='replace'),'stderr':r.stderr.decode(errors='replace')}))
   except Exception as e:target.write_text(json.dumps({'error':str(e)}))
  time.sleep(.5 if ready else 2)
finally:
 print("EMULATOR_EXIT",emu.poll(),flush=True)
 emu.terminate()
 try:emu.wait(timeout=10)
 except subprocess.TimeoutExpired:emu.kill()
 subprocess.run([adb,'kill-server'],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
