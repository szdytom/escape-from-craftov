package dev.craftov;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

record CraftView(boolean base, boolean warehouse, int fuel, Input powder, Component brewingHint,
                 boolean canInstall, Component gunsmithHint, List<Entry> recipes, List<Job> jobs) {
    static final int MAX_BATCHES = 64;

    record Input(ItemStack icon, Component name, int perBatch, int backpack, int warehouse, boolean powder) {
        CompoundTag save(HolderLookup.Provider registries) {
            var tag = new CompoundTag();
            tag.put("icon", icon.save(registries));
            putText(tag, "name", name, registries);
            tag.putInt("each", perBatch);
            tag.putInt("backpack", backpack);
            tag.putInt("warehouse", warehouse);
            tag.putBoolean("powder", powder);
            return tag;
        }
    }

    record Entry(String id, Manufacturing.Station station, ItemStack icon, Component name, int perBatch,
                 int ticks, List<Input> inputs, boolean learned, boolean installed, boolean full, Component hint) {
        int powder(int batches, int fuel) {
            return station == Manufacturing.Station.BREWING ? CraftQueue.powderRequired(batches, fuel) : 0;
        }

        int max(CraftView view, boolean remote) {
            if (!learned || !installed || full) return 0;
            int max = 0;
            for (int batches = 1; batches <= MAX_BATCHES; batches++) {
                if (!quote(view, batches, remote).enough()) break;
                max = batches;
            }
            return max;
        }

        Quote quote(CraftView view, int batches, boolean remote) {
            var costs = new ArrayList<Cost>();
            int powder = powder(batches, view.fuel);
            Input availablePowder = view.powder;
            for (var input : inputs) {
                var cost = cost(input, input.perBatch * batches, remote);
                costs.add(cost);
                if (input.powder) availablePowder = new Input(input.icon, input.name, 0,
                        input.backpack - cost.backpack, input.warehouse - cost.warehouse, true);
            }
            if (powder > 0) costs.add(cost(availablePowder, powder, remote));
            return new Quote(costs, powder, costs.stream().noneMatch(cost -> cost.missing() > 0));
        }

        private static Cost cost(Input input, int need, boolean remote) {
            int own = Math.min(need, input.backpack);
            int fromWarehouse = remote ? Math.min(need - own, input.warehouse) : 0;
            return new Cost(need, own, fromWarehouse);
        }
    }

    record Quote(List<Cost> costs, int powder, boolean enough) {
        int[] remoteCounts() {
            return costs.stream().mapToInt(Cost::warehouse).toArray();
        }
    }

    record Cost(int required, int backpack, int warehouse) {
        int missing() { return required - backpack - warehouse; }
    }

    record Job(UUID id, Manufacturing.Station station, ItemStack icon, Component name, String owner,
               int count, int batches, int seconds, boolean running, boolean mine) {}

    Entry recipe(String id) {
        if (id == null) return null;
        for (var entry : recipes) if (entry.id.equals(id)) return entry;
        return null;
    }

    CompoundTag save(HolderLookup.Provider registries) {
        var view = new CompoundTag();
        view.putBoolean("base", base);
        view.putBoolean("warehouse", warehouse);
        view.putInt("fuel", fuel);
        view.put("powder", powder.save(registries));
        putText(view, "brewingHint", brewingHint, registries);
        view.putBoolean("canInstall", canInstall);
        putText(view, "gunsmithHint", gunsmithHint, registries);
        var recipesTag = new ListTag();
        for (var entry : recipes) {
            var tag = new CompoundTag();
            tag.putString("id", entry.id);
            tag.putString("station", entry.station.name());
            tag.put("icon", entry.icon.save(registries));
            putText(tag, "name", entry.name, registries);
            tag.putInt("each", entry.perBatch);
            tag.putInt("ticks", entry.ticks);
            tag.putBoolean("learned", entry.learned);
            tag.putBoolean("installed", entry.installed);
            tag.putBoolean("full", entry.full);
            putText(tag, "hint", entry.hint, registries);
            var inputs = new ListTag();
            for (var input : entry.inputs) inputs.add(input.save(registries));
            tag.put("inputs", inputs);
            recipesTag.add(tag);
        }
        view.put("recipes", recipesTag);
        var jobsTag = new ListTag();
        for (var job : jobs) {
            var tag = new CompoundTag();
            tag.putUUID("id", job.id);
            tag.putString("station", job.station.name());
            tag.put("icon", job.icon.save(registries));
            putText(tag, "name", job.name, registries);
            tag.putString("owner", job.owner);
            tag.putInt("count", job.count);
            tag.putInt("batches", job.batches);
            tag.putInt("seconds", job.seconds);
            tag.putBoolean("running", job.running);
            tag.putBoolean("mine", job.mine);
            jobsTag.add(tag);
        }
        view.put("jobs", jobsTag);
        return view;
    }

    static CraftView load(CompoundTag view, HolderLookup.Provider registries) {
        var recipes = new ArrayList<Entry>();
        for (Tag value : view.getList("recipes", Tag.TAG_COMPOUND)) {
            var tag = (CompoundTag) value;
            var inputs = new ArrayList<Input>();
            for (Tag input : tag.getList("inputs", Tag.TAG_COMPOUND)) inputs.add(loadInput((CompoundTag) input, registries));
            recipes.add(new Entry(tag.getString("id"), station(tag), icon(tag, registries), text(tag, "name", registries),
                    tag.getInt("each"), tag.getInt("ticks"), inputs, tag.getBoolean("learned"),
                    tag.getBoolean("installed"), tag.getBoolean("full"), text(tag, "hint", registries)));
        }
        var jobs = new ArrayList<Job>();
        for (Tag value : view.getList("jobs", Tag.TAG_COMPOUND)) {
            var tag = (CompoundTag) value;
            jobs.add(new Job(tag.getUUID("id"), station(tag), icon(tag, registries), text(tag, "name", registries),
                    tag.getString("owner"), tag.getInt("count"), tag.getInt("batches"), tag.getInt("seconds"),
                    tag.getBoolean("running"), tag.getBoolean("mine")));
        }
        return new CraftView(view.getBoolean("base"), view.getBoolean("warehouse"), view.getInt("fuel"),
                loadInput(view.getCompound("powder"), registries), text(view, "brewingHint", registries),
                view.getBoolean("canInstall"), text(view, "gunsmithHint", registries), recipes, jobs);
    }

    private static Input loadInput(CompoundTag tag, HolderLookup.Provider registries) {
        return new Input(icon(tag, registries), text(tag, "name", registries), tag.getInt("each"),
                tag.getInt("backpack"), tag.getInt("warehouse"), tag.getBoolean("powder"));
    }

    private static ItemStack icon(CompoundTag tag, HolderLookup.Provider registries) {
        return ItemStack.parse(registries, tag.get("icon")).orElseThrow();
    }

    private static Manufacturing.Station station(CompoundTag tag) {
        return Manufacturing.Station.valueOf(tag.getString("station"));
    }

    private static void putText(CompoundTag tag, String key, Component value, HolderLookup.Provider registries) {
        tag.putString(key, Component.Serializer.toJson(value, registries));
    }

    private static Component text(CompoundTag tag, String key, HolderLookup.Provider registries) {
        var text = Component.Serializer.fromJson(tag.getString(key), registries);
        return text == null ? Component.empty() : text;
    }
}
