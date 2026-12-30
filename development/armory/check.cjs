// Run with Node.js 22+. Verify the actual shipped resources, without rewriting them.
const fs = require('node:fs')
const { createHash } = require('node:crypto')
const assert = require('node:assert/strict')
const root = 'src/main/resources/assets/masterforge/'
const read = file => JSON.parse(fs.readFileSync(root+file,'utf8'))
const ref = id => id.replace(/^masterforge:/,'')
const types = [...fs.readFileSync('src/main/java/community/masterforge/tool/ToolType.java','utf8')
  .matchAll(/^    [A-Z_]+\("([a-z_]+)"/gm)].map(m => m[1])
types.push('forged_helmet','forged_chestplate','forged_leggings','forged_boots')
assert.equal(types.length,23, 'Expected 19 tools and 4 armor pieces')
// Empty assembly slots reuse the full part sprite, including resource-pack overrides.
const legacy = root+'textures/gui/parts'
assert(!fs.existsSync(legacy) || !fs.readdirSync(legacy).some(file=>file.endsWith('.png')), legacy)
const parts = new Set()
for (const name of types) {
  const file = 'src/main/resources/data/masterforge/masterforge/tool_definition/'+name+'.json'
  for (const part of JSON.parse(fs.readFileSync(file,'utf8')).parts) parts.add(ref(part.item))
}
for (const id of parts) {
  const png = fs.readFileSync(root+'textures/item/parts/'+id+'.png')
  assert.equal(png.readUInt32BE(16), 16, id)
  assert.equal(png.readUInt32BE(20), 16, id)
}
const models = new Set(), textures = new Set()
function inspect(tree) {
  if(!tree || typeof tree !== 'object') return
  if(tree.type==='minecraft:model') {
    const name=ref(tree.model)
    assert(!name.includes('/held_'), name)
    const model=read('models/'+name+'.json')
    for(const value of Object.values(model.textures))if(value.startsWith('masterforge:'))textures.add(ref(value))
    if(model.loader === 'masterforge:palette_item') {
      const layers = Object.keys(model.textures).filter(key=>key.startsWith('layer'))
      assert(layers.length > 0 && layers.length <= 5, name)
      assert.equal(tree.tints.length, 5*layers.length, name)
      for (const [i,key] of layers.entries()) {
        const file = ref(model.textures[key])
        assert(!file.includes('/armory/') && !file.includes('/material_parts/'),file)
        const png = fs.readFileSync(root+'textures/'+file+'.png')
        assert.equal(png.readUInt32BE(16),16,file)
        assert.equal(png.readUInt32BE(20),16,file)
        for(let shade=0;shade<5;shade++) assert.equal(tree.tints[5*i+shade].shade,shade,name)
      }
      models.add(name)
      return
    }
    if(name.endsWith('_compact')){
      assert(tree.tints.length>=2)
      for(let i=0;i<tree.tints.length;i++)
        assert(fs.existsSync(root+'textures/'+ref(model.textures['layer'+i])+'.png'))
      models.add(name)
      return
    }
    assert(model.elements.length,name)
    // Four material layers with three independent tones each, one shared outline,
    // one wear color, one glow color, and transparent background.
    const layers=new Set(tree.tints.filter(t=>t.type==='masterforge:tool_material').map(t=>t.layer))
    assert(layers.size*3+4<=16,name)
    for(const layer of layers){
      const zones=new Set(tree.tints.filter(t=>t.layer===layer).map(t=>layer===2?2:t.zone))
      assert.equal(zones.size,1,name)
    }
    models.add(name)
    for(const element of model.elements) {
      for(let i=0;i<3;i++) assert(element.from[i]<element.to[i],name+' inverted cuboid')
      for(const face of Object.values(element.faces)) {
        const texture=ref(model.textures[face.texture.substring(1)])
        const tint=tree.tints[face.tintindex]
        assert(tint,name+' missing tint '+face.tintindex)
        if(tint.type==='masterforge:tool_material') {
          assert(tint.layer>=0 && tint.layer<4 && tint.mask>=0 && tint.mask<16)
        }
        assert(face.uv.every(x=>x>=0 && x<=16),name+' UV')

      }
    }
    return
  }
  Object.values(tree).forEach(inspect)
}
for(const type of types) {
  const item=read('items/'+type+'.json')
  assert.equal(item.model.property,'masterforge:broken_tool')
  inspect(item.model)
  for(const suffix of ['','_broken']) assert(models.has('item/'+type+suffix),type)
  if(type.endsWith('bow')) for(let n=0;n<3;n++)assert(models.has('item/'+type+'_draw_'+n))
}
for(const f of fs.readdirSync(root+'items/pack_part')) inspect(read('items/pack_part/'+f))
for (const slot of ['helmet','chestplate','leggings','boots']) {
  const tree = read('items/forged_'+slot+'.json').model
  for (const [branch,core] of [[tree.on_true,'broken_core'], [tree.on_false,'core']]) {
    const model = read('models/'+ref(branch.model)+'.json')
    assert.equal(model.loader,'masterforge:palette_item')
    assert.deepEqual([0,1,2].map(i=>model.textures['layer'+i]),
      [core,'plate','trim'].map(file=>'masterforge:item/'+slot+'/'+file))
    assert.deepEqual(branch.tints.map(t=>t.layer), [2,1,0].flatMap(i=>Array(5).fill(i)))
  }
}
const decode=require('./decode.cjs')
let checked=0,over=[]
function validate(file,w=16,h=16){
 const png=fs.readFileSync(root+'textures/'+file)
 assert.equal(png.readUInt32BE(16),w,file)
 assert.equal(png.readUInt32BE(20),h,file)
 checked++
 if(png[25]===3 && png[24]<=4)return
 const data=decode(png),colors=new Set()
 for(let i=0;i<data.length;i+=4)colors.add(data.readUInt32BE(i))
 if(colors.size<=16)return
 // Only the original pig iron ingot artwork uses an extended palette.
 if(file==='item/pigiron_ingot.png' &&
    createHash('sha256').update(png).digest('hex')==='c9e1222acfaa034d752dfc2c7932c526c54aae2e179db3d071dca25e21019713')return
 over.push(file)
}
for(const file of fs.readdirSync(root+'textures/item'))
 if(file.endsWith('.png'))validate('item/'+file)
for(const key of ['armory','workshop_molds'])
 for(const f of fs.readdirSync(root+'textures/item/'+key,{recursive:true}))
  if(f.endsWith('.png'))validate('item/'+key+'/'+f)
for (const slot of ['helmet','chestplate','leggings','boots']) {
  const [core,plate,trim,broken] = ['core','plate','trim','broken_core'].map(part => {
    const path = 'item/'+slot+'/'+part+'.png'
    validate(path)
    return decode(fs.readFileSync(root+'textures/'+path))
  })
  const source = process.argv.includes('--compare-armor') ? decode(fs.readFileSync('art/output/'+slot+'.png')) : null
  let changed = 0
  for (let k=0; k<core.length; k+=4) {
    const pixel = buf => buf[k+3] === 0 ? 0 : buf.readUInt32BE(k)
    assert([core,plate,trim].filter(pixel).length <= 1,slot+' overlapping layers at '+k/4)
    assert([broken,plate,trim].filter(pixel).length <= 1,slot+' overlapping broken layers at '+k/4)
    const intact = pixel(trim) || pixel(plate) || pixel(core)
    const damaged = pixel(trim) || pixel(plate) || pixel(broken)
    if (source) assert.equal(intact, pixel(source), slot+' changed source pixel '+k/4)
    if (intact !== damaged) changed++
  }
  assert(changed > 0,slot+' has no visible damage')
}
const worn = read('equipment/forged_armor.json').layers
for (const type of ['humanoid','humanoid_baby','humanoid_leggings']) {
  const height = type === 'humanoid_baby' ? 64 : 32
  const occupied = new Map(), tones = new Set(), parts = new Set()
  for (const layer of worn[type]) {
    const id = ref(layer.texture)
    assert.match(id,/^forged\/(core|plate|trim)\/[0-4]$/)
    const [,part,shade] = id.split('/')
    const file = 'entity/equipment/'+type+'/'+id+'.png'
    validate(file,64,height)
    const data = decode(fs.readFileSync(root+'textures/'+file))
    const start = occupied.size
    for (let i=0; i<data.length; i+=4) {
      if (!data[i+3]) continue
      assert(!occupied.has(i),file+' overlaps another layer at '+i/4)
      occupied.set(i,{shade:Number(shade),color:data.readUInt32BE(i)})
    }
    assert(occupied.size > start,'Empty mask '+file)
    parts.add(part)
    tones.add(shade)
  }
  assert.equal(tones.size,5,type)
  assert.equal(parts.size,3,type)
  if (type === 'humanoid_baby') continue
  const group = type === 'humanoid' ? 1 : 2
  for (let i=0; i<5; i++) {
    const mask = decode(fs.readFileSync(__dirname+'/emendatusenigmatica/layer_'+group+'/0'+i+'.png'))
    for (let k=0; k<mask.length; k+=4) {
      if (!mask[k+3]) continue
      assert.deepEqual(occupied.get(k),{shade:4-i,color:mask.readUInt32BE(k)},type+' source pixel '+k/4)
      occupied.delete(k)
    }
  }
  // The extra UV island is reserved for raised guards and upgrade details.
  for (const k of occupied.keys()) assert(k/4%64 >= 32 && k/4 < 64*16, type+' stray pixel '+k/4)
}
console.log({checked,over:over.length,examples:over.slice(0,3)})
assert.equal(over.length,0)
const palettes=fs.readdirSync(root+'armory/materials')
for(const file of palettes) {
  const p=read('armory/materials/'+file)
  for(const key of ['base','edge','highlight','shadow']) assert.match(p[key],/^#[0-9a-fA-F]{6}$/)
}
console.log('Armory OK', {items:types.length,models:models.size,textures:textures.size,palettes:palettes.length})
