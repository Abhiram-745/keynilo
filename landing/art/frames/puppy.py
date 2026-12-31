import cv2, numpy as np, sys, math
from scipy import ndimage as nd
from poly import *
Z=960; X0,Y0,SPAN=10,10,948; K=Z/SPAN           # the part of a panel that the film shows
T=lambda p:[((x-X0)*K,(y-Y0)*K) for x,y in p]
def poly(p,soft=1.6,grow=0):
    m=np.zeros((Z*2,Z*2),np.uint8); cv2.fillPoly(m,[np.round(np.array(T(p))*2).astype(np.int32)],255); m=cv2.resize(m,(Z,Z),interpolation=cv2.INTER_AREA).astype(np.float32)/255
    if grow: m=np.clip(grow+.5-nd.distance_transform_edt(m<.5),0,1).astype(np.float32)
    return cv2.GaussianBlur(m,(0,0),soft) if soft else m
OFF=[0,0,4,4]                                     # panels 3 and 4 sit a little lower
P=[]
for k in range(4):
    a=cv2.imread(f'P{k}.png').astype(np.float32); s=1936/968
    M=np.array([[K/s,0,-X0*K],[0,K/s,-(Y0+OFF[k])*K]]); P.append(cv2.warpAffine(cv2.GaussianBlur(a,(0,0),.75),M,(Z,Z),flags=cv2.INTER_LINEAR,borderMode=cv2.BORDER_REPLICATE))
# the painted lines beside the tail go: the tail really moves
for k,boxes in {1:[(96,628,137,700)],2:[(102,650,146,712),(188,600,232,656)]}.items():
    for x0,y0,x1,y1 in boxes:
        i=tuple(slice(round((a-b)*K),round((c-b)*K)) for a,c,b in((y0,y1,Y0),(x0,x1,X0))); q=P[k][i].clip(0,255).astype(np.uint8); g=q.mean(2); m=(g<nd.maximum_filter(cv2.GaussianBlur(g,(0,0),2),31)-14)
        if x0==188: yy0,xx0=np.mgrid[0:q.shape[0],0:q.shape[1]]; m&=(yy0<(xx0-6)*2.4+8)
        P[k][i]=cv2.inpaint(q,nd.binary_dilation(m,iterations=3).astype(np.uint8),5,cv2.INPAINT_TELEA)
dn=lambda q,k:[(x,y-OFF[k]) for x,y in q]
HEAD=[dn(q,k) for k,q in enumerate(HEAD)]; BODY=[dn(q,k) for k,q in enumerate(BODY)]; TAIL=[dn(q,k) for k,q in enumerate(TAIL)]; BUB=[dn(q,k) for k,q in enumerate(BUB)]
yy,xx=np.mgrid[0:Z,0:Z].astype(np.float32); ux,uy=xx/K+X0,yy/K+Y0
def blue(a): h=cv2.cvtColor(np.clip(a,0,255).astype(np.uint8),cv2.COLOR_BGR2HSV).astype(int); return (h[...,0]>88)&(h[...,0]<112)&(h[...,1]>95)
def fill(a,hole):                                 # calm colours from around a hole
    o=a.copy(); known=(~hole).astype(np.float32); done=known>0
    out=a*known[...,None]; res=np.zeros_like(a); wsum=np.zeros((Z,Z),np.float32)
    for s in (3,7,15,31,63,120):
        w=cv2.GaussianBlur(known,(0,0),s); c=cv2.GaussianBlur(out,(0,0),s); g=w*(1-np.clip(wsum,0,1))*np.clip(w*20,0,1); g=np.clip(w*8,0,1)*(1-wsum); res+=c/np.maximum(w,1e-5)[...,None]*g[...,None]; wsum+=g
    res/=np.maximum(wsum,1e-5)[...,None]; o[hole]=res[hole]; return o
fig=[np.maximum.reduce([poly(q[k],0) for q in (HEAD,BODY,TAIL,BUB)]) for k in range(4)]
# the landscape without puppy: every place from the panels where nobody stands
holes=[]
for k in range(4):
    d=nd.distance_transform_edt(fig[k]<.5); h=d<8; h|=(uy>735)&(d<60)&(uy<888); 
    if k in(1,2): h|=(ux>98)&(ux<235)&(uy>585)&(uy<715)
    if k==2: h|=(ux>636)&(ux<735)&(uy>525)&(uy<625)
    holes.append(h)
wt=[cv2.GaussianBlur((~h).astype(np.float32),(0,0),4)*(~h) for h in holes]; w=sum(wt); none=w<.02
low=[cv2.GaussianBlur(p,(0,0),1) for p in P]
pick=np.argmax(np.stack([x+.01*(3-i) for i,x in enumerate(wt)]),0); plate=np.zeros_like(P[0]); tot=np.zeros((Z,Z),np.float32)
for k in range(4): g=cv2.GaussianBlur(((pick==k)&~none).astype(np.float32),(0,0),6)*(wt[k]>0); plate+=P[k]*g[...,None]; tot+=g
plate/=np.maximum(tot,1e-4)[...,None]; hole=none|(tot<1e-3)|((np.hypot(ux-380,uy-586)<16))
# the ground, the hills and the wall behind are filled on their own, so that their edges stay
edge=lambda *p:uy>np.interp(ux,*zip(*p))
ground=edge((0,722),(140,720),(330,690),(520,679),(640,685),(800,700),(968,712)); hill=~ground&(edge((0,548),(100,549),(180,562),(290,612),(360,660),(400,690))|edge((440,690),(470,610),(530,535),(600,492),(700,482),(760,505),(830,560),(968,560))); rest=~ground&~hill
parts=[]
for part in (ground,hill,rest): parts.append(fill(plate,hole|~part)); 
plate=sum(np.where(hole&part,1,0)[...,None]*q for q,part in zip(parts,(ground,hill,rest)))+plate*(~hole)[...,None]; plate=plate.astype(np.float32)
sf=cv2.GaussianBlur(plate,(0,0),2.2); hm=cv2.GaussianBlur(hole.astype(np.float32),(0,0),2)[...,None]; plate=plate*(1-hm)+sf*hm
grain=cv2.GaussianBlur(np.random.default_rng(1).normal(0,1,(Z,Z)),(0,0),1.2)
plate=plate+(hole[...,None]*grain[...,None]*9).astype(np.float32)
# shadows on the ground, as a factor on the landscape
def shade(k,a,b):
    r=np.clip(P[k].mean(2)/plate.mean(2),.3,1.02); hole=(fig[k]>0)|(nd.distance_transform_edt(fig[k]<.5)<3); r=fill(np.repeat(r[...,None],3,2).astype(np.float32),hole)[...,0]
    d=nd.distance_transform_edt(fig[k]<.5); z=np.clip((95-d)/40,0,1)*np.clip((uy-715)/40,0,1)*np.clip((905-uy)/20,0,1)*np.clip((ux-a)/25,0,1)*np.clip((b-ux)/70,0,1)
    return cv2.GaussianBlur((1+(np.minimum(r,1)-1)*z).astype(np.float32),(0,0),2.2)
SH=[shade(0,60,640),shade(1,60,625),shade(2,60,632),shade(3,60,575)]; SB=[shade(2,612,930),shade(3,560,930)]
RGBA=lambda a,m:np.dstack([a*m[...,None],m]).astype(np.float32)
# the closed eyes of the last panel, laid over the open ones for a blink
EYES=[[(497,516,45,42,3),(631,521,29,45,8)],[(455,436,46,42,-3),(602,418,28,41,2)],[(410,394,45,43,-10),(564,366,32,39,-4)]]; SRC=[(476,474,46,42),(636,528,40,40)]
def blink(k):
    a=P[k].copy()
    for (cx,cy,rx,ry,rot),(sx,sy,qx,qy) in zip(EYES[k],SRC):
        c,s=math.cos(math.radians(-rot-12)),math.sin(math.radians(-rot-12)); dx,dy=(ux-cx),(uy-cy); px=(c*dx-s*dy)*qx/rx*.92; py=(s*dx+c*dy)*.92
        e=cv2.remap(P[3],((sx+px-X0)*K).astype(np.float32),((sy+py-Y0)*K).astype(np.float32),cv2.INTER_CUBIC); r=np.sqrt((dx/rx)**2+(dy/ry)**2)
        up=(np.abs(ux-EYES[k][0][0])<30)&(uy<EYES[k][0][1]-44)&(uy>EYES[k][0][1]-54); same=(np.abs(dx)<rx*.6)&(dy<-ry*.75)&(dy>-ry*.95)
        e=e*np.clip(a[up].mean(0)/e[same].mean(0),.75,1.25); m=cv2.GaussianBlur(np.clip((1.04-r)*12,0,1).astype(np.float32),(0,0),1.2)[...,None]; a=a*(1-m)+e*m
    return a
def puppy(k,a):
    m=np.maximum(poly(HEAD[k]),np.maximum(poly(BODY[k]),poly(TAIL[k])))
    inside=nd.distance_transform_edt(m>.5); q=cv2.GaussianBlur(np.abs(P[k]-plate).max(2),(0,0),.8); q=(inside>9*K)|(q>24); q=nd.binary_opening(nd.binary_closing(q,iterations=2)&(m>.4),iterations=2)
    l,n=nd.label(q); q=l==1+np.argmax(nd.sum(q,l,range(1,n+1))); q=nd.binary_fill_holes(q); m=np.minimum(m,cv2.GaussianBlur((cv2.GaussianBlur(q.astype(np.float32),(0,0),1.8)>.5).astype(np.float32),(0,0),1.1))
    if k in(1,3):
        b=nd.binary_dilation(nd.binary_opening(blue(P[k])&(ux>540)&(uy>590),iterations=2),iterations=3); m=m*(1-cv2.GaussianBlur(b.astype(np.float32),(0,0),1.1))
    return RGBA(a,m)
DOG=[puppy(k,P[k]) for k in range(4)]; SHUT=[puppy(k,blink(k)) for k in range(3)]
b2=poly(BUB[2]); B2=RGBA(P[2],b2)
m3=poly(BUB[3]); hid=(poly(BUB[3],0)>.5)&~nd.binary_erosion(blue(P[3])|((np.hypot(ux-687,uy-735)<85)),iterations=3)&((uy<650)|(ux<600)); inner=fill(P[3],hid|(m3<.02)); 
top=np.array([T([p])[0] for p in dn([(566,690),(576,668),(606,648),(640,630),(672,618),(740,628),(797,646),(830,676),(841,712),(831,798),(811,842),(778,857),(740,858),(640,843),(578,861),(574,853),(586,833),(566,788)],0)])
mm=np.zeros((Z,Z),np.uint8); cv2.fillPoly(mm,[np.round(top).astype(np.int32)],255); mm=cv2.GaussianBlur(mm.astype(np.float32)/255,(0,0),1.3); core=nd.binary_opening(blue(P[3])&(poly(BUB[3],0)>.5),iterations=2)|(np.hypot(ux-687,uy-735)<85)|(hid&(mm>.5)); core=nd.binary_fill_holes(nd.binary_closing(core,iterations=4)); core=nd.binary_opening(core,iterations=9); m3=cv2.GaussianBlur((cv2.GaussianBlur(core.astype(np.float32),(0,0),4)>.5).astype(np.float32),(0,0),1.1); inner=np.where(((mm>.5)&~blue(P[3])&(np.hypot(ux-687,uy-735)>85))[...,None],fill(P[3],~(blue(P[3])&(poly(BUB[3],0)>.5))),P[3]); hid=(uy<690)|(ux<610); B3=RGBA(np.where(hid[...,None],inner,P[3]),m3)
red=np.zeros((Z,Z),np.uint8); cv2.fillPoly(red,[np.round(T(dn([(645,575),(647,553),(659,542),(674,546),(685,560),(700,554),(717,557),(723,571),(715,588),(692,603),(668,615),(655,597)],2))).astype(np.int32)],1); m=np.where(red>0,cv2.GC_PR_FGD,cv2.GC_BGD).astype(np.uint8); m[nd.binary_dilation(red,iterations=6)&(red==0)]=cv2.GC_PR_BGD; m[nd.binary_erosion(red,iterations=9)]=cv2.GC_FGD
cv2.grabCut(P[2].clip(0,255).astype(np.uint8),m,None,np.zeros((1,65)),np.zeros((1,65)),5,cv2.GC_INIT_WITH_MASK); red=nd.binary_opening((m==1)|(m==3),iterations=2); red=cv2.GaussianBlur((cv2.GaussianBlur(red.astype(np.float32),(0,0),2.5)>.55).astype(np.float32),(0,0),1); HEART=RGBA(P[2],red); HC=(684,572)
BOTH=RGBA(P[3],np.maximum(np.maximum(poly(HEAD[3]),np.maximum(poly(BODY[3]),poly(TAIL[3]))),poly(BUB[3])))
def smooth(t): t=np.clip(t,0,1); return t*t*(3-2*t)
WH=[smooth(1-nd.distance_transform_edt(poly(HEAD[k],0)<.5)/(62*K)).astype(np.float32) for k in range(4)]
BASE=[(188,728),(234,728),(236,732),(206,732)]
WT=[(smooth((b[0]+22-ux)/34)*smooth((800-uy)/45)*smooth((uy-556)/30)).astype(np.float32) for b in BASE]; NECK=[(430,610),(440,570),(440,560),(470,620)]
WP=(np.clip((ux-552)/70,0,1)*(uy<700)*(uy>570)*(1-WH[1])).astype(np.float32); WP=cv2.GaussianBlur(WP,(0,0),4)
def rot(px,py,c,a,dx=0,dy=0): co,s=math.cos(math.radians(a)),math.sin(math.radians(a)); x,y=px-c[0],py-c[1]; return co*x-s*y-x+dx, s*x+co*y-y+dy
near=lambda W,x,y:cv2.remap(W,((x-X0)*K).astype(np.float32),((y-Y0)*K).astype(np.float32),cv2.INTER_LINEAR)
def act(layer,k,head=(0,0,0),tail=0,paw=0,sq=1,dx=0,lean=0):
    "Turns head, tail and paw as whole pieces; the clay between them gives a little."
    X=ux-dx; Y=857-(857-uy)/sq; X=X-(857-Y)*lean; X=470+(X-470)*math.sqrt(sq)
    x,y=X.copy(),Y.copy()
    for _ in range(6):
        a,b=rot(x,y,NECK[k],head[2],head[0],head[1]); w=near(WH[k],x,y); c,d=rot(x,y,BASE[k],tail); v=near(WT[k],x,y); ex,ey=w*a+v*c,w*b+v*d
        if paw: e,f=rot(x,y,(548,640),paw); q=near(WP,x,y); ex+=q*e; ey+=q*f
        x,y=X-ex,Y-ey
    o=cv2.remap(layer,((x-X0)*K).astype(np.float32),((y-Y0)*K).astype(np.float32),cv2.INTER_CUBIC,borderValue=0)
    l,n=nd.label(o[...,3]>.02)
    if n>1: o*=(l==1+np.argmax(nd.sum(o[...,3],l,range(1,n+1))))[...,None]
    return o
def thing(layer,c,s=(1,1),a=0,to=(0,0)):
    co,si=math.cos(math.radians(-a)),math.sin(math.radians(-a)); dx,dy=ux-c[0]-to[0],uy-c[1]-to[1]; x=(co*dx-si*dy)/s[0]+c[0]; y=(si*dx+co*dy)/s[1]+c[1]
    return cv2.remap(layer,((x-X0)*K).astype(np.float32),((y-Y0)*K).astype(np.float32),cv2.INTER_CUBIC,borderValue=0)
def over(a,l): m=np.clip(l[...,3:],0,1); return a*(1-m)+l[...,:3]
SHIFT=[22,0,-4,10]; GO=[(-38,-48,-4),(-22,-12,-5),(88,82,13),(-32,-24,-11)]
N=120; START=[0,20,52,86]; END=[20,52,86,120]
def frame(i):
    k=max(j for j in range(4) if i>=START[j]); t=i-START[k]; left=END[k]-1-i
    nxt=GO[k]; prv=GO[k-1]; f=0; g=0; sq=1
    if left<3: f=(.3,.17,.06)[left]; sq=(.975,.965,.985)[left]
    if t<4: g=(-.26,-.08,.06,.02)[t]; sq=(1.03,1.022,.988,.996)[t]
    h=[nxt[q]*f+prv[q]*g for q in range(3)]; blinked=False; paw=0; tail=0; bs=1; bdx=0
    S=lambda p,a,ph=0:a*math.sin(2*math.pi*(i/p)+ph)
    calm=min(1,t/4,left/3)
    if k==0: tail=S(10,7); h[1]+=calm*5*math.sin(math.pi*min(1,t/16))**2; h[2]+=calm*2.6*math.sin(2*math.pi*t/20); blinked=t in(9,10); sq*=1+.005*math.sin(2*math.pi*t/20)
    if k==1:
        q=(t-4)%8; paw=(0,-5,-11,-13,-8,1.5,1,0)[q] if 4<=t<28 else 0; bs=(1,1,1,1,1,.962,.985,1)[q] if 4<=t<28 else 1; h[1]+=(0,-2,-4,-5,-2,5,3,0)[q] if 4<=t<28 else 0; h[2]+=calm*(0,-.6,-1.4,-1.6,-.6,1.4,.8,0)[q]; tail=S(5,13); blinked=t in(14,15)
    if k==2: tail=S(4,17); h[1]+=calm*-4*abs(math.sin(math.pi*t/8)); h[2]+=calm*3.2*math.sin(2*math.pi*t/16); blinked=t in(20,21); sq*=1+calm*.008*math.sin(2*math.pi*t/8)
    if k==3: tail=S(9,9); h[2]+=calm*1.7*math.sin(2*math.pi*t/17); h[1]+=calm*2*math.sin(2*math.pi*t/17+1); sq*=1+calm*.009*math.sin(2*math.pi*t/17)
    if k==2 and left<3: bdx=(-26,-12,-3)[left]
    if k==3: bdx=(12,4,-1,0)[t] if t<4 else (10,4,0)[left] if left<3 else 0
    if k==0 and t<3: bdx=(-20,-7,0)[t]
    a=plate*(np.roll(SH[k],round(SHIFT[k]*K),1)*np.roll(SB[k==3],round((bdx+(10 if k==3 else -3))*K),1))[...,None]
    one=k==3 and t>=3 and left>=3
    dog=act((BOTH if one else SHUT[k] if blinked else DOG[k]),k,h,tail,paw,sq,SHIFT[k])
    bub=thing(B2,(740,857),(1.06,1.03),0,(-41+bdx,0)) if k==3 else thing(B2,(740,857),(1/math.sqrt(bs),bs),0,(-3+bdx,0))
    if not one: a=over(a,bub)
    # a heart rises out of the bubble, floats up and pops
    u=i-50
    if 0<=u<32:
        z=(.25,.55,.85,1.08,1.12,1.04)[u] if u<6 else 1 if u<28 else (1.1,1.18,.7,.3)[u-28]; rise=smooth(min(1,u/9)); a0=(4+58*rise); y=690-118*rise-max(0,u-9)*3.6
        hh=thing(HEART,HC,(z,z),7*math.sin(u/3.2),(740+7*math.sin(u/4)-HC[0],y-HC[1])); 
        if u<5: a=over(over(a,hh),bub) if u<3 else over(a,hh)
        else: a=over(a,hh)
    return over(a,dog)*np.array([1.12,1.055,1.04])   # a little sunnier, like the wall of the card
if __name__=='__main__':
    mode=sys.argv[1]
    if mode=='parts': cv2.imwrite('zz.png',np.hstack([plate,frame(100),over(plate*0+np.array([255,0,255]),over(plate*0,SHUT[1])*0+0) if 0 else over(plate,SHUT[1])])[:, :])
    elif mode=='sheet':
        ids=[int(x) for x in sys.argv[2].split(',')]; c=int(sys.argv[3]); w=int(sys.argv[4]); fr=[cv2.resize(np.clip(frame(i),0,255).astype(np.uint8),(w,w),interpolation=cv2.INTER_AREA) for i in ids]
        while len(fr)%c: fr.append(fr[-1]*0)
        cv2.imwrite('zz.png',np.vstack([np.hstack(fr[i:i+c]) for i in range(0,len(fr),c)]))
    else:
        import os; os.makedirs(mode,exist_ok=True)
        for i in range(N): cv2.imwrite(f'{mode}/puppy-hug-{i}.png',np.clip(frame(i)+.5,0,255).astype(np.uint8))
