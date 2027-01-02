import sys,os,math; sys.path.insert(0,'/home/claude/uc3d')
import robot3d as r3
from robot3d import *
pi2=2*math.pi
S=lambda x:math.sin(pi2*x)
def ez(x): x=max(0,min(1,x)); return x*x*(3-2*x)
def mix(a,b,k): return tuple(p+(q-p)*k for p,q in zip(a,b))
def bl(t,c,w=.035): return max(0,1-abs(t-c)/w)
HIPL,HIPR=(-.84,-.34,1.18),(.84,-.34,1.18)
def P(**k):
    d=dict(L=HIPL,R=HIPR,el=None,er=None,lean=0,pitch=0,yaw=.22,x=0,hop=0,sq=1,blink=0,look=0,up=0,brow=.0,tilt=.16,happy=False,sweep=0,mag=False); d.update(k); return d
def hazir(t): return P(lean=.028*S(t),sq=1+.014*S(2*t),blink=max(bl(t,.3),bl(t,.38),bl(t,.82)),look=.05*ez((t-.45)/.08)*(1-ez((t-.7)/.08))*1.4,yaw=.22+.05*S(t),brow=.02*S(2*t))
def selam(t): return P(R=(1.22+.2*S(3*t),-.35,2.62),er=(1.22,-.12,1.75),lean=.05+.03*S(t),blink=bl(t,.5,.05),brow=.05,tilt=.02,sq=1+.012*S(3*t))
def sor(t):
    k=ez((t-.38)/.14)*(1-ez((t-.86)/.13)); chin=(.42,-.78,1.66); out=(1.38,-.8,1.75)
    return P(R=mix(chin,out,k),er=mix((1.16,-.4,1.3),(1.1,-.3,1.45),k),lean=mix((-.05,),(.06,),k)[0]+.01*S(2*t),yaw=mix((-.06,),(.3,),k)[0],look=-.06*(1-k),up=.07*(1-k),blink=max(bl(t,.4),bl(t,.72)),brow=.07*(1-k)+.03*k,tilt=.02+.1*k,sq=1+.012*S(2*t))
def ara(t):
    a=S(t); return P(R=(.78+.55*a,-.95,2.0+.12*S(2*t)),er=(1.15+.1*a,-.5,1.55),yaw=.1+.26*a,look=.1*a,lean=.05*a,blink=bl(t,.5),brow=.03,tilt=.14,mag=True,sq=1+.012*S(2*t))
def supur(t):
    a=S(2*t); c=math.cos(pi2*2*t); return P(L=(-1.0-.12*a,-.5,1.55+.12*c),R=(1.0-.12*a,-.5,1.55-.12*c),lean=.13*a,x=.3*a,yaw=.15+.12*a,sweep=c,tilt=.3,brow=-.01,sq=1-.02*abs(c),look=.06*a)
def sevin(t):
    u=(2*t)%1; h=max(0,math.sin(math.pi*min(1,u/.62))) if u<.62 else 0; q=math.sin(math.pi*(u-.62)/.38) if u>=.62 else 0
    return P(L=(-1.22,-.2,2.35+.35*h),R=(1.22,-.2,2.35+.35*h),hop=.42*h,sq=1+.05*h-.09*q,yaw=.12*S(t),lean=.07*S(t),happy=True,brow=.05,tilt=0)
def onay(t): return P(pitch=.14*max(0,S(2*t))*(1 if t<1 else 0),blink=bl(t,.25,.08),brow=.03,happy=t>.55,sq=1-.015*max(0,S(2*t)))
A=dict(hazir=(hazir,48),selam=(selam,32),sor=(sor,56),ara=(ara,48),supur=(supur,28),sevin=(sevin,28),onay=(onay,24))
def kol(s,H,E,root,T,W):
    sh=Vector((s*.74,0,1.8)); ball(*sh,.15,W,root); H=Vector(H); mid=Vector(E) if E else Vector((s*1.2,-.02,1.42))
    tube([sh,mid,H],.092,T,root); ball(*H,.165,W,root)
def kur(p):
    root=bpy.data.objects.new('robot',None); bpy.context.collection.objects.link(root)
    W=mat('beyaz',.28); K=mat('kobalt',.25); T=mat('turkuaz',.3); N=mat('gece',.12,0,1); A_=mat('acik',.4); g=mat('mint',.3,.8,0)
    slab(0,0,1.85,1.5,2.05,.62,.42,K,root,.14); slab(0,-.06,1.85,1.36,1.91,.62,.36,W,root,.13); slab(0,-.36,2.2,1.1,.88,.1,.3,N,root,.045)
    ex=.235; e=2.19+p['up']; l=p['look']
    for s in(-1,1):
        if p['happy']: tube([(s*ex-.1,-.425,e-.03),(s*ex,-.43,e+.08),(s*ex+.1,-.425,e-.03)],.034,g,root)
        else: ball(s*ex+l,-.405,e,.108,g,root,(1,.35,max(.1,1.2*(1-.92*p['blink']))))
        b=e+.21+p['brow']; tube([(s*(ex-.1)+l*.6,-.425,b-p['tilt']*.17),(s*ex+l*.6,-.43,b+.012),(s*(ex+.1)+l*.6,-.425,b+p['tilt']*.14)],.022,g,root)
    w=.13 if p['happy'] else .1
    tube([(-w+l*.7,-.425,1.97),(l*.7,-.43,1.97-w*.5),(w+l*.7,-.425,1.98+.012)],.027,g,root)
    for i,(x,z) in enumerate(((-.15,1.5),(.15,1.5),(-.15,1.2),(.15,1.2))): slab(x,-.38,z,.25,.25,.1,.075,[K,A_,A_,T][i],root,.035)
    slab(0,-.38,2.74,.26,.05,.03,.024,A_,root,.01)
    tube([(0,0,.95),(0,0,.62)],.15,W,root); box(0,0,.52,1.5,.66,.3,.14,T,root)
    br=mat('acik',.55,0,0); sw=p['sweep']
    for row,y in enumerate((-.2,0,.2)):
        for i in range(11):
            x=-.64+i*.128+(row%2)*.03; d=-.17*sw*(1+.15*math.sin(i*1.7+row)); tube([(x,y,.42),(x*1.06+d*.4,y*1.15,.22),(x*1.16+d,y*1.3,.03+abs(d)*.12)],.05,br,root,.72)
    kol(-1,p['L'],p['el'],root,T,W); kol(1,p['R'],p['er'],root,T,W)
    if p['mag']:
        x,y,z=p['R']; bpy.ops.mesh.primitive_torus_add(location=(x+.1,y-.05,z+.52),major_radius=.33,minor_radius=.055,major_segments=56,minor_segments=16,rotation=(math.pi/2,0,0)); bpy.ops.object.shade_smooth(); put(bpy.context.object,N,root)
        tube([(x-.02,y,z-.1),(x+.05,y-.03,z+.19)],.065,K,root); slab(x+.1,y-.05,z+.52,.62,.62,.02,.31,mat('mint',.04,0,1,.96),root,.008)
    root.location=(p['x'],0,p['hop']); root.rotation_euler=(p['pitch'],p['lean'],p['yaw']); q=p['sq']; root.scale=(1/math.sqrt(q),1/math.sqrt(q),q)
def kare(ad,i,n,f,w=736,h=800,s=18):
    o=f'/home/claude/uc3d/out/h2/{ad}_{i:03d}'
    if os.path.exists(o+'.png'): return
    sahne(f'h2/{ad}_{i:03d}',lambda:kur(f(i/n)),kam=(0,-11.5,2.5),hedef=(0,0,1.78),lens=84,w=w,h=h,samples=s)
if __name__=='__main__':
    os.makedirs('/home/claude/uc3d/out/h2',exist_ok=True)
    if sys.argv[1]=='dene':
        for ad,(f,n) in A.items():
            for k in (0,n//4,n//2,3*n//4): kare(ad,k,n,f)
    else:
        for ad in sys.argv[1:]:
            f,n=A[ad]
            for i in range(n): kare(ad,i,n,f)
