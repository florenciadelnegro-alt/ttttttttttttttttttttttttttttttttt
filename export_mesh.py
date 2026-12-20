import sys,re,struct,json,numpy as np
from scipy.spatial import cKDTree
import fast_simplification as fs
src,outdir=sys.argv[1],sys.argv[2]
BODY_TRIS=int(sys.argv[3]) if len(sys.argv)>3 else 28000
WHEEL_TRIS=int(sys.argv[4]) if len(sys.argv)>4 else 3500
SCALE=0.5
V=[];F=[];FO=[];FM=[];obj=mat=''
for l in open(src,errors='replace'):
    c=l[:2]
    if c=='v ': V.append(l.split()[1:4])
    elif c=='f ':
        if re.match('back_drop|Studio|sun',mat) or re.match('Background|Light|alights',obj): continue
        i=[int(t.split('/')[0]) for t in l.split()[1:]]
        i=[x-1 if x>0 else len(V)+x for x in i]
        for k in range(1,len(i)-1): F.append((i[0],i[k],i[k+1]));FO.append(obj);FM.append(mat)
    elif c=='o ': obj=l[2:].strip()
    elif l[:6]=='usemtl': mat=l[7:].strip()
V=np.array(V,float);F=np.array(F);FO=np.array(FO);FM=np.array(FM)
fb=np.array(['Front_Bumper' in o or 'Front_Head' in o for o in FO])
if V[F[fb]][:,:,2].mean()<0: V=V*[-1,1,-1]
iswheel=np.array([bool(re.match('Wheels|Rubber|Spokes|Bolt|Hub',o)) for o in FO])
# colour classes: (rgb, flag) flag 0 normal,1 paint,2 emissive
PAINT=((200,20,30),1);BLACK=((24,24,27),0);GLASS=((28,42,56),0);CHROME=((196,200,210),0)
SILVER=((165,168,176),0);DGRAY=((52,52,58),0);TIRE=((18,18,20),0);WHITE=((255,250,228),2);LENS=((150,165,180),0);PLATE=((235,235,235),0)
def cls(o,m):
    if o.startswith(('Grill','Left_and_Right_Grill')): return DGRAY
    if 'Rear_Splitters' in o: return DGRAY
    if 'Number_Plate' in o and 'slot' not in o: return PLATE
    if 'Exhaust' in o: return SILVER
    if o.startswith('Wheels'): return SILVER
    if o.startswith('Rubber'): return PAINT[0:0] or ((200,20,30),0) if m=='Gloss_Red' else TIRE
    if o.startswith(('Spokes','Hub','Bolt')): return BLACK
    if m.startswith('White_Light'): return WHITE
    if m=='Gloss_Red': return PAINT
    if m in('Mirror',): return CHROME
    if m.startswith(('Windows','Glass')): return GLASS if o.startswith('Body') else LENS
    if m in('Material.005','Material.006','Material.007'): return CHROME
    return BLACK
keys={}
fcls=[]
for o,m in zip(FO,FM):
    k=(o,m)
    if k not in keys: keys[k]=cls(o,m)
    fcls.append(keys[k])
fcol=np.array([c[0] for c in fcls],np.uint8);fflag=np.array([c[1] for c in fcls],np.uint8)
body=~iswheel
ymin_w=V[F[iswheel]][:,:,1].min()
bb=V[F[body]].reshape(-1,3);cx=(bb[:,0].min()+bb[:,0].max())/2;cz=(bb[:,2].min()+bb[:,2].max())/2
V=(V-[cx,ymin_w,cz])*SCALE
def weld(Fm):
    u=np.unique(Fm);rem=np.full(len(V),-1);rem[u]=np.arange(len(u));P=V[u];T=rem[Fm]
    q=np.round(P*1e4).astype(np.int64);_,first,inv=np.unique(q,axis=0,return_index=True,return_inverse=True)
    P=P[first];T=inv.reshape(-1)[T]
    ok=(T[:,0]!=T[:,1])&(T[:,1]!=T[:,2])&(T[:,0]!=T[:,2]);return P,T[ok],ok
def cluster(P,T,g):
    q=np.floor(P/g).astype(np.int64);_,first,inv=np.unique(q,axis=0,return_index=True,return_inverse=True);inv=inv.reshape(-1)
    C=np.zeros((len(first),3));np.add.at(C,inv,P);C/=np.bincount(inv)[:,None]
    T2=inv[T];ok=(T2[:,0]!=T2[:,1])&(T2[:,1]!=T2[:,2])&(T2[:,0]!=T2[:,2])
    return C,T2,ok
def build(Fm,col,flag,target,center=None,agg=5,clus=0):
    P,T,ok=weld(Fm);col=col[ok];flag=flag[ok]
    if clus:
        P0,T0=P,T;P,T,ok2=cluster(P,T,clus);col=col[ok2];flag=flag[ok2];T=T[ok2]
    cen0=P[T].mean(1)
    if len(T)>target:
        P2,T2=fs.simplify(P.astype(np.float32),T.astype(np.int32),target_reduction=1-target/len(T),agg=agg)
        for _ in range(4):
            if len(T2)<=target*1.08: break
            P2,T2=fs.simplify(P2.astype(np.float32),T2.astype(np.int32),target_reduction=1-target/len(T2),agg=8)
        P2=P2.astype(float);T2=T2.astype(int)
    else: P2,T2=P,T
    cen=P2[T2].mean(1);_,nn=cKDTree(cen0).query(cen)
    c2=col[nn];f2=flag[nn]
    tri=P2[T2];fn=np.cross(tri[:,1]-tri[:,0],tri[:,2]-tri[:,0]);ar=np.linalg.norm(fn,axis=1);fn=fn/(ar[:,None]+1e-20)
    keep=ar>1e-9;tri,fn,ar,T2,c2,f2=tri[keep],fn[keep],ar[keep],T2[keep],c2[keep],f2[keep]
    adj=[[] for _ in range(len(P2))]
    for t in range(len(T2)):
        for v in T2[t]: adj[v].append(t)
    N=np.zeros((len(T2),3,3));ct=np.cos(np.radians(50))
    for t in range(len(T2)):
        for j in range(3):
            a=np.array(adj[T2[t][j]]);m=fn[a]@fn[t]>ct
            s=(fn[a][m]*ar[a][m][:,None]).sum(0);n=np.linalg.norm(s);N[t,j]=s/n if n>0 else fn[t]
    if center is not None: tri=tri-center
    return tri,N,c2,f2
def write(path,tri,N,c,f):
    with open(path,'wb') as o:
        o.write(b'MSTG');o.write(struct.pack('<i',len(tri)))
        o.write(tri.astype('<f4').tobytes());o.write(N.astype('<f4').tobytes())
        o.write(np.repeat(c,3,axis=0).reshape(len(tri),3,3).astype(np.uint8).tobytes());o.write(f.astype(np.uint8).tobytes())
import os;os.makedirs(outdir,exist_ok=True)
isb=(FO=='Body_Cube.001');main=body&isb;acc=body&~isb&~np.array([o.startswith('Arches') for o in FO])
BODYT=int(sys.argv[5]) if len(sys.argv)>5 else 26000
r1=build(F[main],fcol[main],fflag[main],BODYT,agg=3);res=[r1]
for o in sorted(set(FO[acc])):
    sel=acc&(FO==o);n=int(sel.sum());ratio=1.0 if o.startswith(('Grill','Left_and_Right')) else (0.12 if 'Head_Lights' in o else 1.0)
    res.append(build(F[sel],fcol[sel],fflag[sel],max(150,int(n*ratio)) if ratio<1 else 10**9,agg=7,clus=(0.03 if o.startswith(('Grill','Left_and_Right')) else 0)))
tri,N,c,f=[np.concatenate([r[i] for r in res]) for i in range(4)];r2=(tri[len(r1[0]):],);write(outdir+'/body.bin',tri,N,c,f);print('body tris',len(r1[0]),'+',len(r2[0]))
# wheels: right side (x>0)
tire=np.array([o.startswith('Rubber') or o.startswith('Wheels') for o in FO])
cent=V[F].mean(1);dims={}
for name,sgn in(('front',1),('rear',-1)):
    sel=iswheel&(cent[:,0]>0)&(cent[:,2]*sgn>0)
    pts=V[F[sel&tire]].reshape(-1,3);lo,hi=pts.min(0),pts.max(0);cen=(lo+hi)/2;rad=(hi[1]-lo[1])/2
    t,Nn,cc,ff=build(F[sel],fcol[sel],fflag[sel],WHEEL_TRIS,center=cen);write(f'{outdir}/wheel_{name}.bin',t,Nn,cc,ff)
    dims[name]=(cen,rad);print('wheel',name,len(t),cen,rad)
al=V[F[body]].reshape(-1,3);lo,hi=al.min(0),al.max(0)
J=f'''package com.example.mustangmod;

public final class MustangDims {{
    private MustangDims() {{}}
    public static final float FRONT_X = {dims['front'][0][0]:.4f}f, FRONT_Y = {dims['front'][0][1]:.4f}f, FRONT_Z = {dims['front'][0][2]:.4f}f, FRONT_R = {dims['front'][1]:.4f}f;
    public static final float REAR_X = {dims['rear'][0][0]:.4f}f, REAR_Y = {dims['rear'][0][1]:.4f}f, REAR_Z = {dims['rear'][0][2]:.4f}f, REAR_R = {dims['rear'][1]:.4f}f;
    public static final float WIDTH = {hi[0]-lo[0]:.4f}f, HEIGHT = {hi[1]:.4f}f, LENGTH = {hi[2]-lo[2]:.4f}f;
}}
'''
open(outdir+'/MustangDims.java','w').write(J);print(J)
