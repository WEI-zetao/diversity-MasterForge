// Run from project root with Node 24 and JDK 25.
const fs=require('node:fs'),path=require('node:path'),os=require('node:os')
const {execFileSync}=require('node:child_process')
const source='src/main/resources/assets/masterforge/'
const out=path.resolve('build/distributions')
const work=fs.mkdtempSync(path.join(os.tmpdir(),'mf-art-'))
fs.mkdirSync(out,{recursive:true})
const files=dir=>fs.readdirSync(dir,{recursive:true}).filter(f=>fs.statSync(path.join(dir,f)).isFile()).map(f=>f.replaceAll('\\','/'))
function copy(src,target,file){
 fs.mkdirSync(path.dirname(target+file),{recursive:true})
 fs.copyFileSync(src+file,target+file)
}
const legacy=work+'/classic/'
const original=__dirname+'/classic/'
try{
 const shared=['armory/materials','textures/item/material_parts/masterforge/builtin','textures/item/material_parts/fallback','textures/item/workshop_molds','items/pack_part']
 for(const dir of shared)for(const f of files(source+dir))copy(source,legacy,dir+'/'+f)
 for(const dir of ['items','models/item','textures/entity/equipment/humanoid','textures/entity/equipment/humanoid_baby','textures/entity/equipment/humanoid_leggings'])fs.mkdirSync(legacy+dir,{recursive:true})
 for(const name of files(source+'models/item/armory').filter(n=>!n.startsWith('part_')&&!n.startsWith('held_')&&!n.includes('_release_')&&!/_(compact|glow|wear\d)\.json/.test(n)))
   copy(source,legacy,'models/item/'+name)
 require('./classic.cjs')(legacy,work+'/preview/')
 for(const f of files(original)){
   // Classic retains historical sprites for items removed from the mod.
   if(/^textures\/item\/(mud_brick|slimedrop_blood|slime_boots_blood|slime_sling_blood)\.png$/.test(f))continue
   copy(original,legacy,f)
 }
 const keys=files(legacy).filter(f=>!/^models\/item\/[^/]+\.json$/.test(f))
 for(const size of [32,16]){
   const dir=work+'/'+size+'/',target=dir+'assets/masterforge/'
   for(const file of keys)copy(size===32?legacy:source,target,file)
   // Include the current version's extra model and texture when switching over Classic.
   if(size===16){
     copy('src/main/resources/',dir,'licenses/emendatusenigmatica.txt')
     copy('src/main/resources/',dir,'THIRD_PARTY_NOTICES.txt')
     for(const folder of ['models/item/armory','textures/item/armory'])
       for(const file of files(source+folder))copy(source,target,folder+'/'+file)
     for(const slot of ['helmet','chestplate','leggings','boots']){
       for(const suffix of ['','_broken'])copy(source,target,'models/item/forged_'+slot+suffix+'.json')
       for(const part of ['core','broken_core','plate','trim'])copy(source,target,'textures/item/'+slot+'/'+part+'.png')
     }
     const worn=JSON.parse(fs.readFileSync(source+'equipment/forged_armor.json'))
     for(const [type,layers] of Object.entries(worn.layers))for(const layer of layers)
       copy(source,target,'textures/entity/equipment/'+type+'/'+layer.texture.split(':')[1]+'.png')
   }
   fs.writeFileSync(target+'armory/style.json',JSON.stringify({classic:size===32}))
   fs.writeFileSync(dir+'pack.mcmeta',JSON.stringify({pack:{min_format:[97,1],max_format:[97,1],description:'MasterForge • '+(size===32?'经典细节 32×32':'明亮像素 16×16')}}))
   const jar=process.env.JAVA_HOME?path.join(process.env.JAVA_HOME,'bin','jar'):'jar'
   const zip=path.join(out,'MasterForge-'+(size===32?'Classic-32x':'Bright-16x')+'.zip')
   execFileSync(jar,['--create','--file',zip,'--no-manifest','-C',dir,'.'])
   console.log(zip,files(dir).length)
 }
}finally{fs.rmSync(work,{recursive:true,force:true})}
