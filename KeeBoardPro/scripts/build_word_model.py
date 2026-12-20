# SPDX-License-Identifier: GPL-3.0-only
# KeeBoard Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
# Forks must keep the torusapps.com credit. See NOTICE.
import msgpack,gzip,math,sys,collections
SS='deps/symspell/'
gb=[l.strip() for l in open('assets/en_GB.txt',encoding='utf-8') if l.strip()]
us=[l.strip() for l in open('assets/en_US.txt',encoding='utf-8') if l.strip()]
vocab=set(w.lower() for w in gb)|set(w.lower() for w in us)
d=msgpack.load(gzip.open('deps/wordfreq/large_en.msgpack.gz'),raw=False)
z={}
for i,b in enumerate(d[1:]):
    for w in b:
        w=w.replace('’',"'")
        if w in vocab and w not in z: z[w]=max(0,round((9-i/100)*10))
print('vocab',len(vocab),'with freq',len(z))
with open('assets/en_freq.txt','w',encoding='utf-8') as f:
    for w in sorted(z): f.write(f'{w}\t{z[w]}\n')
uni={}
for l in open(SS+'frequency_dictionary_en_82_765.txt'):
    w,c=l.split();uni[w]=int(c)
N=sum(uni.values())
raw=collections.defaultdict(dict);tot=collections.Counter();tn=collections.Counter()
for l in open(SS+'frequency_bigramdictionary_en_243_342.txt'):
    x,y,c=l.split();c=int(c);raw[x][y]=c;tot[x]+=c;tn[y]+=c
NB=sum(tn.values());K=17.4
nexts=collections.defaultdict(list)
for x in raw:
    if x not in vocab or x not in uni: continue
    D=max(tot[x],K*uni[x])
    for y,c in raw[x].items():
        if y not in vocab or y not in uni: continue
        p=c/D; boost=math.log10(p/(tn[y]/NB))
        zss=math.log10(uni[y]/N)+9
        adj=math.log10(p)+0.6*((z.get(y,0)/10)-zss)
        nexts[x].append((adj,y,boost))
lines=0;pairs=0
with open('assets/en_next.txt','w',encoding='utf-8') as f:
    for a in sorted(nexts):
        L=sorted(nexts[a],reverse=True)
        keep=[(b,bo) for i,(p,b,bo) in enumerate(L) if bo>0.1 or i<8]
        if not keep: continue
        f.write(a+'\t'+' '.join(f'{b}:{max(0,min(30,round(bo*10)))}' for b,bo in keep)+'\n');lines+=1;pairs+=len(keep)
print('prev words',lines,'pairs',pairs)
