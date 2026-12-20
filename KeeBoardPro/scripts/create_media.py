# SPDX-License-Identifier: GPL-3.0-only
# KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
import math,json
root=Path(__file__).resolve().parents[1];d=root/'assets/media';d.mkdir(exist_ok=True)
fontpath='/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
font=ImageFont.truetype(fontpath,28);small=ImageFont.truetype(fontpath,17)
labels=['Hello','Thank you','Good morning','Good night','Love you','Miss you','Well done','Happy birthday','Congratulations','Sorry','Good luck','See you soon','Thinking of you','Have a great day','Cheers','You are amazing','Get well soon','Sending hugs','Yes!','No worries','Coffee time','On my way','Happy weekend','Take care']
colors=['#a8c7fa','#f5b9d0','#f4d08a','#b7dfcd','#c3b4ef','#9bd7e5']
def heart(draw,cx,cy,size,color):
 points=[]
 for i in range(100):
  t=i/99*2*math.pi;x=16*math.sin(t)**3;y=13*math.cos(t)-5*math.cos(2*t)-2*math.cos(3*t)-math.cos(4*t);points.append((cx+x*size/32,cy-y*size/32))
 draw.polygon(points,fill=color)
def face(draw,cx,cy,r,style=0,phase=0):
 draw.ellipse((cx-r,cy-r,cx+r,cy+r),fill='#ffcd50',outline='#e9aa31',width=3)
 if style%4==0:
  for x in [cx-r*.34,cx+r*.34]:heart(draw,x,cy-r*.17,r*.45,'#eb5477')
 elif style%4==1:
  for x in [cx-r*.34,cx+r*.34]:draw.arc((x-r*.16,cy-r*.32,x+r*.16,cy+r*.05),180,350,fill='#342f38',width=5)
 elif style%4==2:
  for x in [cx-r*.34,cx+r*.34]:draw.rounded_rectangle((x-r*.23,cy-r*.3,x+r*.23,cy+r*.01),radius=6,fill='#343542')
  draw.line((cx-r*.2,cy-r*.18,cx+r*.2,cy-r*.18),fill='#343542',width=4)
 else:
  for x in [cx-r*.34,cx+r*.34]:draw.ellipse((x-5,cy-r*.26,x+5,cy-r*.05),fill='#343542')
 draw.arc((cx-r*.43,cy-r*.17,cx+r*.43,cy+r*.56),0,180,fill='#583535',width=5)
def make(label,index,phase=0,combo=False):
 im=Image.new('RGB',(384,300),colors[index%len(colors)]);dr=ImageDraw.Draw(im)
 for i in range(7):
  x=(i*71+index*19)%384;y=(i*53+index*7)%180;dr.ellipse((x-4,y-4,x+4,y+4),fill='#ffffff')
 bob=math.sin(phase*2*math.pi)*5;face(dr,192,112+bob,66,index,phase)
 if combo:
  heart(dr,116,74,45,'#ef5d86');heart(dr,272,76,45,'#ef5d86');dr.ellipse((175,22,210,56),fill='#fff5d4')
 else:
  for k in range(3):
   x=78+k*112;y=40+math.sin((phase+k/3)*math.pi*2)*12;dr.line((x-6,y,x+6,y),fill='#ffffff',width=3);dr.line((x,y-6,x,y+6),fill='#ffffff',width=3)
 words=label.split();lines=[''];
 for word in words:
  t=(lines[-1]+' '+word).strip()
  if dr.textlength(t,font=font)>345:lines.append(word)
  else:lines[-1]=t
 for i,line in enumerate(lines):dr.text((192,220+i*32),line,font=font,fill='#273245',anchor='mm')
 dr.text((192,284),'KeeBoard',font=small,fill='#43536c',anchor='mm')
 return im
catalog=[]
for i,label in enumerate(labels):
 name=f'greeting_{i:02}.gif';frames=[make(label,i,k/10) for k in range(10)];frames[0].save(d/name,save_all=True,append_images=frames[1:],duration=100,loop=0,optimize=True);catalog.append({'file':name,'kind':'gif','tags':label.lower()+' greeting animated happy message'})
 name=f'sticker_{i:02}.png';make(label,i).save(d/name,optimize=True);catalog.append({'file':name,'kind':'sticker','tags':label.lower()+' smile face greeting sticker'})
for i,label in enumerate(['Love and sunshine','Happy hugs','Super happy','You are a star','Heart eyes','Sending love','Party smile','Warm wishes','Smile and shine','Big thank you','Positive vibes','Best friends']):
 name=f'combo_{i:02}.png';make(label,i,combo=True).save(d/name,optimize=True);catalog.append({'file':name,'kind':'sticker','tags':label.lower()+' emoji combination sticker heart happy face'})
(root/'assets/media.json').write_text(json.dumps(catalog,indent=2))
print(len(catalog),'original media items')
