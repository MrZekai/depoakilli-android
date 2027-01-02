import bpy,sys,math
from mathutils import Vector
C=dict(kobalt='2855E7',turkuaz='00C9B1',mint='72EAD5',gece='102345',buz='EFF5FC',beyaz='FFFFFF',acik='B9CBFB')
def lin(h):
    r=[int(h[i:i+2],16)/255 for i in(0,2,4)]; return [(x/12.92 if x<=.04045 else ((x+.055)/1.055)**2.4) for x in r]+[1]
M={}
ORTAM=.5
def mat(n,rough=.35,emit=0,coat=.5,trans=0):
    k=(n,rough,emit,coat,trans)
    if k in M: return M[k]
    m=bpy.data.materials.new(str(k)); m.use_nodes=True; b=m.node_tree.nodes['Principled BSDF']; c=lin(C.get(n,n))
    b.inputs['Base Color'].default_value=c; b.inputs['Roughness'].default_value=rough; b.inputs['Coat Weight'].default_value=coat; b.inputs['Coat Roughness'].default_value=.12
    if emit: b.inputs['Emission Color'].default_value=c; b.inputs['Emission Strength'].default_value=emit
    if trans: b.inputs['Transmission Weight'].default_value=trans
    M[k]=m; return m
def put(o,m,parent=None):
    o.data.materials.append(m)
    if parent: o.parent=parent
    return o
def box(x,y,z,w,d,h,r,m,parent=None,seg=10,rot=None):
    bpy.ops.mesh.primitive_cube_add(size=1,location=(x,y,z)); o=bpy.context.object; o.scale=(w,d,h); bpy.ops.object.transform_apply(location=False,scale=True)
    b=o.modifiers.new('b','BEVEL'); b.width=min(r,min(w,d,h)/2*.98); b.segments=seg; b.limit_method='NONE'; bpy.ops.object.shade_smooth()
    if rot: o.rotation_euler=rot
    return put(o,m,parent)
def slab(x,y,z,w,h,d,r,m,parent=None,edge=.02,rot=None):
    """Rounded rectangle facing the camera, soft edges."""
    cu=bpy.data.curves.new('s','CURVE'); cu.dimensions='2D'; cu.fill_mode='BOTH'; sp=cu.splines.new('POLY'); pts=[]
    r=min(r,w/2-.001,h/2-.001)
    for cx,cy,a0 in((w/2-r,h/2-r,0),(-w/2+r,h/2-r,90),(-w/2+r,-h/2+r,180),(w/2-r,-h/2+r,270)):
        for i in range(17):
            a=math.radians(a0+i*90/16); pts.append((cx+r*math.cos(a),cy+r*math.sin(a),0,1))
    sp.points.add(len(pts)-1)
    for p,q in zip(sp.points,pts): p.co=q
    sp.use_cyclic_u=True; e=min(edge,d/2*.95); cu.extrude=d/2-e; cu.bevel_depth=e; cu.bevel_resolution=6; cu.offset=-e
    o=bpy.data.objects.new('s',cu); bpy.context.collection.objects.link(o); o.location=(x,y,z); o.rotation_euler=rot or (math.pi/2,0,0)
    o.data.materials.append(m); o.parent=parent; return o
def ball(x,y,z,r,m,parent=None,s=(1,1,1)):
    bpy.ops.mesh.primitive_uv_sphere_add(radius=r,segments=48,ring_count=32,location=(x,y,z)); o=bpy.context.object; o.scale=s; bpy.ops.object.shade_smooth(); return put(o,m,parent)
def tube(pts,r,m,parent=None,ends=None):
    cu=bpy.data.curves.new('t','CURVE'); cu.dimensions='3D'; cu.bevel_depth=r; cu.bevel_resolution=10; cu.resolution_u=24; cu.use_fill_caps=True
    sp=cu.splines.new('BEZIER'); sp.bezier_points.add(len(pts)-1)
    for i,(b,p) in enumerate(zip(sp.bezier_points,pts)):
        b.co=p; b.handle_left_type=b.handle_right_type='AUTO'
        if ends: b.radius=1+(ends-1)*i/(len(pts)-1)
    o=bpy.data.objects.new('t',cu); bpy.context.collection.objects.link(o); o.data.materials.append(m); o.parent=parent
    for i in (0,-1): ball(*pts[i],r*(ends if ends and i else 1),m,parent)
    return o
ARMS={ # hand positions (x,y,z) left,right ; x positive is viewer's right
 'selam':((-1.02,-.25,1.05),(1.18,-.3,2.55)),
 'goster':((-.98,-.3,1.0),(1.45,-.45,1.62)),
 'ara':((-1.0,-.3,1.15),(1.12,-.55,2.02)),
 'sevin':((-1.2,-.15,2.55),(1.2,-.15,2.55)),
 'tut':((-.62,-.85,1.12),(.62,-.85,1.12)),
 'dusun':((-.95,-.3,1.0),(.62,-.72,1.3)),
}
def robot(pose='selam',loc=(0,0,0),turn=0,scale=1):
    root=bpy.data.objects.new('robot',None); bpy.context.collection.objects.link(root)
    W=mat('beyaz',.28); K=mat('kobalt',.25); T=mat('turkuaz',.3); N=mat('gece',.12,0,1); A=mat('acik',.4)
    # body: a phone
    slab(0,0,1.85,1.5,2.05,.62,.42,K,root,.14)
    slab(0,-.06,1.85,1.36,1.91,.62,.36,W,root,.13)
    # face screen, set in
    slab(0,-.36,2.2,1.08,.84,.1,.3,N,root,.045)
    g=mat('mint',.3,.75,0)
    ex=.23; ez=2.24; look=.07 if pose in('goster','ara') else 0
    if pose=='sevin':
        for s in(-1,1): tube([(s*ex-.1,-.425,ez-.03),(s*ex,-.43,ez+.08),(s*ex+.1,-.425,ez-.03)],.033,g,root)
    else:
        for s in(-1,1): ball(s*ex+look,-.405,ez,.105,g,root,(1,.35,1.18))
    tube([(-.09+look,-.425,2.0),(look,-.43,1.955),(.09+look,-.425,2.0)],.026,g,root)
    for i,(x,z) in enumerate(((-.15,1.5),(.15,1.5),(-.15,1.2),(.15,1.2))): slab(x,-.38,z,.25,.25,.1,.075,[K,A,A,T][i],root,.035)
    slab(0,-.38,2.72,.26,.05,.03,.024,A,root,.01)
    # neck and brush
    tube([(0,0,.95),(0,0,.62)],.15,mat('beyaz',.3),root)
    box(0,0,.52,1.5,.66,.3,.14,T,root)
    br=mat('acik',.55,0,0)
    for row,y in enumerate((-.2,0,.2)):
        for i in range(11):
            x=-.64+i*.128+(row%2)*.03; tube([(x,y,.42),(x*1.06,y*1.15,.22),(x*1.16,y*1.3,.03)],.05,br,root,.72)
    # ears/shoulders and arms
    L,R=ARMS[pose]
    for s,h in((-1,L),(1,R)):
        sh=Vector((s*.74,0,1.78)); ball(*sh,.15,W,root); H=Vector(h); mid=(sh+H)/2+Vector((s*.2,.02,-.16 if H.z<2.2 else -.2))
        if pose in('tut','dusun') and h[2]<1.5 and abs(h[0])<.7: mid=Vector((s*1.05,-.35,1.25))
        tube([sh,mid,H],.088,T,root); ball(*H,.15,W,root)
    if pose=='ara':
        x,y,z=R; bpy.ops.mesh.primitive_torus_add(location=(x+.16,y,z+.5),major_radius=.33,minor_radius=.055,major_segments=64,minor_segments=20,rotation=(math.pi/2,0,0)); bpy.ops.object.shade_smooth(); put(bpy.context.object,N,root)
        tube([(x,y,z-.1),(x+.07,y,z+.17)],.065,K,root)
        gl=slab(x+.16,y,z+.5,.62,.62,.03,.31,mat('mint',.05,0,1,.9),root,.01)
    if pose=='tut':
        slab(0,-.98,1.3,.78,.96,.07,.1,W,root,.03)
        for i,w in enumerate((.5,.5,.32)): slab(-.5/2+w/2,-1.03,1.52-i*.16,w,.05,.03,.024,K,root,.01)
        slab(.18,-1.05,1.05,.26,.26,.06,.13,T,root,.02)
    root.location=loc; root.rotation_euler=(0,0,turn); root.scale=(scale,)*3; return root
# ---- things on a phone
def foto(x,y,z,rz=0,s=1,tilt=0):
    r=bpy.data.objects.new('f',None); bpy.context.collection.objects.link(r)
    slab(0,0,0,1,.82,.09,.14,mat('beyaz',.35),r,.04); slab(0,-.05,.0,.84,.66,.03,.09,mat('acik',.4),r,.01)
    ball(.22,-.06,.14,.1,mat('beyaz',.3),r,(1,.3,1)); 
    bpy.ops.mesh.primitive_cone_add(vertices=3,radius1=.34,radius2=.04,depth=.03,location=(-.14,-.075,-.13),rotation=(math.pi/2,0,0)); put(bpy.context.object,mat('kobalt',.4),r)
    bpy.ops.mesh.primitive_cone_add(vertices=3,radius1=.24,radius2=.04,depth=.03,location=(.2,-.085,-.18),rotation=(math.pi/2,0,0)); put(bpy.context.object,mat('turkuaz',.4),r)
    r.location=(x,y,z); r.rotation_euler=(tilt,0,rz); r.scale=(s,)*3; return r
def video(x,y,z,rz=0,s=1,tilt=0):
    r=bpy.data.objects.new('v',None); bpy.context.collection.objects.link(r)
    slab(0,0,0,1.15,.82,.16,.17,mat('gece',.2),r,.06)
    bpy.ops.mesh.primitive_cone_add(vertices=3,radius1=.25,radius2=.25,depth=.1,location=(.03,-.1,0),rotation=(math.pi/2,math.pi/2,0)); o=bpy.context.object; b=o.modifiers.new('b','BEVEL'); b.width=.045; b.segments=6; put(o,mat('mint',.3,.6),r)
    r.location=(x,y,z); r.rotation_euler=(tilt,0,rz); r.scale=(s,)*3; return r
def dosya(x,y,z,rz=0,s=1,renk='beyaz',tilt=0):
    r=bpy.data.objects.new('d',None); bpy.context.collection.objects.link(r)
    slab(0,0,0,.72,.92,.1,.12,mat(renk,.35),r,.045)
    for i,w in enumerate((.42,.42,.26)): slab(-.21+w/2,-.06,.2-i*.15,w,.055,.03,.026,mat('kobalt' if renk=='beyaz' else 'beyaz',.4),r,.01)
    r.location=(x,y,z); r.rotation_euler=(tilt,0,rz); r.scale=(s,)*3; return r
def kup(x,y,z,s,renk,rz=0): return box(x,y,z,s,s,s,s*.16,mat(renk,.3),rot=(0,0,rz))
def cop(x,y,z,s=1,rz=0,acik=False):
    r=bpy.data.objects.new('c',None); bpy.context.collection.objects.link(r)
    bpy.ops.mesh.primitive_cone_add(vertices=64,radius1=.42,radius2=.52,depth=1.05,location=(0,0,.53)); o=bpy.context.object; b=o.modifiers.new('b','BEVEL'); b.width=.07; b.segments=6; b.angle_limit=.6; b.limit_method='ANGLE'; bpy.ops.object.shade_smooth(); put(o,mat('turkuaz',.3),r)
    for a in range(-50,51,25):
        t=math.radians(a-90); tube([(.455*math.cos(t),.455*math.sin(t),.25),(.51*math.cos(t),.51*math.sin(t),.85)],.022,mat('beyaz',.3),r)
    lid=(0,0,1.13) if not acik else (.78,-.1,.5)
    bpy.ops.mesh.primitive_cylinder_add(vertices=64,radius=.58,depth=.13,location=lid,rotation=(0,1.25 if acik else 0,0)); o=bpy.context.object; b=o.modifiers.new('b','BEVEL'); b.width=.05; b.segments=6; bpy.ops.object.shade_smooth(); put(o,mat('kobalt',.28),r)
    r.location=(x,y,z); r.rotation_euler=(0,0,rz); r.scale=(s,)*3; return r
def sahne(ad,kur,kam=(0,-11,2.3),hedef=(0,0,1.55),lens=62,w=900,h=900,samples=72,zemin=None):
    bpy.ops.wm.read_factory_settings(use_empty=True); M.clear(); sc=bpy.context.scene
    wd=bpy.data.worlds.new('w'); sc.world=wd; wd.use_nodes=True; wd.node_tree.nodes['Background'].inputs[0].default_value=(.86,.92,1,1); wd.node_tree.nodes['Background'].inputs[1].default_value=ORTAM
    kur()
    def area(loc,size,power,col=(1,1,1),aim=(0,0,1.5)):
        l=bpy.data.lights.new('l','AREA'); l.size=size; l.energy=power; l.color=col; o=bpy.data.objects.new('l',l); sc.collection.objects.link(o); o.location=loc; o.rotation_euler=(Vector(aim)-Vector(loc)).to_track_quat('-Z','Y').to_euler()
    area((-4.5,-5,7),3.5,330); area((5.5,-3.5,4),4,110,(.85,.93,1)); area((1.5,5,5.5),3,300,(.7,1,.95))
    if zemin: bpy.ops.mesh.primitive_plane_add(size=60); put(bpy.context.object,mat(zemin,.5,0,0)); bpy.ops.mesh.primitive_plane_add(size=60,location=(0,3.2,0),rotation=(math.pi/2,0,0)); put(bpy.context.object,mat('cfe0fb',.8,.28,0)); area((-1,-7,6),6,260)
    cam=bpy.data.cameras.new('c'); cam.lens=lens; co=bpy.data.objects.new('c',cam); sc.collection.objects.link(co); co.location=kam; co.rotation_euler=(Vector(hedef)-Vector(kam)).to_track_quat('-Z','Y').to_euler(); sc.camera=co
    sc.render.engine='CYCLES'; sc.cycles.device='CPU'; sc.cycles.samples=samples; sc.cycles.use_denoising=True; sc.cycles.max_bounces=6
    sc.render.film_transparent=not zemin; sc.view_settings.view_transform='Standard'; sc.render.resolution_x=w; sc.render.resolution_y=h; sc.render.image_settings.file_format='PNG'; sc.render.image_settings.color_mode='RGBA'
    sc.render.filepath=f'/home/claude/uc3d/out/{ad}.png'; bpy.ops.render.render(write_still=True)
