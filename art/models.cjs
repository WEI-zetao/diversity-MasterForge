// Run from the project root after adding a layer or a part, not after repainting a PNG.
const fs = require('node:fs')
const path = require('node:path')
const bows = require('./bows.json')
const root = 'src/main/resources/assets/masterforge/'
const item = 'masterforge:item/'
const check = process.argv.includes('--check')
const write = (file, data) => {
  file = root + file + '.json'
  const text = JSON.stringify(data) + '\n'
  if (fs.existsSync(file) && fs.readFileSync(file, 'utf8').replaceAll('\r\n','\n') === text) return
  if (check) throw Error('Outdated model: ' + file)
  fs.mkdirSync(path.dirname(file), {recursive:true})
  fs.writeFileSync(file, text)
}

// Layer order is back to front. The digit selects handle, binding, head or fourth material.
const tools = {
  pickaxe: '0handle 2head 1binding',
  axe: '0handle 2head 1binding',
  shovel: '0handle 2head 1binding',
  kama: '0handle 2head 1binding',
  sword: '0handle 2blade 1hilt',
  rapier: '0handle 2blade 1guard',
  katana: '0handle 2blade 1guard 3binding',
  cleaver: '0handle 2head 1shield 3guard',
  battle_sign: '0handle 2head',
  fry_pan: '0handle 2head',
  mattock: '0handle 2head 1back',
  hammer: '0handle 2head 1front 3back',
  scythe: '0handle 2head 1binding 3accessory',
  excavator: '0handle 2head 1grip 3binding',
  lumberaxe: '0handle 2head 1shield 3binding',
  shuriken: '0shuriken 2shuriken2 1shuriken3 3shuriken4',
  arrow: '0shaft 2head 1fletching',
  shortbow: '0limb_bottom 2limb_top 3grip 1bowstring',
  crossbow: '0body 2limb 1binding 3bowstring'
}

function model(id, folder, layers, display) {
  const part = folder === 'parts'
  const textures = {particle:'#layer0', white:item+'palette_white'}
  const tints = []
  for (const [i, spec] of layers.entries()) {
    const layer = Number(spec[0])
    const file = folder + '/' + spec.slice(1)
    const png = fs.readFileSync(root+'textures/item/'+file+'.png')
    if (png.readUInt32BE(16) !== 16 || png.readUInt32BE(20) !== 16) throw Error('Expected 16x16: '+file)
    textures['layer'+i] = item+file
    for (let shade=0; shade<5; shade++) {
      const zone = part ? 0 : [1,3,2,3][layer]
      tints.push({type:'masterforge:tool_material', layer, shade, zone})
    }
  }
  const parent = part || id.startsWith('forged_') ? 'minecraft:item/generated' : 'minecraft:item/handheld'
  write('models/item/'+id, {parent, loader:'masterforge:palette_item', textures, display})
  return {type:'minecraft:model', model:item+id, tints}
}

for (const [name, spec] of Object.entries(tools)) {
  const layers = spec.split(' ')
  const display = bows[name]
  const make = (suffix, pieces, transform=display) => model(name+suffix, name, pieces, transform)
  let intact = make('', layers)
  const broken = layers.map(piece => {
    const key = piece.slice(1)
    if (key === 'bowstring') return piece+'_broken'
    const target = name === 'hammer' ? 'handle' : name === 'arrow' ? 'shaft'
      : layers.includes('2blade') ? 'blade' : 'head'
    return key === target ? piece[0]+'broken_'+key : piece
  })
  if (display) {
    const entries = [0.01,0.65,0.9].map((threshold,i) => ({
      threshold, model: make('_draw_'+i, layers.map(piece => {
        if (piece.endsWith('bowstring') || (i && piece.slice(1).startsWith('limb'))) return piece+'_'+(i+1)
        return piece
      }))
    }))
    for (const [threshold,angle] of [[2,9],[3,-3]]) {
      const release = structuredClone(display)
      for (const [view,transform] of Object.entries(release)) {
        if (!view.includes('hand')) continue
        const strength = view.startsWith('first') ? 1 : 0.6
        transform.rotation[0] += angle*strength
        transform.translation[2] += angle*0.12*strength
      }
      entries.push({threshold, model:make('_release_'+threshold, layers, release)})
    }
    intact = {type:'minecraft:range_dispatch', property:'masterforge:bow_draw', fallback:intact, entries}
    if (name === 'crossbow') intact = {type:'minecraft:condition', property:'minecraft:has_component',
      component:'minecraft:charged_projectiles', on_true:entries[2].model, on_false:intact}
  }
  write('items/'+name, {model:{type:'minecraft:condition', property:'masterforge:broken_tool',
    on_true:make('_broken',broken), on_false:intact}})
}

// Armor stores core as head, plating as binding, and trim as handle.
const armor = ['helmet','chestplate','leggings','boots']
for (const slot of armor) {
  const id = 'forged_' + slot
  const make = broken => model(id + (broken ? '_broken' : ''), slot,
    [broken ? '2broken_core' : '2core', '1plate', '0trim'])
  write('items/'+id, {model:{type:'minecraft:condition', property:'masterforge:broken_tool',
    on_true:make(true), on_false:make(false)}})
}

// Both built-in items and data-pack carriers use the same model per part kind.
// Saved pack parts can still carry an explicit pre-split item_model component.
const oldArmor = {armor_plate:'armor_plating', armor_lining:'armor_trim'}
const parts = new Map()
for (const file of fs.readdirSync(root+'items/pack_part')) {
  const kind = path.basename(file,'.json')
  if (Object.hasOwn(oldArmor,kind)) continue
  const layers = ['2'+kind]
  const ref = model('parts/'+kind,'parts',layers)
  parts.set(kind,ref)
  write('items/pack_part/'+kind,{model:ref})
}
for (const [old,kind] of Object.entries(oldArmor)) write('items/pack_part/'+old,{model:parts.get(kind)})
// Mirror Material.hasStaticPart. Saved parts still have registered item IDs even
// when the material no longer allows crafting them. Pack-only materials use carriers.
const source = fs.readFileSync('src/main/java/community/masterforge/tool/Material.java','utf8')
const builtins = [...source.matchAll(/public static final Material \w+ = new Material\("(\w+)"\)/g)]
if (!builtins.length) throw Error('No built-in materials found in Material.java')
let count = 0
for (const [,material] of builtins) {
  const file = 'src/main/resources/data/masterforge/masterforge/tool_material/'+material+'.json'
  const data = JSON.parse(fs.readFileSync(file,'utf8'))
  for (const part of new Set([...data.parts, ...(data.legacy_parts ?? [])])) {
    const kind = part.replace(/^masterforge:/,'')
    if (!parts.has(kind)) throw Error('Unknown part in '+file+': '+part)
    const id = material+'_'+kind
    write('items/'+id,{model:parts.get(kind)})
    write('models/item/'+id,{parent:item+'parts/'+kind})
    count++
  }
}
console.log(Object.keys(tools).length+' tools, '+armor.length+' armor pieces, '+parts.size+' part kinds, '+count+' built-in parts')
