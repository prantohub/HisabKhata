# gcc -O3 -march=native -ffast-math -fopenmp man.c -o man -lm && ./man all.rgba 320 360 3 $(seq 0 61) && python3 sheet.py
import numpy as np,cv2
from PIL import Image
N,W,H,C=62,320,360,8
a=np.fromfile('all.rgba',np.uint8).reshape(N,H,W,4);R=(N+C-1)//C
s=np.zeros((R*H,C*W,4),np.uint8)
for i in range(N):s[i//C*H:(i//C+1)*H,i%C*W:(i%C+1)*W]=a[i]
Image.fromarray(s).save('lx-man.webp',quality=80,method=6,alpha_quality=88)
print(s.shape,[ (i,np.argwhere(a[i][...,3]>40)[:,1].min(),np.argwhere(a[i][...,3]>40)[:,1].max(),np.argwhere(a[i][...,3]>40)[:,0].max()) for i in (0,24,39,50,59,60)])
b=np.zeros_like(s);b[...]=(179,18,46,255);im=Image.fromarray(b);im.alpha_composite(Image.open('lx-man.webp').convert('RGBA'));im.convert('RGB').resize((C*W*3//5,R*H*3//5)).save('all.jpg')
