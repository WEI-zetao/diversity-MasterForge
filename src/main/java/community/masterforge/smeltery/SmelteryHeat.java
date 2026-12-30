package community.masterforge.smeltery;

import community.masterforge.power.PowerCell;
import community.masterforge.smeltery.SmelteryEntity.Fuel;
import static community.masterforge.smeltery.SmelteryEntity.POWER;
import static community.masterforge.smeltery.SmelteryEntity.TICKS_PER_BURN;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** One paid burn advances every eligible slot, even if its supply tank has since changed. */
final class SmelteryHeat {
    private final SmelteryEntity owner;
    private List<BlockPos> tanks = List.of();
    private int legacyLava;
    private static final String LAVA = "minecraft:lava";
    private int heatRemainder;
    private String selectedFuel = "";

    SmelteryHeat(SmelteryEntity owner) { this.owner = owner; }
    void connect(List<BlockPos> positions) { tanks = List.copyOf(positions); }

    private record Credit(String id, int temperature, int ticks) {
        static final Codec<List<Credit>> CODEC = RecordCodecBuilder.<Credit>create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(Credit::id),
            Codec.intRange(1, 10000).fieldOf("temperature").forGetter(Credit::temperature),
            Codec.intRange(1, SmelteryFuel.MAX_DURATION).fieldOf("ticks").forGetter(Credit::ticks)
        ).apply(instance, Credit::new)).listOf();
    }
    private final java.util.Map<Fuel, Integer> credits = new java.util.HashMap<>();

    void save(ValueOutput out) {
        out.putInt("legacy_lava", legacyLava);
        out.store("fuel_credits", Credit.CODEC, credits.entrySet().stream()
            .map(entry -> new Credit(entry.getKey().id(), entry.getKey().temperature(), entry.getValue())).toList());
        out.putInt("heat_remainder", heatRemainder);
        out.putString("selected_fuel", selectedFuel);
    }

    private void restoreOldHeat(int heat, int ticks) {
        if(ticks <= 0 || heat < 1300 || heat > 10000) return;
        String id = heat == 1300 ? LAVA : heat == 1800 ? "masterforge:molten_blazing_blood" : "legacy_" + heat;
        credits.put(new Fuel(id, heat), Math.min(TICKS_PER_BURN, ticks));
    }

    int legacyLava() { return legacyLava; }

    void loadReserve(ValueInput in) {
        int previousFuel = Math.clamp(in.getIntOr("fuel", 0), 0, 16);
        legacyLava = Math.clamp(in.getIntOr("legacy_lava", previousFuel * SmelteryEntity.LEGACY_MELT_COST), 0, 16 * SmelteryEntity.LEGACY_MELT_COST);
    }

    void load(ValueInput in) {
        heatRemainder = Math.clamp(in.getIntOr("heat_remainder", 0), 0, 999);
        selectedFuel = in.getStringOr("selected_fuel", "");
        credits.clear();
        in.read("fuel_credits", Credit.CODEC).ifPresentOrElse(saved -> {
            for(var credit : saved) credits.put(new Fuel(credit.id(), credit.temperature()), credit.ticks());
        }, () -> {
            restoreOldHeat(1300, in.getIntOr("burn_ticks", 0));
            restoreOldHeat(in.getIntOr("hot_temperature", 1800), in.getIntOr("hot_burn_ticks", 0));
            in.getIntArray("hot_credits").ifPresent(values -> {
                for(int i = 0; i + 1 < values.length; i += 2) restoreOldHeat(values[i], values[i+1]);
            });
        });
    }

    int work(Fuel fuel, int minimum) {
        if(fuel.temperature() < minimum || !acquireHeat(fuel)) return 0;
        int units = heatRemainder + Melting.workPerThousand(fuel.temperature());
        heatRemainder = units % 1000;
        credits.computeIfPresent(fuel, (key, ticks) -> ticks == 1 ? null : ticks - 1);
        return units / 1000;
    }

    private SearedTankEntity fuelTank(BlockPos pos) {
        if(owner.getLevel() == null || !owner.getLevel().isLoaded(pos)) return null;
        return owner.getLevel().getBlockEntity(pos) instanceof SearedTankEntity storage ? storage : null;
    }

    private java.util.NavigableMap<String, Fuel> fuels(boolean cycling) {
        var fuels = new TreeMap<String, Fuel>();
        if(legacyLava > 0 && owner.getLevel() != null) {
            var lava = SmelteryFuel.find(owner.getLevel().registryAccess(), net.minecraft.world.level.material.Fluids.LAVA);
            if(lava != null) fuels.put(LAVA, new Fuel(LAVA, lava.temperature()));
        }

        for(var pos : tanks) {
            var storage = fuelTank(pos);
            if(storage == null || storage.amount() == 0) continue;
            var definition = storage.fuel();
            if(definition == null || storage.amount() < definition.amount()) continue;
            String id = storage.fuelId();
            fuels.putIfAbsent(id, new Fuel(id, definition.temperature()));
        }
        for(var fuel : credits.keySet()) fuels.put(fuel.id(), fuel);
        if((cycling || fuels.isEmpty() || POWER.equals(selectedFuel)) && !fuels.containsKey(POWER)
                && PowerCell.power(owner.getLevel(), owner.getBlockPos(), 2400, true)) {
            fuels.put(POWER, new Fuel(POWER, Melting.LAVA_TEMPERATURE));
        }
        return fuels;
    }

    private Fuel chooseFuel(java.util.Map<String, Fuel> fuels) {
        Fuel selected = fuels.get(selectedFuel);
        if(selected != null) return selected;
        Fuel best = Fuel.NONE;
        for(var fuel : fuels.values()) if(fuel.temperature() > best.temperature()) best = fuel;
        return best;
    }

    record FuelChoices(Fuel current, Fuel next) {}

    FuelChoices fuelChoices() {
        var options = fuels(true);
        Fuel current = chooseFuel(options);
        if(options.size() < 2) return new FuelChoices(current, Fuel.NONE);
        var next = options.higherEntry(current.id());
        return new FuelChoices(current, (next == null ? options.firstEntry() : next).getValue());
    }

    void cycleFuel() {
        Fuel next = fuelChoices().next();
        if(next == Fuel.NONE) return;
        selectedFuel = next.id();
        owner.setChanged();
    }

    Fuel currentFuel() { return chooseFuel(fuels(false)); }

    private boolean acquireHeat(Fuel fuel) {
        if(credits.containsKey(fuel)) return true;
        if(POWER.equals(fuel.id())) {
            if(!PowerCell.power(owner.getLevel(), owner.getBlockPos(), 2400, false)) return false;
        } else if(LAVA.equals(fuel.id()) && legacyLava > 0) {
            var lava = SmelteryFuel.find(owner.getLevel().registryAccess(), net.minecraft.world.level.material.Fluids.LAVA);
            if(lava == null) return false;
            int usable = Math.min(legacyLava, lava.amount());
            legacyLava -= usable;
            credits.put(fuel, Math.max(1, (int)((long)usable * lava.duration() / lava.amount())));
            return true;
        } else {
            for(var pos : tanks) {
                var storage = fuelTank(pos);
                if(storage == null || storage.amount() == 0 || !fuel.id().equals(storage.fuelId())) continue;
                var definition = storage.fuel();
                if(definition != null && storage.burn(definition.amount())) {
                    credits.put(fuel, definition.duration());
                    return true;
                }
            }
            return false;
        }
        credits.put(fuel, TICKS_PER_BURN);
        return true;
    }

    int storedFuel(String id) {
        int amount = LAVA.equals(id) ? legacyLava : 0;
        for(var pos : tanks) {
            var storage = fuelTank(pos);
            if(storage != null && storage.amount() > 0 && storage.fuelId().equals(id)) amount += storage.amount();
        }
        return amount;
    }

    int lavaAmount() {
        int amount = legacyLava;
        for(BlockPos pos : tanks) {
            var storage = fuelTank(pos);
            if(storage != null) amount += storage.amount();
        }
        return amount;
    }

    int lavaCapacity() {
        return Math.max(1, tanks.size()) * SearedTankEntity.CAPACITY;
    }

    int burnTicks(Fuel fuel) { return credits.getOrDefault(fuel, 0); }
}
