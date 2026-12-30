// Convert chapter sources into a native DiversityCore book.
const fs=require('node:fs')
const assets='src/main/resources/assets/masterforge/',book=assets+'books/workshop/'
const data='src/main/resources/data/masterforge/'
const read=p=>JSON.parse(fs.readFileSync(p,'utf8'))
function write(p, value) {
  if (process.argv.includes('--check')) {
    require('node:assert/strict').deepStrictEqual(read(p), value, 'Guide out of date. Run node development/guide.cjs')
    return
  }
  fs.writeFileSync(p, JSON.stringify(value, null, 2) + '\n')
}
const ids={}
for(const file of fs.readdirSync(data+'recipe',{recursive:true}).filter(p=>p.endsWith('.json')).sort()){
 const r=read(data+'recipe/'+file)
 if(!['minecraft:crafting_shaped','minecraft:crafting_shapeless'].includes(r.type)||!r.result?.id)continue
 ids[r.result.id]??='masterforge:'+file.slice(0,-5).replaceAll('\\','/')
}
const chapters=[]
for(const section of read(book+'index.json')){
 const entries=[]
 for(const entry of read(book+section.data)){
  const p=read(book+entry.data)
  if(p.type){
   entries.push({id:'masterforge:'+entry.name,title:'@'+p.title,pages:[{type:p.type}]})
   continue
  }
  const title=p.title||(p.material?'material':'item')+'.masterforge.'+(p.material||p.tool)
  const elements=[]
  if(p.structure)elements.push({type:'structure',structure:p.structure})
  if(p.text)elements.push({type:'text',text:'@'+p.text})
  const items=new Set([...Object.values(p.structure?.palette||{}).map(state=>state.split('[')[0]),...(p.items||[])])
  for(const item of items)if(ids[item])elements.push({type:'recipe_view',reference:ids[item]})
  if(elements.length)entries.push({id:'masterforge:'+entry.name,title:'@'+title,pages:[{elements}]})
 }
 if(entries.length)chapters.push({id:'masterforge:section_'+section.name,title:'@'+section.title,entries})
}
fs.mkdirSync(data+'diversitycore/books',{recursive:true})
write(data+'diversitycore/books/workshop_guide.json',{schema:1,title:'@item.masterforge.workshop_guide',icon:'masterforge:workshop_guide',stylesheet:'masterforge:workshop_guide',cover:'masterforge:textures/item/workshop_guide.png',layout:{sidebar:true,width:520,height:340},chapters})
console.log('Core entries',chapters.flatMap(c=>c.entries).length)
