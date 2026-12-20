import re,json,difflib,unicodedata,collections,sys
L=open(sys.argv[1]).read().split('\n')
rows=[];pe=dm=None
for l in L[1:]:
    if l.startswith('ΜΑΡΙΝΕΣ'): break
    if re.match(r'^(Π\.Ε\.|ΠΕΡ\.)',l): pe=re.sub(r'\s*\[\d+\]','',l).replace('Π.Ε. ','').replace('ΠΕΡ. ',''); continue
    if l.startswith('Δήμο'): dm=l; continue
    if dm: rows.append(dict(pe=pe,dm=dm,el=l))
def strip(s): return ''.join(c for c in unicodedata.normalize('NFD',s) if unicodedata.category(c)!='Mn')
M=[('ου','ou'),('ού','ou'),('αι','ai'),('ει','ei'),('οι','oi'),('μπ','b'),('ντ','d'),('γγ','ng'),('γκ','gk'),('ευ','ev'),('αυ','av'),('θ','th'),('χ','ch'),('ψ','ps'),('ξ','x')]
S=dict(zip('αβγδεζηικλμνοπρσςτυφω','avgdezhiklmnoprsstyfo'));S['η']='i';S['υ']='y';S['φ']='f';S['ω']='o'
def tr(s):
    s=strip(s.lower())
    for a,b in M: s=s.replace(strip(a),b)
    return ''.join(S.get(c,c) for c in s)
def norm(s): return re.sub(r'[^a-z0-9 ]',' ',tr(s)).split()
def key(s):
    s=' '.join(norm(s)); 
    for a,b in [('y','i'),('h','i'),('kh','ch'),('w','o'),('ph','f'),('ee','i'),('ou','u'),('j','i')]: s=s.replace(a,b)
    return s
d=json.load(open(sys.argv[2]));fs=[f['attributes'] for f in d['features'] if f['attributes']['Type']=='Beach']
bodies=collections.defaultdict(list)
for f in fs: bodies[(f['Management_Body'] or '').strip()].append(f)
def dkey(dm): return key(re.sub(r'^Δήμο[υς]\s+','',dm))
def sim(a,b):
    a,b=key(a),key(b)
    r=difflib.SequenceMatcher(None,a,b).ratio()
    ta,tb=set(a.split()),set(b.split())
    if ta and tb: r=max(r, len(ta&tb)/min(len(ta),len(tb))*0.95)
    return r
# municipality mapping
dms=sorted(set(r['dm'] for r in rows))
dmap={}
for dm in dms:
    k=dkey(dm); best=max(bodies, key=lambda b: difflib.SequenceMatcher(None,k[:7],key(b)[:7]).ratio()+0.3*difflib.SequenceMatcher(None,k,key(b)).ratio())
    dmap[dm]=best
# assign: global greedy over all pairs, municipality bonus
pairs=[]
for i,r in enumerate(rows):
    parts=[r['el']]+r['el'].split('/')
    for j,f in enumerate(fs):
        s=max(sim(p,f['Site_Name']) for p in parts)
        if dmap[r['dm']]==f['Management_Body']: s+=0.25
        elif s<0.8: continue
        pairs.append((s,i,j))
pairs.sort(reverse=True); ui=set(); uj=set(); m={}
for s,i,j in pairs:
    if i in ui or j in uj or s<0.55: continue
    ui.add(i);uj.add(j);m[j]=(i,s)
print('matched',len(m),'of',len(fs),'english;',len(rows),'greek', file=sys.stderr)
out=[]
for j,f in enumerate(fs):
    i,s=m.get(j,(None,0))
    r=rows[i] if i is not None else {}
    out.append(dict(id=f['Unique_ID'],en=f['Site_Name'].strip(),el=r.get('el'),pe=r.get('pe'),dm=r.get('dm'),body=f['Management_Body'],lat=f['Latitude'],lon=f['Longitude'],score=round(s,2)))
json.dump(out,open(sys.argv[3],'w'),ensure_ascii=False,indent=0)
low=[o for o in out if o['score']<0.85]
for o in sorted(low,key=lambda o:o['score'])[:60]: print(o['score'],o['en'],'|',o['el'],'|',o['dm'],'|',o['body'])
