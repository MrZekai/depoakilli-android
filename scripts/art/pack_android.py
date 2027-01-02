import glob,os,sys
from PIL import Image
S=sys.argv[1]; R='/home/claude/depoakilli-android/app/src/main/res/'; O='/home/claude/uc3d/out/'
A=dict(hazir=(48,12),selam=(32,14),sor=(56,13),ara=(48,15),supur=(28,20),sevin=(28,17),onay=(24,20))
f=Image.open(f'{O}{S}/hazir_000.png'); k=f.width/460
box=tuple(round(v*k) for v in (1,70,459,449)); H=int(sys.argv[2]); Q=int(sys.argv[3])
W=round(H*458/379)
os.makedirs(R+'raw',exist_ok=True); t=0
for a,(n,h) in A.items():
    L=[]
    for i in range(n):
        im=Image.open(f'{O}{S}/{a}_{i:03d}.png').convert('RGBA').crop(box).resize((W,H),Image.LANCZOS); L.append(im)
    p=f'{R}raw/robot_{a}.webp'; L[0].save(p,save_all=True,append_images=L[1:],duration=round(1000/h),loop=0,quality=Q,method=5,minimize_size=False,allow_mixed=True,kmax=12)
    L[0].resize((round(360*458/379),360),Image.LANCZOS).save(f'{R}drawable-nodpi/robot_{a}.webp',quality=82,method=6)
    t+=os.path.getsize(p); print(a,os.path.getsize(p)//1024,'KB')
for s,d in dict(k_govde='bin_body',k_kapak='bin_lid').items():
    im=Image.open(O+s+'.png').convert('RGBA'); im.save(f'{R}drawable-nodpi/{d}.webp',quality=86,method=6)
for s,d in dict(e_tek='file_page',e_tekf='file_photo',e_tekv='file_video').items():
    im=Image.open(O+s+'.png').convert('RGBA'); q=im.getbbox(); im=im.crop(q); m=max(im.size); c=Image.new('RGBA',(m,m)); c.paste(im,((m-im.width)//2,(m-im.height)//2)); c.resize((180,180),Image.LANCZOS).save(f'{R}drawable-nodpi/{d}.webp',quality=86,method=6)
print('toplam',t//1024,'KB')
