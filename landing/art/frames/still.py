import sys; sys.argv=['x','none']
import cv2,numpy as np
exec(open('lockfilm.py').read().split("if __name__=='__main__':\n    mode")[0].replace("__name__=='__main__'","False"))
a=frame(92,True); m=a[...,3:]; o=np.dstack([a[...,:3]/np.maximum(m,1e-3),m*255]).clip(0,255); cv2.imwrite('pack/padlock-still.png',o.astype(np.uint8))
p=cv2.imread('pack/puppy-hug-64.png'); h=p.shape[0]; t=np.clip((np.arange(h)/h-.01)/.2,0,1)*255; cv2.imwrite('pack/puppy-hug-still.png',np.dstack([p,np.repeat(t[:,None],p.shape[1],1).astype(np.uint8)]))
