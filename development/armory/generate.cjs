// Rebuild with Node 22+ from the project root. The three source sheets use 32px cells.
const fs=require('node:fs'),z=require('node:zlib')
const root='src/main/resources/assets/masterforge/',tmp='build/arms/'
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

const more='shortbow crossbow arrow katana lumberaxe excavator mattock shovel'.split(' ')
names.push(...more)
let out=root+'models/item/',arms=root+'textures/item/armory/'
for(const dir of [arms,out+'armory/',root+'armory/materials/'])fs.mkdirSync(dir,{recursive:true})
const json=(path,data,pretty=0)=>fs.writeFileSync(path+'.json',JSON.stringify(data,null,pretty)+'\n')
const orders=['012','021','0213','021','0213','021','0213','02','02','012','0213','012','210','210','210','210','021','0213','0213','021','021','0213','0213','0213','021','012']
let previews=[],full=[]
png(arms+'ink',16,16,()=>[255,255,255])
const ramp=[48,135,218,255]
function index(p,x,y){
 return p.tone*4+((x+2*y)%5===0?1:(x*7+y*3+x*y)%11<2?2:(x+y)%4===0?3:0)
}
function reduce(source,order,i,draw,broken){
 let result=[]
 for(let y=0;y<16;y++)for(let x=0;x<16;x++){
  let k=y*64+x*2,group=[0,1,32,33].map(d=>source[k+d]).filter(Boolean)
  if(group.length<2)continue
  let p=group.sort((a,b)=>group.filter(v=>v.layer===b.layer).length-group.filter(v=>v.layer===a.layer).length)[0]
  let l=group.reduce((sum,v)=>sum+v.l,0)/group.length
  let tone=l<64?0:l<120?1:l<183?2:3
  if(group.length===2&&l<105)tone=0
  result[y*16+x]={layer:p.layer,tone}
 }
 for(let j=0;j<order.length;j++)if(!result.some(p=>p?.layer===j)){
  let k=source.findIndex(p=>p?.layer===j)
  if(k>=0)result[(k>>6)*16+((k%32)>>1)]={layer:j,tone:2}
 }
 if(i===16||i===17){
  const string=order.length-1
  result.forEach((p,k)=>{if(p.layer===string)delete result[k]})
  for(let y=1;y<=14;y++){
   if(broken&&y>4&&y<12)continue
   const x=Math.round((i===16?5.5:6)-draw*(1.5-Math.abs(y-7.5)/6.5))
   result[y*16+x]??={layer:string,tone:2}
   if(y===1||y===14)for(let u=x+1;u<x+3&&!result[y*16+u];u++)result[y*16+u]={layer:y===1?0:1,tone:2}
  }
  if(!broken)for(let y of [2,13]){
   let x=Math.round((i===16?5.5:6)-draw*.5)
   result[y*16+x]={layer:string,tone:2}
  }
  if(draw)for(let x=6-Math.round(draw*1.5);x<16;x++)
   result[7*16+x]={layer:1,tone:x===15?3:2}
 }
 if(i===19||i===20)for(let x=4;x<12;x++){
  if(!broken||x<10)result[(15-x)*16+x]={layer:0,tone:x%3?2:3}
 }
 result.forEach((p,k)=>{
  if(i===7&&p.layer===1)p.tone=Math.max(1,p.tone)
  if(i>=12&&i<=15&&p.layer===0&&p.tone===3&&k%16>=8)p.tone=2
 })
 if(i===7){
  // Rolled silver lip, recessed wok and reflected light along its lower curve.
  const bowl=['...2332..','..31...2.','.31....12','21......1','21....111','11...1211','.1123321.','..12221..','...11....']
  bowl.forEach((line,y)=>[...line].forEach((c,x)=>{
   const k=(y+1)*16+x+6
   if(result[k]?.layer===1)result[k].tone=c==='.'?0:+c
  }))
 }
 if((i===19||i===20)&&!broken){
  for(let [x,y,tone] of [[14,1,3],[13,1,2],[12,2,3],[13,2,2],[14,2,1],[12,3,2],[13,3,1],[11,3,2]])
    result[y*16+x]={layer:1,tone}
 }
 if(i===6&&!broken){
  // Chamfered tips and a hollow central eye.
  for(let [u,v,t] of [[0,7,3],[1,7,2],[1,6,2],[2,6,3],[2,8,1],[3,8,2],[4,8,1],[5,8,1],[5,7,3],[6,7,2],[6,6,1]]){
   let x=u,y=v
   for(let layer of [1,0,2,3]){
    result[y*16+x]={layer,tone:t}
    ;[x,y]=[15-y,x]
   }
  }
  for(let k of [119,120,135,136])delete result[k]
 }
 return result.map(({layer,tone})=>{
  let l=ramp[tone],base=[[177,100,240],[255,183,43],[105,207,255],[254,88,75]][+order[layer]]
  let color=tone===0?[28,23,46]:base.map(c=>Math.round(tone===3?c*.35+166:tone===1?c*.57:c))
  return {layer,tone,l,color}
 })
}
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
 pixels=reduce(pixels,order,i,draw,broken)
 get=(x,y)=>x<0||x>=16||y<0||y>=16?null:pixels[y*16+x]
 if(!state||draw)previews.push(pixels)
 let template=JSON.parse(fs.readFileSync(out+id+'.json')),textures={ink:'masterforge:item/armory/ink',particle:'#layer0'},elements=[],tints=[],tintMap=new Map()
 let tint=(index,mask,zone)=>{
 let key=index*256+mask*8+zone
 if(!tintMap.has(key)){tintMap.set(key,tints.length);tints.push({type:'masterforge:tool_material',layer:+order[index],mask,zone})}
 return tintMap.get(key)}
 for(let j=0;j<order.length;j++){
 let file=id+'_'+j
 if(!pixels.some(p=>p?.layer===j))throw Error('empty '+file)
 png(arms+file,16,16,(x,y)=>get(x,y)?.layer===j?Array(3).fill(order.length===4?(get(x,y).tone===0?48:get(x,y).tone===1?135:255):get(x,y).l):null)
 textures['layer'+j]='masterforge:item/armory/'+file
 }
 for(let y=0;y<16;y++)for(let x=0;x<16;x++){
 let p=get(x,y);if(!p)continue
 let neighbors=[[0,-1],[1,0],[0,1],[-1,0]].map(([dx,dy])=>get(x+dx,y+dy))
 let edge=neighbors.some(v=>!v)
 let mask=index(p,x,y),zone=order[p.layer]==='0'?1:order[p.layer]==='2'?(p.tone===3?2:4):3







 let depth=armor?.39:bow?.42:.32
 p.depth=depth;p.idx=tint(p.layer,mask,zone);p.edge=edge
 }
 function piece(x,y,end,p,index,depth){
 let a=x,b=end,c=y,d=c+1
 let face=uv=>({texture:'#ink',uv,tintindex:index})
 let faces={south:face([a,c,b,d]),north:face([b,c,a,d]),up:face([a,c,b,d]),down:face([a,c,b,d]),east:face([b-1,c,b,d]),west:face([a,c,a+1,d])}
 return {from:[a,16-d,8-depth],to:[b,16-c,8+depth],faces}
 }
 for(let y=0;y<16;y++)for(let x=0;x<16;){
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
 // Keep the inventory orthographic. A tilted GUI exposes differently lit side faces.
 base.display??={}
 base.display.gui={rotation:[0,0,0],scale:[1,1,1]}
 json(out+'armory/'+id,base)
 refs[state]={type:'minecraft:model',model:'masterforge:item/armory/'+id,tints}

 // A few extra front and back faces suffice for cracks and luminous inlays.
 const overlay=(name,accept,light)=>{
 let pieces=[]
 for(let y=0;y<16;y++)for(let x=0;x<16;x++){
 let p=get(x,y);if(!p||!accept(p,x,y))continue
 let el=piece(x,y,x+1,p,0,p.depth+(light?.015:.025))
 el.faces={north:el.faces.north,south:el.faces.south}
 if(light)el.light_emission=14
 pieces.push(el)
 }
 if(!pieces.length){
   let k=pixels.findIndex(p=>p && p.l>140),p=pixels[k]
   if(!p)throw new Error('Empty detail '+id+' '+name)
   let el=piece(k%16,k>>4,k%16+1,p,0,p.depth+.025)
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
 let p=previews[(y/80|0)*8+(x/80|0)]?.[(y%80/5|0)*16+(x%80/5|0)]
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
for(let [key,i] of Object.entries({shovel_head:25,hammer_head:10,broad_axe_head:22,excavator_head:23,kama_head:5,knife_blade:3,sign_head:8,pan_head:7,bow_limb:17,arrow_shaft:19})){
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
 // Resolve the source footprint before quantizing, keeping a single connected edge.
 function sample(a,b){
   const u=(a-7.5)*scale+(x1+x0)/2,v=(b-7.5)*scale+(y1+y0)/2
   if(u<x0-.5||u>x1+.5||v<y0-.5||v>y1+.5)return null
   let lum=0,hits=0
   for(let iy=-1;iy<=1;iy++)for(let ix=-1;ix<=1;ix++){
     const px=Math.round(u+ix*scale/3),py=Math.round(v+iy*scale/3)
     if(px<x0||px>x1||py<y0||py>y1)continue
     const q=pixels[py*32+px]
     if(q){hits++;lum+=q.l}
   }
   return hits>=3?lum/hits:null
 }
 const l=sample(x,y)
 if(l===null)return null
 const lit=sample(x-1,y)===null||sample(x,y-1)===null
 const shadow=sample(x+1,y)===null||sample(x,y+1)===null
 const tone=lit&&shadow?(l>145?3:1):lit?(l>100?3:2):shadow?(l>190?1:0):l<95?1:l<222?2:3
 return {tone,l:ramp[tone]}
 }
}
const partDir=root+'textures/item/material_parts/',molds=root+'textures/item/workshop_molds/'
const importedCasts=require('./tic3-casts.json')
const builtins=fs.readdirSync(partDir+'masterforge/builtin')
for(let [name,pixels] of Object.entries(partArt)){
 let shape=fit(pixels,14),hole=fit(pixels,11)
 silhouettes[name]=shape
 let gray=(x,y)=>{let p=shape(x,y);return p?[p.l,p.l,p.l]:null}
 png(partDir+'fallback/'+name,16,16,gray)
 for(let suffix of ['pattern','cast','clay_cast']){
 if(suffix==='cast' && Object.hasOwn(importedCasts,name))continue
 let path=molds+name+'_'+suffix
 if(!fs.existsSync(path+'.png'))continue
 let palette=suffix==='cast'?[255,196,61]:suffix==='pattern'?[219,176,106]:[192,110,72]
 png(path,16,16,(x,y)=>{
 let border=Math.min(x,y,15-x,15-y),cut=hole(x,y)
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
 png(partDir+'masterforge/builtin/'+key,16,16,(x,y)=>{
 let p=silhouettes[kind](x,y)
 if(!p)return null
 if(!p.tone)return [31,25,50]
 return [1,3,5].map(k=>{
  const channel=c=>parseInt(c.slice(k,k+2),16)
  let mid=Math.min(255,Math.round(channel(base)*1.22+19))
  return p.tone===1?Math.round(mid*.53+9):p.tone===2?mid:Math.round(channel(palette?.edge??base)*.55+115)
 })
 })
 if(fs.existsSync(root+'items/'+key+'.json')){
   const tints=Array.from({length:16},(_,mask)=>({type:'masterforge:tool_material',layer:2,mask}))
   json(root+'items/'+key,{model:{type:'minecraft:model',model:'masterforge:item/armory/part_'+kind,tints}})
 }
 count++
}
console.log('Part types',Object.keys(partArt).length,'builtin sprites',count)
png(tmp+'parts',512,256,(x,y)=>{
 let shape=Object.values(silhouettes)[(y>>6)*8+(x>>6)],p=shape?.((x%64)>>2,(y%64)>>2)
 return p?[p.l,p.l,p.l]:[36,40,52]
})

// Material data packs use the same silhouette with per-pixel tint indices. No Cartesian product.
for(let [name,shape] of Object.entries(silhouettes)){

 const elements=[],tints=Array.from({length:16},(_,mask)=>({type:'masterforge:tool_material',layer:2,mask}))
 for(let y=0;y<16;y++)for(let x=0;x<16;x++){
   let p=shape(x,y)
   if(!p)continue
   let tintindex=index(p,x,y)
   let u=x,v=y
   const faces={}
   for(let [side,dx,dy] of [['north',0,0],['south',0,0],['east',1,0],['west',-1,0],['up',0,-1],['down',0,1]]){
     if((dx||dy)&&shape(x+dx,y+dy))continue
     faces[side]={texture:'#ink',uv:side==='north'?[u+1,v,u,v+1]:[u,v,u+1,v+1],tintindex}
   }
   elements.push({from:[u,15-v,7.68],to:[u+1,16-v,8.32],faces})
 }
 json(out+'armory/part_'+name,{gui_light:'front',textures:{ink:'masterforge:item/armory/ink',particle:'#part',part:'masterforge:item/material_parts/fallback/'+name},elements})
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
 ;['core','plate','trim'].forEach((key,i)=>png(root+'textures/entity/equipment/'+type+'/forged_'+key,64,32,(x,y)=>{
 let p=map[y*256+2*x]??map[y*256+2*x+1]
 return p?.L===i?Array(3).fill(p.V<75?72:p.V<140?151:p.V<200?215:255):null}))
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
// Native 16px metal stock. Holes and notches remain transparent in every finish.
const metals={alubrass:'ffc445',cobalt:'278eff',copper:'f17b4e',gold:'ffcf23',iron:'ced6e5',knightslime:'d478ff',manyullyn:'9946ed',pigiron:'ff9eab'}
const stock={
 gear:['......####......','..##..####..##..','.####.####.####.','.##############.','..############..','...##########...','#######..#######','######....######'],
 plate:['................','................','................','....###########.','...############.','..#############.','.##############.','.##############.','.##############.','.##############.','.#############..','.############...','.###########....'],
 ingot:['................','................','................','.........####...','.......########.','.....##########.','...############.','.##############.','.##############.','.#############..','.###########....','..########......','....####........'],
 nugget:['................','................','................','................','.......###......','.....######.....','....########....','....########....','....#######.....','.....#####......','......###.......']
}
stock.gear.push(...stock.gear.slice().reverse())
function metalPixel(kind,x,y,hex){
 const at=(u,v)=>stock[kind][v]?.[u]==='#'
 if(!at(x,y))return null
 const d=Math.hypot(x-7.5,y-7.5)
 let t=3
 if(!at(x,y+1)||!at(x+1,y))t=0
 else if(!at(x-1,y)||!at(x,y-1))t=1
 else if(kind==='gear'&&d<4.4)t=x+y<15?2:5
 else if(kind==='gear'&&d<5.4)t=x+y<15?5:2
 else if(kind==='ingot'&&y*2+x>=22)t=x<6?2:(x+y)%5===0?3:1
 else if(kind==='plate'&&(!at(x,y+2)||!at(x+2,y)))t=2
 else if(!at(x-2,y)||!at(x,y-2))t=5
 else if((x+y*2)%11<3)t=4
 else if(kind==='nugget'&&x<8)t=5
 return [0,2,4].map((i,j)=>{
  const c=parseInt(hex.slice(i,i+2),16)
  return Math.round(t<3?c*[.24,.46,.73][t]+[11,7,21][j]:c+(255-c)*[0,.47,.87][t-3])
 })
}
for(const [metal,hex] of Object.entries(metals))for(const kind of Object.keys(stock)){
 const path=root+'textures/item/'+metal+'_'+kind
 if(!fs.existsSync(path+'.png'))continue
 png(path,16,16,(x,y)=>metalPixel(kind,x,y,hex))
 const name=metal+'_'+kind
 json(out+name,{parent:'minecraft:item/generated',textures:{layer0:'masterforge:item/'+name}},2)
 json(root+'items/'+name,{model:{type:'minecraft:model',model:'masterforge:item/'+name}},2)
}
png(tmp+'stock',Object.keys(metals).length*64,256,(x,y)=>metalPixel(Object.keys(stock)[y>>6],(x>>2)%16,(y>>2)%16,Object.values(metals)[x>>6])||[37,40,51])

// Preserve the editable 16px item layers after rebuilding the legacy armor assets.
require('../../art/models.cjs')
