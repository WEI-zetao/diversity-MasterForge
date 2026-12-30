-- Run from the project root with aseprite -b --script development/armory/worn.lua
-- Re-import the original 10 masks by extracting assets/emendatusenigmatica/textures/armor/layer_{1,2}
-- from emendatusenigmatica-1.21.1-2.2.0-alpha-3.jar to development/armory/emendatusenigmatica/.
-- Emendatus Enigmatica numbers highlights first. MSF uses 0 = deep shadow, 4 = highlight.
local root = app.params.root or "."
local source = root.."/development/armory/emendatusenigmatica/"
local assets = root.."/src/main/resources/assets/masterforge/"
local parts = {"core", "plate", "trim"}
local core, plate, trim = table.unpack(parts)

-- Partition the vanilla 64x32 UV islands independently of the light/shadow masks.
-- Keep each source pixel, including the 90% gray highlights, in exactly one channel.
local function channel(layer, x, y)
  if layer == 2 then
    if x >= 16 then -- waistband, buckle and hip guards
      if y < 20 or y == 31 or (x >= 23 and x <= 24) then return trim end
      return y == 29 and core or plate
    end
    if y == 21 or y == 28 or y == 31 then return trim end
    if (x >= 4 and x < 8 and y >= 24 and y < 28) or (x < 4 and y >= 22 and y < 27) then return plate end
    return core
  end
  if y < 16 then -- cap, visor, cheek plates and cheek rims
    if y < 8 then return (x == 11 or x == 12) and trim or core end
    if y == 10 or y == 15 or ((x == 8 or x == 15) and y > 10) then return trim end
    if y < 10 or (x >= 24 and y >= 13) then return core end
    return plate
  end
  if x < 16 then -- boot cuff, toe and sole
    if y == 23 or y == 29 then return trim end
    if y == 24 or y == 31 or x >= 12 then return core end
    return plate
  end
  if x >= 40 then -- shoulders
    if y == 24 then return trim end
    return y == 23 and core or plate
  end
  if y < 20 then return core end -- collar
  if y == 20 or y == 29 or (y == 30 and x >= 23 and x <= 24) then return trim end
  -- Match the inventory icon: a broad core panel between the plated edges.
  if x < 20 or (x >= 28 and x < 32) or y > 29 then return core end
  if (x >= 21 and x <= 26) or (x >= 33 and x <= 38) then return core end
  return plate
end

local function import(layer)
  local pixels = {}
  local count = 0
  for index=0,4 do
    local mask = Image{fromFile=source.."layer_"..layer.."/0"..index..".png"}
    assert(mask.width == 64 and mask.height == 32 and mask.colorMode == ColorMode.RGB)
    for it in mask:pixels() do
      if app.pixelColor.rgbaA(it()) > 0 then
        local k = it.y*64 + it.x
        assert(not pixels[k], "Overlapping source masks")
        assert(it.y >= 16 or it.x < 32, "Source overlaps the raised plate UVs")
        pixels[k] = {channel(layer, it.x, it.y), 4-index, it()}
        count = count + 1
      end
    end
  end
  assert(count == (layer == 1 and 802 or 328), "Unexpected armor mask coverage")
  return pixels
end

local outer, inner = import(1), import(2)

-- Minecraft 26.3 uses a separate 64x64 layout for baby humanoids. Resample each
-- face alone to avoid bleeding across a seam or stretching an adult torso onto a leg.
local baby = {}
local function face(src, sx, sy, sw, sh, dx, dy, dw, dh)
  for y=0,dh-1 do for x=0,dw-1 do
    local u = sx + math.floor((x+0.5)*sw/dw)
    local v = sy + math.floor((y+0.5)*sh/dh)
    baby[(dy+y)*64+dx+x] = src[v*64+u]
  end end
end

local function box(src, u,v,w,h,d, x,y,a,b,c, skip)
  face(src, u+d,v,w,d, x+c,y,a,c)
  face(src, u+d+w,v,w,d, x+c+a,y,a,c)
  for _,pair in ipairs({{d,c},{w,a},{d,c},{w,a}}) do
    face(src, u,v+d+(skip or 0),pair[1],h, x,y+c,pair[2],b)
    u = u+pair[1]
    x = x+pair[2]
  end
end
box(outer, 0,0,8,8,8, 0,0,9,8,8)          -- helmet
box(outer, 16,16,8,12,4, 0,17,6,5,3)      -- body
box(inner, 16,16,8,3,4, 0,36,6,2,3,9)     -- belt
for _,y in ipairs({17,25}) do box(outer, 40,16,4,12,4, 30,y,2,5,3) end
for _,y in ipairs({17,24}) do box(inner, 0,16,4,12,4, 18,y,3,4,3) end
for _,y in ipairs({25,29}) do
  box(outer, 0,16,4,4,4, 0,y,3,1,3,8)
  -- Baby boots have just one row of side pixels. Carry the cuff through
  -- at the centre of both sides and the toe, keeping the heel in core.
  for side=0,2 do
    baby[(y+3)*64+side*3+1] = outer[29*64+side*4+2]
  end
end

-- ForgedShells' raised guards and upgrade geometry use texOffs(32,0). The
-- largest unwrapped child box is 28x11. Keep the full reserved island opaque.
for y=0,15 do for x=32,63 do
  local rim = y == 0 or y == 7 or y == 15
  local stud = (x%8 == 1 or x%8 == 6) and y%8 == 3
  local tone = ({4,3,2,2,2,1,0,1})[1+y%8]
  local sample = {rim and trim or (stud and core or plate), stud and 4 or tone, app.pixelColor.rgba(255,255,255,255)}
  outer[y*64+x] = sample
  inner[y*64+x] = sample
end end

local function export(type, pixels, height)
  local path = assets.."textures/entity/equipment/"..type.."/forged/"
  local layers, count = {}, 0
  for _,part in ipairs(parts) do
    app.fs.makeAllDirectories(path..part)
    for tone=0,4 do
      local mask = Image(64,height,ColorMode.RGB)
      local n = 0
      for k,p in pairs(pixels) do
        if p[1] == part and p[2] == tone then
          mask:drawPixel(k%64, math.floor(k/64), p[3])
          n = n+1
        end
      end
      if n > 0 then
        local id = part.."/"..tone
        mask:saveAs(path..id..".png")
        table.insert(layers, '      { "texture": "masterforge:forged/'..id..'" }')
        count = count+n
        print(type, id, n)
      end
    end
  end
  print(type, "exported pixels", count)
  return '    "'..type..'": [\n'..table.concat(layers,",\n")..'\n    ]'
end
local groups = {
  export("humanoid", outer, 32),
  export("humanoid_baby", baby, 64),
  export("humanoid_leggings", inner, 32)
}
local config = assert(io.open(assets.."equipment/forged_armor.json","wb"))
config:write('{\n  "layers": {\n'..table.concat(groups,",\n")..'\n  }\n}\n')
config:close()
