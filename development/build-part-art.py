from pathlib import Path
import json, math, re, struct, zlib, hashlib

project=Path(__file__).resolve().parents[1]
root=project/"src/main/resources/assets/masterforge"
def save(path,data):
    path.write_text(json.dumps(data,indent=2)+'\n')
def setup(color=None):
    return [[color for _ in range(16)] for _ in range(16)]
def pixels(rows):
    raw=bytearray()
    for row in rows:
        raw.append(0)
        for color in row:
            raw.extend((*bytes.fromhex(color),255) if color else (0,0,0,0))
    def chunk(t,d):return struct.pack('>I',len(d))+t+d+struct.pack('>I',zlib.crc32(t+d))
    return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',16,16,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw))+chunk(b'IEND',b'')
shapes={
'head':[(4,6),(6,4),(10,4),(12,6),(11,7),(10,6),(6,6),(5,8)],
'handle':[(5,11),(10,4),(11,5),(6,12)],
'binding':[(5,5),(10,10),(11,9),(6,4),(5,5),(5,10),(6,11),(11,6)],
'axe_head':[(5,11),(5,5),(10,4),(11,5),(11,9),(7,8),(7,11),(5,11)],
'shovel_head':[(7,11),(5,8),(5,5),(7,4),(10,4),(11,6),(10,9),(7,11)],
'small_blade':[(5,11),(5,9),(10,4),(11,4),(11,6),(6,11),(5,11)],
'repair_kit':[(4,8),(7,5),(11,5),(12,8),(9,10),(5,10),(4,8)],
'hammer_head':[(5,5),(11,5),(11,9),(5,9),(5,5),(6,6),(10,6)],
'tough_handle':[(4,11),(9,4),(11,5),(6,12),(4,11)],
'large_plate':[(5,5),(11,5),(11,10),(9,12),(5,12),(5,5)],
'excavator_head':[(5,5),(11,5),(11,9),(8,11),(5,9),(5,5)],
'tough_binding':[(5,5),(7,5),(11,9),(11,11),(9,11),(5,7),(5,5),(5,11),(7,11),(11,7),(11,5),(9,5)],
'broad_axe_head':[(4,10),(4,5),(7,4),(11,4),(12,6),(11,10),(8,9),(7,11),(4,10)],
'large_blade':[(4,11),(4,8),(9,4),(12,4),(11,7),(6,12),(4,11)],
'kama_head':[(5,10),(5,6),(7,4),(10,4),(11,5),(8,6),(7,8),(7,10),(5,10)],
'cross_guard':[(4,6),(6,6),(8,8),(10,6),(12,6),(10,9),(8,10),(6,9),(4,6)],
'sign_head':[(4,5),(12,5),(12,9),(4,9),(4,5),(8,9),(8,12)],
'pan_head':[(5,5),(9,5),(11,7),(10,10),(6,10),(4,8),(5,5),(10,10),(12,12)],
'bow_limb':[(5,10),(5,7),(7,5),(10,4),(11,5),(8,6),(7,8),(7,11)],
'bowstring':[(5,4),(9,7),(11,11),(8,9),(5,4)],
'arrow_shaft':[(5,11),(11,5)],
'arrow_head':[(5,10),(7,5),(11,5),(11,9),(5,10)],
'fletching':[(4,10),(6,7),(11,4),(10,7),(11,7),(8,10),(4,10)],
'knife_blade':[(4,10),(7,6),(11,5),(11,7),(7,10),(4,10)],
'shard':[(4,9),(7,5),(11,6),(8,11),(4,9)],
'ingot':[(4,9),(6,5),(11,5),(12,9),(4,9)],
'nugget':[(6,6),(9,5),(11,7),(8,10),(5,9),(6,6)],
'plate':[(5,5),(11,5),(11,10),(5,10),(5,5)],
'gear':[(6,4),(8,4),(9,6),(11,6),(12,8),(10,9),(10,11),(8,12),(7,10),(5,10),(4,8),(6,7),(6,4)],
'gem':[(5,5),(11,5),(12,7),(8,12),(4,7),(5,5)],
'armor_plating':[(4,5),(6,4),(10,4),(12,5),(12,9),(10,11),(8,12),(6,11),(4,9),(4,5)],
'armor_trim':[(4,11),(4,7),(6,5),(9,5),(12,4),(11,7),(11,10),(9,12),(7,10),(5,12),(4,11)],
'helmet_forge':[(4,10),(4,7),(6,4),(10,4),(12,7),(12,10),(10,10),(10,8),(6,8),(6,10),(4,10)],
'chestplate_forge':[(4,5),(6,4),(8,6),(10,4),(12,5),(11,8),(10,8),(10,12),(6,12),(6,8),(5,8),(4,5)],
'leggings_forge':[(5,4),(11,4),(11,12),(9,12),(8,8),(7,12),(5,12),(5,4)],
'boots_forge':[(4,5),(7,5),(7,9),(8,9),(8,12),(4,12),(4,5),(10,5),(12,5),(12,12),(10,12),(10,5)],
}
for slot in ('helmet','chestplate','leggings','boots'):
    shapes[slot+'_core']=shapes[slot+'_forge']
closed={'helmet_core','chestplate_core','leggings_core','boots_core','armor_plating','armor_trim','hammer_head','large_plate','shovel_head','excavator_head','sign_head','pan_head','gear','gem','ingot','nugget','plate','head','axe_head','broad_axe_head','arrow_head','small_blade','large_blade','knife_blade','shard'}
parts=set(shapes)-{'helmet_forge','chestplate_forge','leggings_forge','boots_forge','ingot','nugget','plate','gear','gem'}
unsupported={'arrow_shaft','fletching','bowstring'}
def mask(kind):
    points=shapes[kind]
    if kind in closed: points=points+[points[0]]
    left=min(x for x,y in points); top=min(y for x,y in points)
    factor=min(11/max(1,max(x for x,y in points)-left),11/max(1,max(y for x,y in points)-top))
    w=(max(x for x,y in points)-left)*factor;h=(max(y for x,y in points)-top)*factor
    points=[((x-left)*factor+(15-w)/2,(y-top)*factor+(15-h)/2) for x,y in points]
    def segment(x,y,a,b):
        dx=b[0]-a[0];dy=b[1]-a[1]
        t=max(0,min(1,((x-a[0])*dx+(y-a[1])*dy)/(dx*dx+dy*dy))) if dx or dy else 0
        return math.hypot(x-a[0]-t*dx,y-a[1]-t*dy)
    out=set()
    for y in range(1,15):
        for x in range(1,15):
            inside=False
            if kind in closed:
                for a,b in zip(points,points[1:]):
                    if (a[1]>y)!=(b[1]>y) and x<(b[0]-a[0])*(y-a[1])/(b[1]-a[1])+a[0]: inside=not inside
            if inside or any(segment(x,y,a,b)<(.95 if kind in closed else 1.15) for a,b in zip(points,points[1:])):
                out.add((x,y))
    return out

masks={k:mask(k) for k in shapes}
palettes={
 'pattern':('54351D','BD8A51','D5A86B','EAC690','674326','87582F'),
 'cast':('704012','D2A02F','F2C857','FFE395','654016','96601A'),
 'clay_cast':('543334','A66B5C','C68B76','E8B59C','5E3938','875044'),
}
out=root/'textures/item/workshop_molds'
imported_casts=json.loads((project/'development/armory/tic3-casts.json').read_text())
out.mkdir(exist_ok=True)
for p in sorted(out.glob('*.png')):
    match=re.fullmatch(r'(.+?)_(clay_cast|cast|pattern)',p.stem)
    kind,category=match.groups()
    if category=='cast' and kind in imported_casts: continue
    dark,base,light,edge,cut,bevel=palettes[category]
    grid=setup()
    for y in range(1,15):
        for x in range(1,15):
            if (x,y) in {(1,1),(14,1),(1,14),(14,14)}:continue
            if x==1 or y==1: color=edge
            elif x==14 or y==14: color=dark
            elif category=='pattern': color=light if (4*y+x//4)%7<2 else base
            else: color=light if x+y<12 or category=='cast' and 14<x+y<18 else base
            grid[y][x]=color
    if kind!='blank':
        silhouette=masks[kind]
        if kind=='armor_plating': silhouette={p for p in silhouette if p[1] not in (8,10) or p[0]<5 or p[0]>10}
        if kind=='armor_trim': silhouette={p for p in silhouette if (p[0]+p[1])%4!=0}
        for x,y in silhouette:
            grid[y][x]=cut if (x-1,y) not in silhouette or (x,y-1) not in silhouette else bevel if category=='pattern' else cut
            if category!='pattern' and (x,y+1) not in silhouette and y<13: grid[y+1][x]=edge
    p.write_bytes(pixels(grid))

def tint(rgb,amount,bias=(0,0,0)):
    return ''.join(f'{max(0,min(255,round(v*amount+b))):02X}' for v,b in zip(rgb,bias))
def paint(kind,color,style,signature,portion=None):
    silhouette=masks[kind]
    grid=setup()
    rgb=bytes.fromhex(f'{color:06x}')
    outline=tint(rgb,.43,(11,9,11))
    dark=tint(rgb,.73,(12,13,14))
    mid=tint(rgb,1,(20,22,23))
    light=tint(rgb,.94,(62,66,70))
    sparkle=tint(rgb,.78,(118,122,128))
    for x,y in silhouette:
        north=(x,y-1) not in silhouette; west=(x-1,y) not in silhouette
        south=(x,y+1) not in silhouette; east=(x+1,y) not in silhouette
        noise=(x*13+y*19+x*y*3+signature)%17
        if (south or east) and not (west or north): col=outline
        elif west or north: col=light if noise>3 else dark
        elif style=='metal': col=sparkle if (x+y+signature)%13==0 else light if (x*2+y+signature)%11<3 else mid if y<10 else dark
        elif style=='crystal': col=light if (x-y+signature)%5<2 else dark if (x+y)%6<2 else mid
        elif style=='fiber': col=light if (x+2*y+signature)%5==0 else (mid if (x+signature)%3 else dark)
        else: col=light if noise<3 else dark if noise<8 else mid
        if kind=='armor_plating' and y in (7,10) and 3<x<12: col=dark if col!=outline else outline
        if kind=='armor_trim' and ((x+y)%5==0) and not (east or south): col=light
        if portion is None or (x < 8) == (portion == 'shaft'):
            grid[y][x]=col
    return pixels(grid)

def style_for(key):
    if re.search('ingot|alloy|steel|neptunium|heavy_core|copper|iron|bronze|cobalt|energized_electrum|manyullyn|knightslime',key):return 'metal'
    if re.search('crystal|quartz|diamond|emerald|amethyst|gem|fluorite|lapis|shard|prismarine',key):return 'crystal'
    if re.search('bamboo|leather|wood|planks|kelp|hide|membrane|stick|cloth|rod|resin|vine|leaf|feather|string|paper|reed',key):return 'fiber'
    return 'stone'
materials={}
builtin={}
for root_data in (project/'src/main/resources/data',):
    for file in sorted(root_data.glob('*/masterforge/tool_material/**/*.json')):
        ns,_,_,*path=file.relative_to(root_data).parts
        key=ns+':'+Path(*path).with_suffix('').as_posix()
        data=json.loads(file.read_text())
        if ns == 'masterforge' and 'base' not in data and 'harvest_level' in data:
            builtin[file.stem]=data['color']
        else:
            materials[key]=data['color']

def flat(model):
    return {'type':'minecraft:model','model':'masterforge:item/'+model}
def generated(model):
    return {'parent':'minecraft:item/generated','textures':{'layer0':'masterforge:item/'+model}}
def write_asset(folder,name,data):
    dest=root/folder/(name+'.json');dest.parent.mkdir(parents=True,exist_ok=True);save(dest,data)
for kind in sorted(parts):
    target='pack_part/'+kind
    fallback={
        'arrow_shaft':'wood', 'fletching':'feather','bowstring':'string','shard':'wood'
    }.get(kind,'stone')
    fallback_model=f'{fallback}_{kind}'
    assert (root/'models/item'/f'{fallback_model}.json').exists(),kind
    neutral='material_parts/fallback/'+kind
    fallback_path=root/'textures/item'/(neutral+'.png')
    fallback_path.parent.mkdir(parents=True,exist_ok=True)
    fallback_path.write_bytes(paint(kind,0xbababa,'stone',0))
    write_asset('models/item',neutral,generated(neutral))
    backup=flat(neutral)
    backup['tints']=[{'type':'masterforge:tool_material','layer':2}]
    if kind in unsupported:
        write_asset('items',target,{'model':backup})
        continue
    cases=[]
    for key,color in sorted(materials.items()):
        ns,local=key.split(':')
        skin=f'material_parts/{ns}/{local}/{kind}'
        dest=root/'textures/item'/(skin+'.png');dest.parent.mkdir(parents=True,exist_ok=True)
        signature=hashlib.sha256(key.encode()).digest()[0]
        dest.write_bytes(paint(kind,color,style_for(key),signature))
        write_asset('models/item',skin,generated(skin))
        cases.append({'when':key,'model':flat(skin)})
    write_asset('items',target,{'model':{'type':'minecraft:select','property':'masterforge:part_skin','cases':cases,'fallback':backup}})
print(f'{len(materials)} materials × {len(parts-unsupported)} supported component kinds')

builtin_sprites = 0
for name,color in builtin.items():
    for kind in sorted(parts):
        filename=f'{name}_{kind}'
        if not (root/'items'/(filename+'.json')).is_file():
            continue
        skin='material_parts/masterforge/builtin/'+filename
        dest=root/'textures/item'/(skin+'.png')
        dest.parent.mkdir(parents=True,exist_ok=True)
        signature=hashlib.sha256(name.encode()).digest()[0]
        dest.write_bytes(paint(kind,color,style_for(name),signature))
        write_asset('models/item',filename,generated(skin))
        model=flat(filename)
        write_asset('items',filename,{'model':model})
        builtin_sprites += 1
print(f'{len(builtin)} built-ins, {builtin_sprites} registered component sprites')
