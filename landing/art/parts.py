"""Cuts what has to come loose out of the flat pictures: two typing fingers each for the teenager and the grandmother, and
the parcel. What was hidden behind them is painted in. Writes img/parts-*.webp and prints the places that alive.js needs.
Run: python3 landing/art/parts.py (numpy, scipy, pillow)."""
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy import ndimage as nd
A=str(Path(__file__).parent.parent/'img')+'/'
done={}
def load(n): return np.array(Image.open(A+n).convert('RGBA')).astype(np.float32)
def spline(pts,n=14):
    p=np.array(pts,float);m=len(p);o=[]
    for i in range(m):
        a,b,c,d=p[i-1],p[i],p[(i+1)%m],p[(i+2)%m]
        for t in np.linspace(0,1,n,endpoint=False):
            o.append(.5*((2*b)+(c-a)*t+(2*a-5*b+4*c-d)*t*t+(3*b-3*c+d-a)*t**3))
    return o
def shape(size,pts,smooth=True,blur=0):
    w,h=size;S=4;im=Image.new('L',(w*S,h*S));q=spline(pts) if smooth else pts
    ImageDraw.Draw(im).polygon([(x*S,y*S) for x,y in q],fill=255)
    im=im.resize((w,h),Image.LANCZOS)
    if blur: im=im.filter(ImageFilter.GaussianBlur(blur))
    return np.array(im).astype(np.float32)/255
def solid(rgb,good):  # spread good colours outwards so edges carry no trace of what was behind
    i=nd.distance_transform_edt(~good,return_distances=False,return_indices=True)
    return rgb[i[0],i[1]]
def soft(mask,s=.8): # smooth a jagged mask
    m=nd.gaussian_filter(nd.zoom(mask.astype(np.float32),4,order=1),s*4)
    m=np.clip((m-.5)*5+.5,0,1);h,w=mask.shape
    return m[:h*4,:w*4].reshape(h,4,w,4).mean((1,3))
def rgba(rgb,a): return np.dstack([rgb,a*255]).clip(0,255).astype(np.uint8)
def over(b,rgb,a):
    ba=b[...,3]/255;o=a+ba*(1-a);c=(rgb*a[...,None]+b[...,:3]*(ba*(1-a))[...,None])/np.maximum(o,1e-4)[...,None]
    return np.dstack([c,o*255])
# (name, crop offset, box to clear, fingers: polygon (2x crop coordinates), clone shift, knuckle)
jobs={
 'teen':((300,500),[
   dict(poly=[(425,385),(440,345),(480,322),(560,320),(620,326),(650,345),(655,375),(640,402),(600,408),(530,414),(470,424),(435,425)],shift=(31,-98),keep=470),
   dict(poly=[(662,372),(672,345),(715,334),(775,342),(830,365),(850,400),(835,440),(812,455),(770,430),(720,412),(680,402)],shift=(41,-130),keep=-800)]),
 'gran':((80,420),[
   dict(poly=[(140,395),(155,350),(200,328),(270,320),(315,332),(328,358),(315,385),(270,394),(210,405),(165,430),(142,425)],shift=(-37,-100),keep=172),
   dict(poly=[(360,330),(372,303),(410,295),(470,303),(530,325),(570,365),(570,405),(545,418),(500,400),(440,380),(385,364)],shift=(-42,-115),keep=-505)])}
for n,(o,fs) in jobs.items():
    a=load(f'art-{n}.webp');H,W=a.shape[:2];rgb=a[...,:3];r,g,b=rgb[...,0],rgb[...,1],rgb[...,2]
    skin=(r>150)&(r-g>45)&(g-b>10)&(a[...,3]>250)
    skin=nd.binary_opening(nd.binary_closing(skin,iterations=2),iterations=2)
    base=a.copy();pieces=[]
    good=nd.binary_erosion(skin,iterations=2);col=solid(rgb,good)
    for f in fs:
        P=shape((W,H),[(o[0]+x/2,o[1]+y/2) for x,y in f['poly']])
        m=soft(skin)*P
        pieces.append(rgba(col,m))
        # behind the finger: the phone, cloned from above along its own slant
        k=o[0]+abs(f['keep'])/2;xs=np.arange(W)[None]
        side=np.clip((xs-k)*(1 if f['keep']>0 else -1)/3+.5,0,1)
        hole=np.clip(nd.gaussian_filter(nd.binary_dilation(m>.05,iterations=2).astype(np.float32),.7),0,1)*side
        dx,dy=round(f['shift'][0]/2),round(f['shift'][1]/2)
        src=np.roll(np.roll(a,-dx,1),-dy,0)
        ring=nd.binary_dilation(m>.05,iterations=9)&~nd.binary_dilation(m>.05,iterations=4)&(np.abs(src[...,:3]-a[...,:3]).max(-1)<40)
        src=src.copy();src[...,:3]+=np.median((a-src)[ring][:,:3],0) if ring.sum()>50 else 0
        base=over(base,src[...,:3],hole*(src[...,3]/255))
    done[n]=dict(base=base.astype(np.uint8),pieces=np.array(pieces))
a=load('art-parcel.webp');H,W=a.shape[:2];rgb=a[...,:3]
c=lambda pts:[(x/3,y/3+120) for x,y in pts]
s=np.dstack([nd.gaussian_filter(rgb[...,i]*a[...,3]/255,1.) for i in range(3)]);al=nd.gaussian_filter(a[...,3]/255,1.)
s/=np.maximum(al,.05)[...,None]
R=(s[...,0]-s[...,1])/np.maximum(s[...,0],1)
skin=(R>.405)&(s[...,0]>95)&(a[...,3]>128)
box=shape((W,H),c([(57,146),(66,142),(528,38),(548,39),(970,160),(980,170),(980,694),(972,700),(505,840),(490,843),(476,839),(60,700),(52,692),(52,156)]),smooth=False)
area=shape((W,H),c([(-20,440),(110,440),(200,470),(300,600),(300,760),(480,860),(640,840),(640,700),(660,560),(760,490),(860,490),(1000,620),(1040,900),(700,1100),(300,1100),(-20,800)]),smooth=False)>.5
L=shape((W,H),c([(0,640),(8,580),(24,522),(45,482),(62,464),(80,461),(94,474),(98,500),(95,535),(90,562),(105,540),(128,508),(152,489),(174,490),(188,506),(187,534),(182,556),(203,535),(222,540),(233,560),(234,590),(228,628),(244,617),(260,622),(270,642),(266,680),(252,722),(241,752),(240,830),(200,900),(100,900),(30,780),(8,700)]))
Rr=np.maximum(shape((W,H),c([(1040,760),(1020,715),(980,655),(930,592),(875,552),(822,527),(798,527),(784,545),(776,564),(757,549),(736,547),(721,562),(714,586),(711,603),(696,609),(687,626),(692,652),(712,688),(750,726),(786,760),(805,800),(830,836),(850,860),(900,900),(1000,880)])),shape((W,H),c([(669,732),(674,716),(690,711),(712,720),(750,762),(790,800),(832,838),(860,870),(860,940),(800,960),(785,920),(750,852),(702,792),(677,758)])))
hm=np.maximum(L,Rr);hand=hm>.5
palm=shape((W,H),c([(236,745),(262,712),(320,706),(380,738),(424,788),(446,838),(448,862),(380,850),(330,830),(240,800)]))
yy,xx=np.mgrid[:H,:W]
inside=box>.98
P1=shape((W,H),c([(248,752),(430,822),(470,800),(480,900),(380,950),(250,830)]),smooth=False)>.5
front=hm*(1-P1)*np.clip(nd.gaussian_filter((box>.02).astype(np.float32),.6)*1.2,0,1)
# the whole box
card=inside&~nd.binary_dilation(hand|(palm>.02),iterations=7)
def rebuild(face):
    good=card&face;low=np.dstack([nd.gaussian_filter(np.where(good,rgb[...,i],0),26) for i in range(3)])/np.maximum(nd.gaussian_filter(good.astype(np.float32),26),1e-3)[...,None]
    return low
split=xx<490/3
b=rgb.copy()
for face,(x0,y0,w,h) in ((split,(22,205,50,60)),(~split,(170,262,48,60))):
    low=rebuild(face)
    t=rgb[y0:y0+h,x0:x0+w];t=t-np.dstack([nd.gaussian_filter(t[...,i],6) for i in range(3)])
    ty=yy%(2*h);tx=xx%(2*w);ty=np.where(ty>=h,2*h-1-ty,ty);tx=np.where(tx>=w,2*w-1-tx,tx)
    f=low+t[ty,tx];m=face&~card&(yy>270);b[m]=f[m]
# keep the front edge's own pixels
e=(np.abs(xx-490/3)<4)&(yy<395);b[e]=rgb[e]
bb=rgba(b,box)
# her without the box
good=nd.binary_erosion(hand&skin,iterations=2);col=solid(rgb,good)
dark=rgb[380:396,95:125].reshape(-1,3).mean(0);print('palm',dark)
base=a.copy();cut=np.clip(nd.gaussian_filter(nd.binary_dilation(box>.02,iterations=2).astype(np.float32),.5)*1.5,0,1)
base[...,3]*=1-cut
t=rgb[185:245,22:72];t=t-np.dstack([nd.gaussian_filter(t[...,i],6) for i in range(3)])
sh=np.clip((yy-345)/45,0,1)[...,None]
pc=np.array([176,84,44])*(1-sh)+dark*sh+t[yy%60,xx%50]
base=over(base,pc,palm*np.maximum(cut>0,shape((W,H),c([(246,730),(470,800),(470,850),(330,806),(247,790)]),blur=.7)));
base=over(base,col,hm)
done['parcel']=dict(base=base.astype(np.uint8),box=bb,front=rgba(col,front))
O=A
def bb(im):
    ys,xs=np.where(im[...,3]>2);return xs.min()-1 if xs.min() else 0,ys.min()-1 if ys.min() else 0,xs.max()+2,ys.max()+2
def pack(name,items):
    W=sum(i.shape[1] for _,i,_ in items)+4*len(items);H=max(i.shape[0] for _,i,_ in items)
    S=np.zeros((H,W,4),np.uint8);x=0
    for l,i,at in items:
        h,w=i.shape[:2];S[:h,x:x+w]=i;print(name,l,[x,0,w,h],at);x+=w+4
    Image.fromarray(S).save(O+name+'.webp',quality=92,alpha_quality=100,method=6)
for n in('teen','gran'):
    d=done[n];orig=load(f'art-{n}.webp');pm=lambda q:q.astype(np.float32)[...,:3]*(q[...,3:]/255);diff=nd.binary_opening(np.abs(pm(orig)-pm(d['base'])).max(-1)>5,iterations=1)
    ys,xs=np.where(diff);x0,y0,x1,y1=xs.min(),ys.min(),xs.max()+1,ys.max()+1
    items=[('behind',d['base'][y0:y1,x0:x1],(x0,y0))]
    for k,p in enumerate(d['pieces']):
        a,b,c,e=bb(p);items.append((f'finger{k}',p[b:e,a:c],(a,b)))
    pack(f'parts-{n}',items)
d=done['parcel'];items=[('behind',d['base'][120:450,0:350],(0,120))]
for l in('box','front'):
    a,b,c,e=bb(d[l]);items.append((l,d[l][b:e,a:c],(a,b)))
pack('parts-parcel',items)
