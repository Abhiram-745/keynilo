import numpy as np, sys; sys.argv=['x']
from PIL import Image; from sr import big; from scipy import ndimage as nd
l=np.asarray(Image.open('lock.png')).astype(float)/255; a=l[...,3]; 
solid=nd.binary_opening(a>.5,iterations=2); solid=nd.binary_dilation(solid,iterations=3)&(a>.04)
lab,n=nd.label(solid); size=nd.sum(solid,lab,range(1,n+1)); keep=np.isin(lab,[i+1 for i in range(n) if size[i]>45]); print(sorted(size)[-40:])
a=a*keep
# colour under the soft edge from the nearest solid place
ind=nd.distance_transform_edt(a<.98,return_distances=False,return_indices=True); rgb=l[...,:3][tuple(ind)]
R=big(rgb); A=big(np.repeat(a[...,None],3,2))[...,0]
Image.fromarray((np.dstack([R,A])*255+.5).astype(np.uint8)).save('L.png')
