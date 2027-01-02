import sys; sys.path.insert(0,'/home/claude/uc3d')
from robot3d import *
import hepsi_manzara as hm
def govde():
    cop(0,0,0,1.35)
    for o in list(bpy.data.objects):
        if o.type=='MESH' and abs(o.location.z-1.13)<.01: bpy.data.objects.remove(o)
    bpy.ops.mesh.primitive_cylinder_add(vertices=64,radius=.47*1.35,depth=.02,location=(0,0,1.05*1.35)); put(bpy.context.object,mat('0b6f66',.7,0,0))
def kapak():
    bpy.ops.mesh.primitive_cylinder_add(vertices=64,radius=.58*1.35,depth=.13*1.35,location=(0,0,1.13*1.35)); o=bpy.context.object; b=o.modifiers.new('b','BEVEL'); b.width=.06; b.segments=6; bpy.ops.object.shade_smooth(); put(o,mat('kobalt',.28))
    box(0,0,1.25*1.35,.42,.16,.14,.06,mat('kobalt',.28))
K=dict(kam=(0,-8,2.6),hedef=(0,0,.95),lens=86,w=420,h=420,samples=48)
sahne('k_govde',govde,**K); sahne('k_kapak',kapak,**K)
sahne('e_tek',lambda:dosya(0,0,.95,.25,1.5),kam=(0,-8,1.6),hedef=(0,0,.95),lens=100,w=300,h=300,samples=40)
sahne('e_tekf',lambda:foto(0,0,.95,-.2,1.35),kam=(0,-8,1.6),hedef=(0,0,.95),lens=100,w=300,h=300,samples=40)
sahne('e_tekv',lambda:video(0,0,.95,.25,1.3),kam=(0,-8,1.6),hedef=(0,0,.95),lens=100,w=300,h=300,samples=40)
sahne('man_balon',hm.balon,kam=(0,0,1.7),hedef=(0,20,4.2),lens=38,w=720,h=860,samples=40)
sahne('man_kar',hm.kar,kam=(0,0,1.7),hedef=(0,20,2.6),lens=38,w=720,h=860,samples=40)
