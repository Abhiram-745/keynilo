import cv2, numpy as np, sys, math, os
from scipy import ndimage as nd
F=4096/1400; W,H=1392,638; S=.84; CX,CY=962,562
L=cv2.imread('L.png',cv2.IMREAD_UNCHANGED).astype(np.float32); F=L.shape[1]/1400
L[...,3]/=255; hills=cv2.imread('hills-0.png',cv2.IMREAD_UNCHANGED).astype(np.float32)[:H]
yy,xx=np.mgrid[0:H,0:W].astype(np.float32)
# the hole where the 3D lock stood is dark grass
a=hills[...,3]/255; rgb=hills[...,:3]; dark=(yy>495)&(yy<575)&(xx>770)&(xx<1160)&((rgb.max(2)<120)|(rgb[...,2]>rgb[...,0]*.86)); dark=nd.binary_dilation(dark,iterations=5)
rgb[dark]=0; f=cv2.GaussianBlur(rgb*(~dark)[...,None]*(a>.9)[...,None],(0,0),16)/np.maximum(cv2.GaussianBlur(((~dark)&(a>.9)).astype(np.float32),(0,0),16),1e-3)[...,None]
rgb=np.where(dark[...,None],f*np.array([.84,.68,.72]),rgb); m=cv2.GaussianBlur(dark.astype(np.float32),(0,0),4)[...,None]; rgb=rgb*(1-m)+cv2.GaussianBlur(rgb,(0,0),5)*m; a=np.where(dark,1,a)
LAND=np.dstack([rgb*a[...,None],a]).astype(np.float32)
Q=[(80,40,680,660),(740,40,1390,660),(90,740,690,1360),(770,740,1390,1360)]       # the four pictures on the sheet
POSE=[]; BITS=[]; low=[cv2.GaussianBlur(L[...,3],(0,0),.6)]
for x0,y0,x1,y1 in Q:
    c=tuple(slice(round(p*F),round(q*F)) for p,q in((y0,y1),(x0,x1))); l=L[c].copy(); lab,n=nd.label(l[...,3]>.25); z=nd.sum(np.ones_like(lab),lab,range(1,n+1)); big=1+int(np.argmax(z)); ids=[(float(z[i]),i+1) for i in range(n) if i+1!=big and z[i]>150]
    keep=nd.binary_dilation(lab==big,iterations=4); own=l.copy(); own[...,3]*=keep; bits=[]
    for zz,i in ids:
        w=np.argwhere(lab==i); (b0,a0),(b1,a1)=w.min(0),w.max(0); k=nd.binary_dilation(lab==i,iterations=4); q=l.copy(); q[...,3]*=k; bits.append(((a0+a1)/2/F+x0,(b0+b1)/2/F+y0,(a1-a0)/F,(b1-b0)/F,zz,q))
    POSE.append(own); BITS.append(sorted(bits,key=lambda b:b[0]))
if __name__=='__main__' and sys.argv[1]=='parts':
    for k in range(4): print(k,[tuple(round(v) for v in b[:5]) for b in BITS[k]])
# picture 2: the key comes off the lock, and the clay behind its blade is filled in
x0,y0,_,_=Q[1]; h,w=POSE[1].shape[:2]; Y,X=np.mgrid[0:h,0:w]; X=X/F+x0; Y=Y/F+y0
def zone(p): m=np.zeros((h,w),np.uint8); cv2.fillPoly(m,[np.round((np.array(p)-(x0,y0))*F).astype(np.int32)],1); return m>0
KEYZ=[(755,440),(765,400),(800,376),(840,378),(868,398),(880,430),(900,443),(990,462),(1002,472),(998,492),(976,494),(977,528),(958,527),(946,523),(922,518),(922,486),(890,480),(870,484),(845,503),(810,508),(775,490)]
key=zone(KEYZ); src=POSE[1]; hsv=cv2.cvtColor(np.clip(src[...,:3],0,255).astype(np.uint8),cv2.COLOR_BGR2HSV).astype(int)
body=(X>898)&(hsv[...,0]>8)&(hsv[...,0]<30)&(hsv[...,1]>150); metal=key&~nd.binary_opening(body,iterations=2); metal=nd.binary_fill_holes(nd.binary_opening(metal,iterations=3)) if False else nd.binary_opening(metal,iterations=3); lab,n=nd.label(metal); metal=lab==1+np.argmax(nd.sum(metal,lab,range(1,n+1)))
KEY=src.copy(); KEY[...,3]=np.minimum(src[...,3],cv2.GaussianBlur((cv2.GaussianBlur(metal.astype(np.float32),(0,0),3)>.5).astype(np.float32),(0,0),1.6))
hide=nd.binary_dilation(metal,iterations=round(7*F/2.9*1.6))&(X>895); shadowed=(X>895)&(X<1008)&(Y>436)&(Y<548); hide|=shadowed; bare=src.copy(); r0,r1=round((432-y0)*F),round((552-y0)*F)
t=((Y-432)/(552-432)).clip(0,1)[...,None]; top,bot=cv2.GaussianBlur(src,(0,0),1)[r0],cv2.GaussianBlur(src,(0,0),1)[r1]; mix=top[None]*(1-t)+bot[None]*t; bare=np.where(hide[...,None],mix,src); bare[...,3]*=~(metal&(X<895)); bare[...,3]*=(X>868)|(Y<370)
if __name__=='__main__' and sys.argv[1]=='parts':
    pre=lambda a:cv2.resize((a[...,:3]*a[...,3:]+np.array([251,166,189])*(1-a[...,3:])).clip(0,255).astype(np.uint8),(620,600),interpolation=cv2.INTER_AREA)
    l=np.zeros((H,W,3))+np.array([251,166,189]); l=l*(1-LAND[...,3:])+LAND[...,:3]; cv2.imwrite('zz.png',np.hstack([pre(bare),pre(KEY),cv2.resize(l.clip(0,255).astype(np.uint8),(1309,600))]))
POSE[1]=bare
for l in [*POSE,KEY]: l[...,:3]*=l[...,3:]
# small versions for a clean picture: 1 unit of the sheet is S pixels on the card
D_=2.0; small=lambda l:cv2.resize(l,None,fx=D_/F,fy=D_/F,interpolation=cv2.INTER_AREA)
POSE=[small(l) for l in POSE]; KEY=small(KEY)
SPARK=[]
for k in range(4):
    out=[]
    for b in BITS[k]:
        q=b[5].copy(); g=q[...,:3].mean(2,keepdims=True); q[...,:3]=np.clip(np.array([214,243,255])*(g/200)**.8,0,255); q[...,:3]*=q[...,3:]; out.append((*b[:5],small(q)))
    SPARK.append(out)
BASE=[(352,627),(1080,622),(384,1322),(1080,1324)]; HOLE=[(352,520),(1067,515),(389,1205),(1083,1200)]
TAG=[((180,318),(236,262),74),((942,296),(1005,250),74),((186,1042),(246,975),76),((884,1042),(944,975),76)]; BOX=[((536,302),(480,325),82),((1262,318),(1202,330),84),((536,972),(480,995),82),((1236,980),(1180,1000),82)]
smooth=lambda t:np.clip(t,0,1)**2*(3-2*np.clip(t,0,1))
def rot(px,py,c,a): co,s=math.cos(math.radians(a)),math.sin(math.radians(a)); x,y=px-c[0],py-c[1]; return co*x-s*y+c[0], s*x+co*y+c[1]
def draw(a,layer,k,base=None,ang=0,sq=(1,1),to=(0,0),tag=0,box=0,own=None,clip=None,fade=1):
    "Puts a piece of picture k on the grass: own = (point, turn, (scale along, across), shift, axis) moves the piece by itself before the lock's own movement."
    b=BASE[k]; x=(xx-CX-to[0])/S; y=(yy-CY-to[1])/S; x,y=rot(x,y,(0,0),-ang); x=x/sq[0]+b[0]; y=y/sq[1]+b[1]; X,Y=x,y
    if own:
        p,t,(sx,sy),sh,axis=own; x=x-sh[0]; y=y-sh[1]; x,y=rot(x,y,p,-t-axis); x=(x-p[0])/sx+p[0]; y=(y-p[1])/sy+p[1]; x,y=rot(x,y,p,axis)
    for (c,p,r),t in ((TAG[k],tag),(BOX[k],box)):
        if t and not own:
            for _ in range(1): w=smooth(1-(np.hypot(x-c[0],y-c[1])-r)/26); u,v=rot(x,y,p,-t); x=x+w*(u-x); y=y+w*(v-y)
    x0,y0=Q[k][:2]; o=cv2.remap(layer,((x-x0)*D_).astype(np.float32),((y-y0)*D_).astype(np.float32),cv2.INTER_AREA if 0 else cv2.INTER_LINEAR,borderValue=0)
    if clip is not None: o*=smooth((clip-X)/4+.5)[...,None]
    return a*(1-o[...,3:]*fade)+o*fade
# a blink: the closed eyes of picture 4 on the open eyes
def shut(k,eyes):
    l=POSE[k].copy(); h,w=l.shape[:2]; Y,X=np.mgrid[0:h,0:w]; X=X/D_+Q[k][0]; Y=Y/D_+Q[k][1]
    for (cx,cy,r),(sx,sy) in zip(eyes,((1003,1092),(1129,1073))):
        dx,dy=X-cx,Y-cy; e=cv2.remap(POSE[3],((sx+dx-Q[3][0])*D_).astype(np.float32),((sy+dy-Q[3][1])*D_).astype(np.float32),cv2.INTER_LINEAR); d=np.hypot(dx,dy); near=(d<r+13)&(d>r+1)&(l[...,3]>.9)&(l[...,2]>150)&(l[...,1]>110)&(l[...,0]<90); w=near.astype(np.float32); skin=cv2.GaussianBlur(l[...,:3]*w[...,None],(0,0),16)/np.maximum(cv2.GaussianBlur(w,(0,0),16),1e-4)[...,None]
        m=cv2.GaussianBlur((d<r).astype(np.float32),(0,0),1.6)[...,None]; line=np.clip((e[...,2:3]-60)/95,0,1); q=l.copy(); q[...,:3]=skin*line+e[...,:3]*(1-line); l=l*(1-m)+q*m
    return l
SHUT={0:shut(0,((284,390,35),(417,389,35))),1:shut(1,((1017,377,33),(1138,390,34))),2:shut(2,((306,1088,35),(430,1068,35)))}
wall=cv2.imread('/home/user/keynilo/landing/img/clay/field-lilac.webp').astype(np.float32); kk=max(W/wall.shape[1],W*.5/wall.shape[0]); wall=cv2.resize(wall,None,fx=kk,fy=kk,interpolation=cv2.INTER_AREA); lo=round((wall.shape[0]+W*.5)/2); le=(wall.shape[1]-W)//2; wall=wall[lo-H:lo,le:le+W]
N=120; START=[0,26,54,82,112]; WHO=[0,1,2,3,0]
wob=lambda t,a,p,d:a*math.exp(-t/d)*math.cos(2*math.pi*t/p) if t>=0 else 0
def frame(i,clear=False):   # clear: without the wall of the card behind it
    j=max(j for j in range(5) if i>=START[j]); k=WHO[j]; t=i-START[j]; left=(START+[N])[j+1]-1-i
    if j==4: t=t
    if j==0: t+=8; left=(START[1]-1-i)
    ang=0; sx=sy=1; tag=box=0; up=0
    breath=math.sin(2*math.pi*i/15); sy*=1+.008*breath; sx*=1-.006*breath
    if j in(1,2,3,4) and t<9: q=(.09,.05,-.035,-.02,.015,.008,-.005,0,0)[t]*(1.25 if j==2 else 1); sy*=1+q; sx*=1-q*.7
    if left<2 and j!=4: sy*=(.95,.975)[left]; sx*=(1.035,1.015)[left]
    tag=3*math.sin(2*math.pi*i/20)+(wob(t,4,8,5) if j else 0); box=2*math.sin(2*math.pi*i/24+1)+(wob(t,-3,7,5) if j else 0)
    if k==1: tag*=.45
    if k==0: ang=1.6*math.sin(2*math.pi*i/30); ang*=min(1,(i if j==0 else 0)/3+ (0 if j==0 else 1)); 
    if j==1: ang=-1.2*math.sin(2*math.pi*t/28)
    if j==2: ang=5+wob(t,-7,8,6)
    if j==3: ang=5+4.2*math.sin(2*math.pi*(t)/15)*min(1,t/4,left/3); hop=abs(math.sin(math.pi*t/7.5))*min(1,left/3); up=-7*hop; sy*=1+.02*hop
    blinked=(j==0 and i in(11,12)) or (j==1 and t in(3,4)) or (j==2 and t in(12,13))
    # the key glides in, slips into the keyhole, turns, and later slides out again
    keyed=0; slide=0; turn=1; kz=1; drift=0
    if j==1:
        u=t-3
        if u>=0: keyed=1; kz=(.3,.75,1.1,1.0)[min(u,3)]; slide=-150+150*smooth((u-1)/9); slide+=0 if u<11 else 0; drift=5*math.sin(u/2.6)*(1-smooth((u-8)/3)); ins=smooth((u-11)/4); slide+=132*ins
        if t>=20: turn=(.62,.2,-.35,-.8,-1,-1,-1,-1)[t-20]
        if t==19: slide+=0
    if j==2 and t<13: keyed=1; turn=-1; slide=132-170*smooth((t-6)/6); kz=1 if t<9 else (1,.95,.7,.35)[t-9]
    a=LAND.copy()
    a=draw(a,SHUT[k] if blinked else POSE[k],k,None,ang,(sx,sy),(0,up),tag,box)
    if keyed:
        ax=12.; ca,sa=math.cos(math.radians(ax)),math.sin(math.radians(ax)); hole=HOLE[k]; dx,dy=hole[0]-1067,hole[1]-515
        L_=KEY; b=BASE[k]; sh=(slide*ca+dx,slide*sa*.6+dy+drift+(-4 if slide<60 else 14))
        # the key lives on picture 2, so its place is worked out from there
        a=key_on(a,k,ang,(sx,sy),(0,up),sh,(kz,kz*turn),ax,hole[0]+3 if slide>40 else None)
    if j==2:
        for n_,(x,y,w,h,z,q) in enumerate(SPARK[2]):
            s0=1+(round((x-458)/16) if 450<x<660 else 2+n_%3); u=t-s0
            if u<0: continue
            z_=(.4,1.25,1.05,1)[min(u,3)]*(1 if left>2 else (.0,.4,.8)[left]); hopy=-7*max(0,math.sin((t*1.0-x/26)*.9))*(450<x<660)
            if z_>.05: a=draw(a,q,2,None,4,(1,1),(6,8),own=((x,y),7*math.sin(t/2+x),(z_,z_),(0,hopy),0))
    if j==3:
        for n_,(x,y,w,h,z,q) in enumerate(SPARK[3]):
            u=t-1-(n_*3)%7
            if u<0: continue
            heart=n_ in(1,4); z_=(.3,.9,1.3,1.1)[min(u,3)]*(1 if u<3 else 1+.16*math.sin(u*.8+n_)); z_*=1 if left>2 else (0,.4,.8)[left]; rise=-1.1*u if heart else 0
            if z_>.05: a=draw(a,q,3,None,0,(1,1),(0,0),own=((x,y),(9*math.sin(u/3+n_)) if heart else 5*u,(z_,z_),(4*math.sin(u/4+n_),rise-2*math.sin(u/3)),0))
    return a if clear else wall*(1-a[...,3:])+a[...,:3]
def key_on(a,k,ang,sq,to,sh,scale,axis,clip):
    b=BASE[k]; x=(xx-CX-to[0])/S; y=(yy-CY-to[1])/S; x,y=rot(x,y,(0,0),-ang); x=x/sq[0]+b[0]; y=y/sq[1]+b[1]; X=x
    p=(915,460); x=x-sh[0]; y=y-sh[1]; x,y=rot(x,y,p,-axis); sy=scale[1] if abs(scale[1])>.05 else .05; x=(x-p[0])/scale[0]+p[0]; y=(y-p[1])/sy+p[1]; x,y=rot(x,y,p,axis)
    g=lambda ox,oy:cv2.remap(KEY,((x-ox-Q[1][0])*D_).astype(np.float32),((y-oy-Q[1][1])*D_).astype(np.float32),cv2.INTER_LINEAR,borderValue=0)
    o=g(0,0); s=cv2.GaussianBlur(g(6,9)[...,3],(0,0),4); lim=1 if clip is None else smooth((clip-X)/4+.5); s*=lim; s*=smooth((X-(b[0]-172))/8)*(yy<540); a=a*np.dstack([1-.33*s]*3+[np.ones_like(s)])
    o=o*(lim[...,None] if clip is not None else 1); return a*(1-o[...,3:])+o
if __name__=='__main__':
    mode=sys.argv[1]
    if mode=='sheet':
        fr=[frame(int(i)).clip(0,255).astype(np.uint8)[:,500:1392] for i in sys.argv[2].split(',')]; c=int(sys.argv[3])
        while len(fr)%c: fr.append(fr[-1]*0)
        o=np.vstack([np.hstack(fr[i:i+c]) for i in range(0,len(fr),c)]); cv2.imwrite('zz.png',cv2.resize(o,None,fx=1980/o.shape[1],fy=1980/o.shape[1],interpolation=cv2.INTER_AREA))
    elif mode!='parts':
        os.makedirs(mode,exist_ok=True)
        for i in range(N): cv2.imwrite(f'{mode}/padlock-{i}.png',(frame(i)+.5).clip(0,255).astype(np.uint8))
