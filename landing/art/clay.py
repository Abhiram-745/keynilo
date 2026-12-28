"""The clay charts in "Why we started" and the floor in the footer. python3 art/clay.py [names] renders them as PNG files into $CLAY (/tmp/clay/).
Cropped and scaled down they are img/clay/*.webp. keynilo.webp there is a picture that was given to us."""
import bpy, os, sys, math, random
from mathutils import Vector
OUT=os.environ.get('CLAY','/tmp/clay/')
def hexa(h):
    c=[int(h[i:i+2],16)/255 for i in(1,3,5)]
    return [x/12.92 if x<=.04045 else ((x+.055)/1.055)**2.4 for x in c]+[1]
LIME,GREEN,CORAL,YELLOW,CREAM,DARK,SOIL='#85c81d','#1f6a24','#da4a40','#f0ac18','#efe0c2','#12482a','#3f7d1a'
def reset(w,h,cam,look,lens=70,samples=64):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    s=bpy.context.scene;s.render.engine='CYCLES';s.cycles.samples=samples;s.cycles.use_denoising=True;s.cycles.device='CPU'
    s.render.film_transparent=True;s.render.resolution_x=w;s.render.resolution_y=h;s.view_settings.view_transform='Standard'
    s.render.image_settings.file_format='PNG';s.render.image_settings.color_mode='RGBA'
    c=bpy.data.cameras.new('c');c.lens=lens;o=bpy.data.objects.new('c',c);s.collection.objects.link(o);o.location=cam
    o.rotation_euler=(Vector(look)-Vector(cam)).to_track_quat('-Z','Y').to_euler();s.camera=o
    W=bpy.data.worlds.new('w');s.world=W;W.use_nodes=True;W.node_tree.nodes['Background'].inputs[0].default_value=(1,.98,.94,1);W.node_tree.nodes['Background'].inputs[1].default_value=.42
    def sun(loc,size,power,col=(1,1,1)):
        l=bpy.data.lights.new('l','AREA');l.energy=power;l.size=size;l.color=col;q=bpy.data.objects.new('l',l);s.collection.objects.link(q);q.location=loc;q.rotation_euler=(-Vector(loc)).to_track_quat('-Z','Y').to_euler()
    sun((-5,-6,9),2.4,820,(1,.96,.88));sun((7,-4,2),5,90)
mats={}
def clay(col):
    m=bpy.data.materials.new(col);m.use_nodes=True;n=m.node_tree;b=n.nodes['Principled BSDF']
    b.inputs['Base Color'].default_value=hexa(col);b.inputs['Roughness'].default_value=.5;b.inputs['Subsurface Weight'].default_value=.12;b.inputs['Subsurface Scale'].default_value=.08
    t=n.nodes.new('ShaderNodeTexCoord');a=n.nodes.new('ShaderNodeTexNoise');a.inputs['Scale'].default_value=38;a.inputs['Detail'].default_value=5
    g=n.nodes.new('ShaderNodeTexNoise');g.inputs['Scale'].default_value=4;g.inputs['Detail'].default_value=2
    p=n.nodes.new('ShaderNodeBump');p.inputs['Strength'].default_value=.16;p.inputs['Distance'].default_value=.03
    q=n.nodes.new('ShaderNodeBump');q.inputs['Strength'].default_value=.45;q.inputs['Distance'].default_value=.09
    for x in(a,g):n.links.new(t.outputs['Object'],x.inputs['Vector'])
    n.links.new(a.outputs['Fac'],p.inputs['Height']);n.links.new(g.outputs['Fac'],q.inputs['Height']);n.links.new(p.outputs['Normal'],q.inputs['Normal']);n.links.new(q.outputs['Normal'],b.inputs['Normal'])
    return m
def done(o,col,voxel=.035,smooth=8,lump=.03):
    o.data.materials.clear();o.data.materials.append(clay(col));o.data.polygons.foreach_set('material_index',[0]*len(o.data.polygons))
    if voxel:
        r=o.modifiers.new('r','REMESH');r.mode='VOXEL';r.voxel_size=voxel;r.use_smooth_shade=True
        k=o.modifiers.new('s','SMOOTH');k.factor=.5;k.iterations=smooth
    x=bpy.data.textures.new('t','CLOUDS');x.noise_scale=.55
    d=o.modifiers.new('d','DISPLACE');d.texture=x;d.strength=lump;d.texture_coords='GLOBAL'
    return o
def mesh(name,parts):
    """Joins primitives into one lump: [(kind, location, scale, rotation)]"""
    made=[]
    for kind,loc,sc,rot in parts:
        {'ball':lambda:bpy.ops.mesh.primitive_uv_sphere_add(segments=48,ring_count=24,radius=1),'box':lambda:bpy.ops.mesh.primitive_cube_add(size=2),'cone':lambda:bpy.ops.mesh.primitive_cone_add(vertices=40,radius1=1,depth=2),'cut':lambda:bpy.ops.mesh.primitive_cone_add(vertices=40,radius1=1,radius2=.27,depth=2),'disc':lambda:bpy.ops.mesh.primitive_cylinder_add(vertices=96,radius=1,depth=2)}[kind]()
        o=bpy.context.object;o.location=loc;o.scale=sc;o.rotation_euler=rot;made.append(o)
    for o in made:o.select_set(True)
    bpy.context.view_layer.objects.active=made[0]
    if len(made)>1:bpy.ops.object.join()
    o=bpy.context.object;bpy.ops.object.transform_apply(location=True,rotation=True,scale=True);o.name=name;bpy.ops.object.select_all(action='DESELECT');return o
def block(x,y,z,w,d,h,col,r=.22,**k):
    o=mesh('b',[('box',(x,y,z+h/2),(w/2,d/2,h/2),(0,0,0))]);b=o.modifiers.new('b','BEVEL');b.width=r;b.segments=8
    return done(o,col,k.get('voxel',.035),k.get('smooth',6),k.get('lump',.035))
def text(t,loc,size,depth,col,rot=(math.pi/2,0,0)):
    c=bpy.data.curves.new('t','FONT');c.body=t;c.size=size;c.extrude=depth;c.bevel_depth=.02*size;c.bevel_resolution=3;c.align_x='CENTER';c.align_y='CENTER';c.offset=.03
    o=bpy.data.objects.new('t',c);bpy.context.scene.collection.objects.link(o);o.location=loc;o.rotation_euler=rot
    bpy.context.view_layer.objects.active=o;o.select_set(True);bpy.ops.object.convert(target='MESH');bpy.ops.object.select_all(action='DESELECT');return done(o,col,None,0,.008)
def arc(a,b,R,r,col):
    c=bpy.data.curves.new('a','CURVE');c.dimensions='3D';c.bevel_depth=r;c.bevel_resolution=10;c.use_fill_caps=True;s=c.splines.new('POLY');n=140;s.points.add(n)
    pts=[]
    for i in range(n+1):
        q=a+(b-a)*i/n;p=(R*math.sin(q),0,R*math.cos(q));pts.append(p);s.points[i].co=(*p,1)
    o=bpy.data.objects.new('a',c);bpy.context.scene.collection.objects.link(o);bpy.context.view_layer.objects.active=o;o.select_set(True);bpy.ops.object.convert(target='MESH');arcs=bpy.context.object
    caps=[]
    for p in(pts[0],pts[-1]):
        bpy.ops.mesh.primitive_uv_sphere_add(segments=40,ring_count=20,radius=r,location=p);caps.append(bpy.context.object)
    for o in caps:o.select_set(True)
    arcs.select_set(True);bpy.context.view_layer.objects.active=arcs;bpy.ops.object.join();bpy.ops.object.select_all(action='DESELECT');return done(arcs,col,.04,5,.05)
def bubble(x,z,col,dots=CREAM,s=1,flip=1,mood=None):
    done(mesh('u',[('ball',(x,0,z),(1.12*s,.34*s,.82*s),(0,0,0)),('cut',(x-.52*s*flip,0,z-.86*s),(.34*s,.2*s,.34*s),(math.pi,.42*flip,0)),('ball',(x-.665*s*flip,0,z-1.19*s),(.1*s,.075*s,.1*s),(0,0,0))]),col,.03,14,.04)
    if mood:
        for e in(-.34,.34):done(mesh('e',[('ball',(x+e*s,-.31*s,z+.16*s),(.1*s,.08*s,.13*s),(0,0,0))]),dots,None,0,.0)
        c=bpy.data.curves.new('m','CURVE');c.dimensions='3D';c.bevel_depth=.055*s;c.bevel_resolution=6;c.use_fill_caps=True;p=c.splines.new('POLY');p.points.add(20)
        for i in range(21):
            u=i/20*2-1;p.points[i].co=(x+u*.34*s,-.33*s+.03*u*u,z+(-.2-.0)*s-(.17*u*u-.0)*s,1)
        o=bpy.data.objects.new('m',c);bpy.context.scene.collection.objects.link(o);o.data.materials.append(clay(dots))
    else:
        for e in(-.42,0,.42):done(mesh('e',[('ball',(x+e*s,-.31*s+abs(e)*.08,z),(.13*s,.1*s,.13*s),(0,0,0))]),dots,None,0,.0)
def render(n):bpy.context.scene.render.filepath=OUT+n+'.png';bpy.ops.render.render(write_still=True)
H=4.4/58 # the height of one per cent
def bars(which):
    reset(420,900,(0,-14,3.6),(0,0,2.45),62)
    v,col,back=which
    block(-.06,-.3,0,1.7,.7,v*H,col,.26);block(.12,.4,0,1.75,.8,v*H+.12,back,.26)
def phone(x,z,s=1,tilt=.12):
    a=len(bpy.data.objects)
    block(0,0,0,1.05,.3,1.8,YELLOW,.2,voxel=.025,lump=.02);block(0,-.13,.25,.8,.14,1.3,DARK,.1,voxel=.02,lump=.008)
    done(mesh('h',[('ball',(0,-.24,.86),(.31,.09,.31),(0,0,0))]),CORAL,.02,3,.0);done(mesh('h',[('ball',(0,-.33,.93),(.055,.05,.15),(0,0,0))]),CREAM,None,0,0);done(mesh('h',[('ball',(0,-.33,.7),(.06,.05,.06),(0,0,0))]),CREAM,None,0,0)
    e=bpy.data.objects.new('p',None);bpy.context.scene.collection.objects.link(e)
    for o in list(bpy.data.objects)[a:] if False else [o for o in bpy.context.scene.objects if o.type=='MESH' and not o.parent and o.get('k')is None and o.name!='p']:o.parent=e
    e.location=(x,0,z);e.scale=(s,s,s);e.rotation_euler=(0,tilt,.25)
def ring():
    reset(1000,1000,(2.3,-14.5,3.4),(0,0,0),72)
    g=.31;t=2*math.pi*.46
    arc(g,t-g,2.15,.62,CORAL);arc(t+g,2*math.pi-g,2.15,.62,LIME)
def bubbles():
    reset(1600,480,(0,-19,2.4),(0,0,-.2),66)
    for i,x in enumerate((-3.75,-1.25,1.25,3.75)):
        if i==2:bubble(x,.12,CORAL,CREAM,1.12,-1,'sad')
        else:bubble(x,-.03*(i%2),LIME,CREAM,1,1 if i<2 else -1)
def coins(n,only=False):
    reset(700,900,(1.4,-12,8.2),(0,0,1.7),62)
    random.seed(4)
    for i in range(n):
        x,y=random.uniform(-.1,.1),random.uniform(-.08,.08);last=i==n-1
        if only and not last:continue
        o=mesh('c',[('disc',(x,y,.36+i*.74),(1.42,1.42,.35),(0,0,0))])
        if last:text('£',(x,y-.05,.36+i*.74+.36),2.3,.07,CREAM if n==5 else '#a86a08',(0,0,-.12))
        b=o.modifiers.new('b','BEVEL');b.width=.16;b.segments=6;done(o,CORAL if n==5 and last else YELLOW,.035,5,.04)
SCENES={'bar-online':lambda:bars((58,LIME,GREEN)),'bar-other':lambda:bars((26,CREAM,'#c9a878')),'bar-phone':lambda:bars((16,CORAL,'#9c2a26')),'ring':ring,'bubbles':bubbles,'coins-4':lambda:coins(4),'coin-top':lambda:coins(5,True)}
def flower(x,y,z,s=1,seed=0):
    for k,(a,l) in enumerate(((-1.0,1),(-.25,.95),(.6,1.05),(1.35,.9))):
        o=mesh('l',[('ball',(0,0,.62*l*s),(.3*s,.07*s,.62*l*s),(0,0,0))]);o.rotation_euler=(.2,a+.15*math.sin(seed+k),0);o.location=(x,y+.16*s,z);done(o,GREEN,None,0,.02)
    for k in range(8):
        q=k*math.pi/4+seed;done(mesh('p',[('ball',(x+.34*s*math.cos(q),y-.12*s,z+.62*s+.34*s*math.sin(q)),(.21*s,.09*s,.14*s),(0,-q,0))]),CREAM,None,0,.015)
    done(mesh('p',[('ball',(x,y-.19*s,z+.62*s),(.2*s,.12*s,.2*s),(0,0,0))]),YELLOW,None,0,.01)
def floor():
    reset(2600,420,(0,-26,5),(0,0,-.55),62)
    bpy.context.scene.cycles.samples=48
    # A long, soft edge of clay.
    n=260;v=[];f=[];prof=[(1.6,-.10),(1.1,.0),(.6,.06),(.2,.07),(-.15,.02),(-.4,-.14),(-.55,-.42),(-.6,-.9),(-.62,-1.6),(-.62,-3)]
    for i in range(n+1):
        x=-8.6+17.2*i/n;up=.13*math.sin(x*.55+.4)+.05*math.sin(x*1.5)
        for y,z in prof:v.append((x,y,z+up*max(0,1+z*.35)))
    m=len(prof)
    for i in range(n):
        for j in range(m-1):a=i*m+j;f.append((a,a+1,a+m+1,a+m))
    d=bpy.data.meshes.new('f');d.from_pydata(v,[],f);o=bpy.data.objects.new('f',d);bpy.context.scene.collection.objects.link(o)
    for p in d.polygons:p.use_smooth=True
    k=o.modifiers.new('s','SUBSURF');k.levels=k.render_levels=2;done(o,SOIL,None,0,.05);b=o.active_material.node_tree.nodes['Principled BSDF'];b.inputs['Roughness'].default_value=.85;b.inputs['Specular IOR Level'].default_value=.2
def flowers(n):
    reset(520,480,(0,-14,2.2),(0,0,.62),92)
    if n==1:flower(0,0,0,1.15,.2)
    else:flower(-.62,0,0,.95,.5);flower(.55,-.2,-.05,1.1,.1)
SCENES.update({'floor':floor,'flower-1':lambda:flowers(1),'flower-2':lambda:flowers(2)})
def top_phone():
    reset(620,860,(0,-14,3),(0,0,.95),150);phone(0,0,1)
SCENES['phone']=top_phone
for n in sys.argv[1:] or SCENES:SCENES[n]();render(n);print(n)
