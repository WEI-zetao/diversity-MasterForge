#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
scratch="$(mktemp -d "${TMPDIR:-/tmp}/masterforge-part-production.XXXXXX")"
log="$scratch/run.log"
soak_rounds="${MF_SOAK_ROUNDS:-0}"
printf '%s\n' 'eula=true' > "$scratch/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=0' 'online-mode=false' \
  'view-distance=3' 'simulation-distance=3' 'pause-when-empty-seconds=0' 'generate-structures=false' 'level-type=minecraft:flat' \
  'generator-settings={"layers":[{"height":1,"block":"minecraft:bedrock"},{"height":2,"block":"minecraft:dirt"},{"height":1,"block":"minecraft:grass_block"}],"biome":"minecraft:plains"}' \
  > "$scratch/server.properties"
fixture="$scratch/world/datapacks/fuel-check"
mkdir -p "$fixture/data/masterforge_test/recipe" "$fixture/data/masterforge_test/masterforge/tool_material"
printf '%s\n' '{"pack":{"min_format":121,"max_format":121,"description":"Fuel regression fixture"}}' > "$fixture/pack.mcmeta"
cp -R tests/production-resources/data/masterforge_test/. "$fixture/data/masterforge_test/"
cp -R tests/production-resources/production_fixture/data/. "$fixture/data/"
printf 'Test log: %s\n' "$log"
./gradlew runServer --offline --no-daemon -I tests/part-production.init.gradle \
  -Dmasterforge.smoke.dir="$scratch" -Dmasterforge.soak.rounds="$soak_rounds" > "$log" 2>&1 || { tail -75 "$log"; exit 1; }
# A crashed server can still return a successful Gradle exit code.
if grep -E 'java.lang.AssertionError|Encountered an unexpected exception' "$log"; then
  exit 1
fi
for suite in MATERIAL_BALANCE MATERIAL_UPGRADES EMBOSSMENT SLIME_ISLAND \
  GADGET RACK WOOD_TRANSPORT FANCY_FRAME SPAGHETTI SLIME_CHANNEL METAL_FORMS \
  CASTING_INTERACTIONS FORGE_BASES ADVANCED_TOOL MELEE_TOOLS FORGE CRAFTING_STATION \
  RANGED MATERIAL_PARTS MODIFIER_PACK UPGRADE_TRAITS MODIFIER MOLTEN_TRANSFER \
  SEARED_GLASS SEARED_MASONRY NETHER_METALS FRACTIONAL_ALLOYS CASTING MOLTEN_BUCKETS \
  NONMETAL_CASTING SEARED_FURNACE TINKER_TANK FOUNDRY_ROUTE MAXIMUM_SMELTERY PART_PRODUCTION
do
  grep -w "${suite}_CHECK_PASSED" "$log" || { echo "Missing check: $suite" >&2; exit 1; }
done

if [ "$soak_rounds" -gt 0 ]; then
  grep -F "FOUNDRY_SOAK_PASSED: $soak_rounds " "$log"
fi
