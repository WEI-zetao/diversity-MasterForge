// Rebuild with Node 22+ from the project root. The three source sheets use 32px cells.
const fs=require('node:fs'),z=require('node:zlib')
// Only called by packs.cjs with an isolated staging directory.
module.exports=function generateClassic(root,tmp){
fs.mkdirSync(tmp,{recursive:true})
const names='sword - cleaver rapier scythe kama shuriken fry_pan battle_sign axe hammer pickaxe forged_helmet forged_chestplate forged_leggings forged_boots'.split(' ')

// Decode a non-interlaced 128x128 RGBA sheet without installing dependencies.
function sheet(name){
 const bytes=fs.readFileSync(__dirname+'/'+name+'.png')
 if(bytes.readUInt32BE(16)!==128||bytes.readUInt32BE(20)!==128||bytes[24]!==8||bytes[25]!==6||bytes[28]!==0)
   throw Error('Expected 128x128 RGBA8 sheet: '+name)
 let blocks=[]
 for(let pos=8;pos<bytes.length;){
   let len=bytes.readUInt32BE(pos)
   if(bytes.toString('ascii',pos+4,pos+8)==='IDAT')blocks.push(bytes.subarray(pos+8,pos+8+len))
   pos+=len+12
 }
 let src=z.inflateSync(Buffer.concat(blocks)),result=Buffer.alloc(65536)
 for(let y=0;y<128;y++){
   let filter=src[y*513]
   if(filter>4)throw Error('PNG filter '+filter)
   for(let x=0;x<512;x++){
     let k=y*512+x,a=x<4?0:result[k-4],b=result[k-512]||0,c=x<4?0:result[k-516]||0
     let p=a+b-c,da=Math.abs(p-a),db=Math.abs(p-b),dc=Math.abs(p-c)
     let pred=da<=db&&da<=dc?a:db<=dc?b:c
     result[k]=src[y*513+1+x]+[0,a,b,(a+b)>>1,pred][filter]
   }
 }
 return result
}
const raw=sheet('arms'),raw2=sheet('ranged'),raw3=sheet('components')
function int(n){let b=Buffer.alloc(4);b.writeUInt32BE(n);return b}
function chunk(t,b){let data=Buffer.concat([Buffer.from(t),b]);return Buffer.concat([int(b.length),data,int(z.crc32(data))])}
function png(path,w,h,fn){
 let d=Buffer.alloc((w*4+1)*h)
 for(let y=0;y<h;y++)for(let x=0;x<w;x++){let c=fn(x,y);if(c)d.set([...c,255],y*(w*4+1)+1+x*4)}
 fs.writeFileSync(path+'.png',Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',Buffer.concat([int(w),int(h),Buffer.from([8,6,0,0,0])])),chunk('IDAT',z.deflateSync(d)),chunk('IEND',Buffer.alloc(0))]))
}

// Keep the removed longbow and bolt cells empty so sprite and layer indices stay aligned.
const more='shortbow - crossbow arrow - katana lumberaxe excavator mattock shovel'.split(' ')
names.push(...more)
let out=root+'models/item/',arms=root+'textures/item/armory/'
for(const dir of [arms,out+'armory/',root+'armory/materials/'])fs.mkdirSync(dir,{recursive:true})
const json=(path,data,pretty=0)=>fs.writeFileSync(path+'.json',JSON.stringify(data,null,pretty)+'\n')
const orders=['012','021','0213','021','0213','021','0213','02','02','012','0213','012','210','210','210','210','021','0213','0213','021','021','0213','0213','0213','021','012']
let previews=[],full=[]
for(let [i,n] of names.entries()){
 if(n==='-')continue // Unused cell in the original sheet.
 let armor=i>=12&&i<16,order=orders[i],bow=i>=16&&i<=18
 let refs={}
 for(let state of bow?['','_draw_0','_draw_1','_draw_2','_broken']:['','_broken']){
 let draw=state.startsWith('_draw')?+state.slice(-1)+1:0,broken=state==='_broken'
 let pixels=[],id=n+state
 function set(x,y,part,l){
 if(x<0||x>31||y<0||y>31)return
 let layer=order.indexOf(String(part))
 if(layer<0)throw Error(id+part)
 l=Math.max(15,Math.min(255,Math.round(l)))
 let color=part===2?[Math.round(l*.94),Math.round(l*.97),l]:[l,Math.round(l*.95),Math.round(l*.83)]
 pixels[y*32+x]={layer,color,l}
 }
 for(let y=0;y<32;y++)for(let x=0;x<32;x++){
 let pos=i%16,k=((Math.floor(pos/4)*32+y)*128+pos%4*32+x)*4,[r,g,b,a]=(i<16?raw:raw2).subarray(k,k+4)
 if(a<115)continue
 let gold=r>b*1.35&&g>b*1.12,red=r>g*1.5,part=2
 if(armor)part=gold?0:red||y>21||Math.abs(x-15.5)>10?1:2
 else if(i==6)part=x>y?(x+y<32?0:1):(x+y<32?2:3)
 else if(i===16||i===17){
 if(x<13&&y>4&&y<27)continue
 part=i===17&&y>=12&&y<=18?1:y<16?0:2
 }else if(i===18){
 if(x-y<0&&Math.abs(x+y-31)>5&&y>11&&x<26)continue
 part=Math.abs(x+y-31)<5?0:2
 if(gold)part=1
 }else if(i===19||i===20)part=x-y>9?2:x-y< -9?1:0
 else if(i>20){
 part=x-y<(i===21?-9:-1)?0:gold||red?1:2
 if(i===21&&red&&x-y<-14)part=3
 if(i===22||i===23)part=red&&x-y<0?3:part===2&&x+y<26?1:part
 if(i===24&&x-y>0)part=x+y<32?1:2
 }else{
 let grip=x-y<[-11,-11,-11,-10,-3,-9,0,-9,-14,-4,-4,-4][i]
 part=grip?0:gold||red?1:2
 if(order.length==4&&!grip){
 if(i==10)part=x+y<26?1:x+y>39?3:2
 else if(red||gold&&x+y>32)part=3
 }
 if(!order.includes(String(part)))part=2
 }
 let l=(gold||red?Math.max(r,g):.26*r+.53*g+.21*b)*1.15
 if(i===3&&x-y>0&&Math.abs(x+y-31)<=1)l+=95
 if(i===1&&x-y>0&&x+y===30)l=245
 if(broken&&(armor?(x>22&&y<8||x==12+Math.floor(y/3)&&y<15||x<6&&y>23):bow?(y<6&&x>9):x-y>10+[0,2,0,-1][(x+y)%4]||x>22&&y>17&&y<21))continue
 set(x-(i===16||i===17?Math.round(draw*Math.abs(y-15.5)/13):0),y,part,l)
 }
 if(i===16||i===17){
 let end=i===16?11:12
 for(let y=3;y<29;y++){
 if(broken&&y>8&&y<24)continue
 let x=Math.round(end-draw-(1-Math.abs(y-15.5)/13)*draw*2)
 if(!pixels[y*32+x])set(x,y,i===16?1:3,225)
 }
 if(draw){for(let x=end-3*draw;x<30;x++)set(x,15,2,190);set(28,14,2,247);set(28,16,2,160)}
 }
 if(i===18){

 let anchor=[16-2*draw,15+2*draw]
 for(let [u,v] of [[5,10],[29,18]]){
   let steps=Math.max(Math.abs(anchor[0]-u),Math.abs(anchor[1]-v))
   for(let t=0;t<steps;t++){
    if(broken&&t>2)continue
    let x=Math.round(u+(anchor[0]-u)*t/steps),y=Math.round(v+(anchor[1]-v)*t/steps)
    set(x,y,3,218)
   }
 }
 if(draw===3)for(let x=11;x<29;x++)set(x,31-x,2,246)
 }
 let get=(x,y)=>x<0||x>=32||y<0||y>=32?null:pixels[y*32+x]
 // Drop tiny fragments left by a fracture, retaining the fractured string.
 if(broken&&!bow){
 let visited=new Set(),groups=[]
 for(let k=0;k<1024;k++)if(pixels[k]&&!visited.has(k)){
 let group=[k];visited.add(k)
 for(let p of group)for(let v of [p-1,p+1,p-32,p+32,p-33,p+33,p-31,p+31])
 if(pixels[v]&&!visited.has(v)){visited.add(v);group.push(v)}
 groups.push(group)
 }
 for(let group of groups)if(group.length<7)for(let p of group)delete pixels[p]
 }
 if(!state)full[i]=pixels
 if(!state||draw)previews.push(pixels)
 let template=JSON.parse(fs.readFileSync(out+id+'.json')),textures={particle:'#layer0'},elements=[],tints=[],tintMap=new Map()
 let tint=(index,mask,zone)=>{
 let key=index*256+mask*8+zone
 if(!tintMap.has(key)){tintMap.set(key,tints.length);tints.push({type:'masterforge:tool_material',layer:+order[index],mask,zone})}
 return tintMap.get(key)}
 for(let j=0;j<order.length;j++){
 let file=id+'_'+j
 if(!pixels.some(p=>p?.layer===j))throw Error('empty '+file)
 png(arms+file,32,32,(x,y)=>get(x,y)?.layer===j?get(x,y).color:null)
 textures['layer'+j]='masterforge:item/armory/'+file
 }
 for(let y=0;y<32;y++)for(let x=0;x<32;x++){
 let p=get(x,y);if(!p)continue
 let neighbors=[[0,-1],[1,0],[0,1],[-1,0]].map(([dx,dy])=>get(x+dx,y+dy))
 let edge=neighbors.some(v=>!v)
 let mask=((x+y+Math.floor(y/6))%4===0?1:0)|((x*23+y*37+x*y*11)%13<2?2:0)|((x+2*y)%11<3?4:0)|(p.l>190?8:0)
 let distance=x-y,zone=armor?(y<9?3:y>21?1:Math.abs(x-16)>7?2:4):order[p.layer]==='0'?1:order[p.layer]==='1'?3:edge?2:4
 if(p.l<60)zone=0
 else if(!armor&&order[p.layer]==='2'){
    if((x+y)%7<2||edge)zone=2
    else if((x+y)%7===3)zone=3
 }

 let depth=armor?.39:bow?.42:.32
 p.depth=depth;p.idx=tint(p.layer,mask,zone);p.edge=edge
 }
 function piece(x,y,end,p,index,depth){
 let a=x/2,b=end/2,c=y/2,d=c+.5
 let face=uv=>({texture:'#layer'+p.layer,uv,tintindex:index})
 let faces={south:face([a,c,b,d]),north:face([b,c,a,d]),up:face([a,c,b,d]),down:face([a,c,b,d]),east:face([b-.5,c,b,d]),west:face([a,c,a+.5,d])}
 return {from:[a,16-d,8-depth],to:[b,16-c,8+depth],faces}
 }
 for(let y=0;y<32;y++)for(let x=0;x<32;){
 let p=get(x,y);if(!p){x++;continue}
 let start=x++;while(get(x,y)?.idx===p.idx&&get(x,y).depth===p.depth)x++
 let cuboid=piece(start,y,x,p,p.idx,p.depth)
 // Occluded faces between two solid runs never contribute to the silhouette.
 if(get(start-1,y)?.depth>=p.depth)delete cuboid.faces.west
 if(get(x,y)?.depth>=p.depth)delete cuboid.faces.east
 for(let [side,dy] of [['up',-1],['down',1]]){
 let hidden=true
 for(let u=start;u<x;u++)if(!(get(u,y+dy)?.depth>=p.depth)){hidden=false;break}
 if(hidden)delete cuboid.faces[side]
 }
 elements.push(cuboid)
 }
 let base={...(template.display?{display:template.display}:{}),gui_light:'front',textures,elements}
 if(i===21)base.display=JSON.parse(fs.readFileSync(out+'sword.json')).display
 if(!armor&&base.display){
   for(let hand of ['lefthand','righthand']){
     const first=base.display['firstperson_'+hand],third=base.display['thirdperson_'+hand]
     if(first&&['cleaver','hammer','scythe','lumberaxe','excavator'].includes(n)){
       first.scale=[.68,.68,.68]
       first.translation=[.2,3.65,.15]
     }
     if(third&&n==='cleaver'){
       third.scale=[1.18,1.18,1.18]
       third.translation=[0,7,.5]
     }
     if(i===16||i===17){
       if(third)third.rotation[2]=0
       if(first)first.rotation[2]=0
     }
   }
 }
 json(out+'armory/'+id,base)
 refs[state]={type:'minecraft:model',model:'masterforge:item/armory/'+id,tints}

 // A few extra front and back faces suffice for cracks and luminous inlays.
 const overlay=(name,accept,light)=>{
 let pieces=[]
 for(let y=0;y<32;y++)for(let x=0;x<32;x++){
 let p=get(x,y);if(!p||!accept(p,x,y))continue
 let el=piece(x,y,x+1,p,0,p.depth+(light?.015:.025))
 el.faces={north:el.faces.north,south:el.faces.south}
 if(light)el.light_emission=14
 pieces.push(el)
 }
 if(!pieces.length){
   let k=pixels.findIndex(p=>p && p.l>140),p=pixels[k]
   if(!p)throw new Error('Empty detail '+id+' '+name)
   let el=piece(k%32,k>>5,k%32+1,p,0,p.depth+.025)
   el.faces={north:el.faces.north,south:el.faces.south}
   if(light)el.light_emission=14
   pieces.push(el)
 }
 json(out+'armory/'+id+'_'+name,{...base,elements:pieces})
 return {type:'minecraft:model',model:'masterforge:item/armory/'+id+'_'+name,tints:[{type:'minecraft:constant',value:light?-36561:-14671574}]}
 }
 if(!broken){
 let on={type:'minecraft:composite',models:[refs[state]]}
 let empty={type:'minecraft:empty'}
 let wear=[.25,.5,.75,.9].map((threshold,index)=>({threshold,model:overlay('wear'+index,(p,x,y)=>p.l>50&&((x-y+34+Math.floor(y/3))%8===2&&((x+y*3)%10)<(index+1)*2||index>1&&p.edge&&(x*3+y)%7<index-1||index===3&&(x+y*3)%13===0),false)}))
 on.models.push({type:'minecraft:range_dispatch',property:'masterforge:armory_state',fallback:empty,entries:wear})
 let glow=overlay('glow',(p,x,y)=>p.l>110&&(x+2*y)%9===1,true)
 on.models.push({type:'minecraft:range_dispatch',property:'masterforge:armory_state',upgrade:'glowing',fallback:empty,entries:[{threshold:1,model:glow}]})
 refs[state]=on
 }
 }
 let intact=refs['']
 if(bow)intact=require('./bow.cjs')(out,refs,json)
 if(i===18)intact={type:'minecraft:condition',property:'minecraft:has_component',component:'minecraft:charged_projectiles',on_true:refs['_draw_2'],on_false:intact}
 // The distant variant shares textures and has no per-pixel geometry or animated overlays.
 function compact(suffix,detail){
   let base=JSON.parse(fs.readFileSync(out+'armory/'+n+suffix+'.json'))
   let name='armory/'+n+suffix+'_compact'
   json(out+name,{parent:armor?'minecraft:item/generated':'minecraft:item/handheld',textures:base.textures,display:base.display})
   let simple={type:'minecraft:model',model:'masterforge:item/'+name,
     tints:[...order].map(layer=>({type:'masterforge:tool_material',layer:+layer}))}
   return {type:'minecraft:condition',property:'masterforge:compact_tool',on_true:simple,on_false:detail}
 }
 json(root+'items/'+n,{model:{type:'minecraft:condition',property:'masterforge:broken_tool',on_true:compact('_broken',refs._broken),on_false:compact('',intact)}})
}
png(tmp+'all',640,400,(x,y)=>{
 let p=previews[(y/80|0)*8+(x/80|0)]?.[(y%80/2.5|0)*32+(x%80/2.5|0)]
 return p?.color||[37,40,51]
})

// Isolated part silhouettes are shared by templates, reusable casts and clay casts.

const isolated='small_blade large_blade head axe_head handle tough_handle binding tough_binding - cross_guard - large_plate - - - repair_kit'.split(' ')
function cut(sheet,i){
 let result=[]
 for(let y=0;y<32;y++)for(let x=0;x<32;x++){
 let k=((Math.floor(i/4)*32+y)*128+i%4*32+x)*4,[r,g,b,a]=sheet.subarray(k,k+4)
 if(a>116)result[y*32+x]={l:Math.min(255,Math.round(.45*r+.45*g+.25*b))}
 }
 return result
}
let partArt={}
isolated.forEach((s,i)=>{if(s!=='-')partArt[s]=cut(raw3,i)})
partArt.fletching=cut(raw2,15)
partArt.arrow_head=cut(raw2,14)
for(let [key,i] of Object.entries({shovel_head:25,hammer_head:10,broad_axe_head:22,excavator_head:23,kama_head:5,knife_blade:3,sign_head:8,pan_head:7,bow_limb:16,arrow_shaft:19})){
 partArt[key]=full[i].map((p,k)=>{
 let x=k%32,y=k>>5
 if(key==='bow_limb')return y<17&&p.layer===0?p:null
 if(key==='arrow_shaft')return p.layer===0?p:null
 if(key==='knife_blade')return x-y>0?p:null
 return x-y>({hammer_head:2,sign_head:-10,kama_head:-6,pan_head:-6}[key]??0)?p:null
 })
}
partArt.shard=partArt.arrow_head.map((p,k)=>k%32>11?p:null)
partArt.bowstring=[]
for(let i=2;i<30;i++)for(let s=0;s<2;s++)partArt.bowstring[i*32+30-i+s]={l:s?135:237}
let silhouettes={}
function fit(pixels,size){
 let keys=Object.keys(pixels).map(Number).filter(k=>pixels[k])
 let xs=keys.map(k=>k%32),ys=keys.map(k=>k>>5)
 let x0=Math.min(...xs),x1=Math.max(...xs),y0=Math.min(...ys),y1=Math.max(...ys)
 let scale=Math.max(x1-x0+1,y1-y0+1)/size
 return (x,y)=>{
 let u=Math.round((x-15.5)*scale+(x1+x0)/2),v=Math.round((y-15.5)*scale+(y1+y0)/2)
 return u>=x0&&u<=x1&&v>=y0&&v<=y1?pixels[v*32+u]:null
 }
}
const partDir=root+'textures/item/material_parts/',molds=root+'textures/item/workshop_molds/'
const builtins=fs.readdirSync(partDir+'masterforge/builtin')
for(let [name,pixels] of Object.entries(partArt)){
 let shape=fit(pixels,28),hole=fit(pixels,22)
 silhouettes[name]=shape
 let gray=(x,y)=>{let p=shape(x,y);return p?[p.l,p.l,p.l]:null}
 png(partDir+'fallback/'+name,32,32,gray)
 for(let suffix of ['pattern','cast','clay_cast']){
 let path=molds+name+'_'+suffix
 if(!fs.existsSync(path+'.png'))continue
 let palette=suffix==='cast'?[255,196,61]:suffix==='pattern'?[219,176,106]:[192,110,72]
 png(path,32,32,(x,y)=>{
 let border=Math.min(x,y,31-x,31-y),cut=hole(x,y)
 if(cut&&suffix!=='pattern')return null
 let adjacent=hole(x+1,y)||hole(x-1,y)||hole(x,y+1)||hole(x,y-1)
 let strength=cut?.24:adjacent?(hole(x,y-1)?1.38:.56):border===0?.46:border===1?(x===1||y===1?1.37:.69):border===2?.81:((x+y)%17<4?1.11:.98)
 return palette.map((v,i)=>Math.min(255,Math.round(v*strength+(strength>1&&i===2?42:0))))
 })
 }
}
const materials='src/main/resources/data/masterforge/masterforge/tool_material/'
let count=0
for(let file of builtins){
 let key=file.slice(0,-4)
 let kind=Object.keys(partArt).sort((a,b)=>b.length-a.length).find(k=>key.endsWith('_'+k))
 if(!kind)continue
 let mat=key.slice(0,-kind.length-1)
 let profile=root+'armory/materials/'+mat+'.json'
 let palette=fs.existsSync(profile)?JSON.parse(fs.readFileSync(profile)):null
 let definition=materials+mat+'.json'
 if(!palette&&!fs.existsSync(definition))continue
 let base=palette?.base??'#'+JSON.parse(fs.readFileSync(definition,'utf8')).color.toString(16).padStart(6,'0')
 png(partDir+'masterforge/builtin/'+key,32,32,(x,y)=>{
 let p=silhouettes[kind](x,y)
 if(!p)return null
 let grain=(x+y+Math.floor(y/6))%4===0,fleck=(x*23+y*37+x*y*11)%13<2,facet=(x+2*y)%11<3
 let c=!palette?base:p.l>190?palette.edge:palette.pattern==='grain'&&grain||palette.pattern==='stone'&&fleck?palette.shadow:fleck&&palette.glow?palette.glow:facet?palette.highlight:base
 return [1,3,5].map(k=>Math.floor(parseInt(c.slice(k,k+2),16)*p.l/255))
 })
 count++
}
console.log('Part types',Object.keys(partArt).length,'builtin sprites',count)
png(tmp+'parts',512,256,(x,y)=>{
 let shape=Object.values(silhouettes)[(y>>6)*8+(x>>6)],p=shape?.((x%64)>>1,(y%64)>>1)
 return p?[p.l,p.l,p.l]:[36,40,52]
})

// Material data packs use the same silhouette with per-pixel tint indices. No Cartesian product.
for(let [name,shape] of Object.entries(silhouettes)){
 const elements=[],tints=Array.from({length:16},(_,mask)=>({type:'masterforge:tool_material',layer:2,mask}))
 for(let y=0;y<32;y++)for(let x=0;x<32;x++){
   let p=shape(x,y)
   if(!p)continue
   let tintindex=((x+y+Math.floor(y/6))%4===0?1:0)|((x*23+y*37+x*y*11)%13<2?2:0)|((x+2*y)%11<3?4:0)|(p.l>190?8:0)
   let u=x/2,v=y/2
   const faces={}
   for(let [side,dx,dy] of [['north',0,0],['south',0,0],['east',1,0],['west',-1,0],['up',0,-1],['down',0,1]]){
     if((dx||dy)&&shape(x+dx,y+dy))continue
     faces[side]={texture:'#part',uv:side==='north'?[u+.5,v,u,v+.5]:[u,v,u+.5,v+.5],tintindex}
   }
   elements.push({from:[u,15.5-v,7.68],to:[u+.5,16-v,8.32],faces})
 }
 json(out+'armory/part_'+name,{gui_light:'front',textures:{particle:'#part',part:'masterforge:item/material_parts/fallback/'+name},elements})
 json(root+'items/pack_part/'+name,{model:{type:'minecraft:model',model:'masterforge:item/armory/part_'+name,tints}},2)
}

// Worn armor uses a doubled 64x32 layout.
const maps={}
for(const type of ['humanoid','humanoid_baby','humanoid_leggings']){
 let legs=type.endsWith('leggings'),map=maps[type]=[]
 function panel(u,v,w,h,kind,face){
  for(let y=0;y<h;y++)for(let x=0;x<w;x++){
   let d=Math.min(x,w-1-x),front=face==1,back=face==3,side=face==0||face==2
   let L=0,V=([65,134,199,232,210,169,154,139][Math.min(d,7)])-(y%6)*5
   function band(lum=215){L=1;V=lum}
   function dark(lum=54){L=2;V=lum}
   function rim(t){if(t===0)band(250);if(t==1)band(135);if(t==2)dark(44);if(t==3){L=0;V=250}}
   if(kind=='cap'){if(y==0||y==h-1)V=91;else if(y==1)V=248;if(d==w/2-1)band(182)}
   if(kind=='helm'){
    if(y===0)V=104
    if(y===1)V=252
    rim(y-4+(front?Math.floor(d/3):0))
    if(front){
     if(y>=7&&y<=9&&d>=2)continue
     if(y>9&&d>=6)continue
     if(y>9&&d==5)band()
     if(y>9&&d<5){L=0;V=y==10?249:Math.max(70,V-40)}
     if(d>=6&&y<6)band(d==7?255:162)
     if(Math.abs(y-4)+7-d<=2)dark(y<5?243:150)
    }
    if(side&&y>6&&y<13&&d>=2)V-=42
    if(y==14)band(241)
    if(y==15)dark()
   }
   if(kind=='body'){
    let k=y+Math.floor(d/2)
    if(front&&y<3&&d>=4)dark(55)
    if(front&&d>=3)rim(y-1-Math.floor((d-3)/2))
    if(front&&y>=7&&d>5)V+=34
    if(!side&&y>=9){let q=y-Math.floor(d/2);if(q==9||q==14)band(230);else if(q==10||q==15)dark();else if(q==11||q==16)V=245}
    if(front&&Math.abs(y-7)+7-d<3)dark(230-Math.abs(y-6)*40)
    if(back&&Math.abs(y-9)+7-d<5)band(d%2?155:240)
    if(y>=19)dark(y===19?49:y===20?153:86)
    if(y>=20&&d>=5&&!side)band(y==20||d==5?250:137)
    if(y>=22&&!front)dark(72)
   }
   if(kind=='arm'){
    if(y>=12&&y<16)dark(50+d*13)
    if(y<12){rim(y-7-Math.floor(d/2));if(y==0||y==6)V=244;if(y==5&&d==3)band();if(y==11)dark()}
    else if(y>=16){rim(y-16);if(y==22)band();if(y==23)dark()}
   }
   if(kind=='leg'){
    if(y<3){V=112+d*36;if(y===0)dark(41)}
    if(y<7&&y>=3){V=100+d*37;if(y==6)band(197)}
    if(y>=7&&y<11){V=70+d*28;if(y===7)dark()}
    if(y>=11){V=107+d*39;if(y==11)band(240);if(y==16)dark()}
    if(front&&Math.abs(y-14)+3-d<3)band(y==13?255:165)
    if(y>=17)dark(66)
   }
   if(kind=='waist'){
    if(y<19)continue
    if(y<22)dark()
    else band(y==22?219:125)
   }
   if(kind=='boot'){
    if(y<16)continue
    rim(y-16)
    if(y==21)V=245
    if(y==22)band(170)
    if(y==23)dark()
   }
   V=Math.max(22,Math.min(255,V))
   map[(v+y)*128+u+x]={L,V}
  }
 }
 function box(u,v,w,h,z,k){
  if(k!='waist'&&k!='boot')panel(u+z,v,w,z,'cap',0)
  if(k=='boot'||k=='arm')panel(u+z+w,v,w,z,'cap',0)
  let x=u
  ;[z,w,z,w].forEach((l,f)=>{panel(x,v+z,l,h,k,f);x+=l})
 }
 if(!legs){box(0,0,16,16,16,'helm');box(80,32,8,24,8,'arm')}
 box(32,32,16,24,8,legs?'waist':'body')
 box(0,32,8,24,8,legs?'leg':'boot')
 if(type!=='humanoid_baby'){
   for(let y=0;y<32;y++)for(let x=64;x<128;x++){
     const rim=y%8===0||y%8===7
     map[y*128+x]={L:rim?1:(x%14===0&&y%8===3?2:0),V:rim?(y%8===0?249:114):[114,164,239,215,190,164,120,101][y%8]-(x%8)*3}
   }
 }
 ;['core','plate','trim'].forEach((key,i)=>png(root+'textures/entity/equipment/'+type+'/forged_'+key,128,64,(x,y)=>{
 let p=map[y*128+x];return p?.L===i?[p.V,p.V,p.V]:null}))
}
png(tmp+'worn',432,288,(x,y)=>{
 let side=x>=216,X=Math.floor(x%216/4)-11,Y=Math.floor(y/4)-4
 let p,leg=maps.humanoid_leggings,body=maps.humanoid
 if(Y>=0&&Y<16&&X>=8&&X<24)p=body[(16+Y)*128+(side?48:16)+X-8]
 if(Y>=16&&Y<40&&X>=0&&X<32){
 if(X>=8&&X<24)p=body[(40+Y-16)*128+(side?64:40)+X-8]
 else p=body[(40+Y-16)*128+(side?104:88)+(X<8?X:31-X)]
 }
 if(Y>=40&&Y<64&&X>=8&&X<24){let k=(40+Y-40)*128+(side?24:8)+(X<16?X-8:23-X);p=body[k]||leg[k]}
 return p?[[173,200,235],[255,185,62],[206,58,74]][p.L].map(c=>c*p.V/255):[37,40,51]
})
}
