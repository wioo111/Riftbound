package dev.riftstrata.world.wayfinding;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.SavedData;

/** Records only witnessed access points. A missing or unloaded chunk is never a negative observation. */
final class WayfindingDirectory extends SavedData {
    static final int PER_TARGET = 8;
    private static final int OVERALL = 96;
    private static final int MAX_RECHARTS = 4096;
    private static final int MAX_DEMOLITIONS = 4096;
    private static final long RANGE_SQUARED = 3072L * 3072;
    private record Entry(ResourceLocation target, BlockPos at, String evidence, boolean ruined, boolean demolished) {}
    private final Map<ResourceLocation, List<Entry>> entries = new LinkedHashMap<>();

    // Part of the original dimension directory; no extra saved data or ticking system.
    // Permanent evidence has its own hard cap and does not compete with route search history.
    private record RetiredAnchor(ResourceLocation target, long at) {}
    private final java.util.Set<RetiredAnchor> demolitions = new java.util.LinkedHashSet<>();

    private final Map<Integer,ItemStack> replacements = new LinkedHashMap<>();

    ItemStack replacement(int oldId) { return replacements.getOrDefault(oldId,ItemStack.EMPTY).copy(); }

    boolean canRememberRechart() { return replacements.size()<MAX_RECHARTS; }

    void rememberRechart(int oldId,ItemStack replacement) {
        if (oldId<0 || replacement.isEmpty() || !canRememberRechart()) return;
        if (replacements.putIfAbsent(oldId,replacement.copyWithCount(1))==null) setDirty();
    }

    static WayfindingDirectory get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(WayfindingDirectory::load, WayfindingDirectory::new,
                "riftstrata_wayfinding_directory");
    }

    @Nullable Wayfinding.Result closest(ServerLevel level, ResourceLocation target, BlockPos origin) {
        return closest(level,target,origin,origin,-1L);
    }

    @Nullable Wayfinding.Result closest(ServerLevel level, ResourceLocation target, BlockPos origin,
                                         BlockPos excludeCenter, long excludeSquared) {
        Entry best = null;
        long dist = RANGE_SQUARED + 1;
        for (var item : entries.getOrDefault(target, List.of())) {
            if (item.ruined() || !matchesTargetEvidence(target,item.evidence())
                    || demolished(target,item.at()) || !level.getWorldBorder().isWithinBounds(item.at())
                    || Wayfinding.horizontalDistance(item.at(),excludeCenter) <= excludeSquared) continue;
            long current = Wayfinding.horizontalDistance(origin,item.at());
            if (current < dist) { best = item; dist = current; }
        }
        return best == null ? null : new Wayfinding.Result(Wayfinding.Status.ENTRANCE,level.dimension(),best.at(),best.evidence());
    }

    // Legacy verified_village is preserved on disk for old offers and held maps, but
    // is not precise enough to issue a new Lost Village chart before a live recheck.
    static boolean matchesTargetEvidence(ResourceLocation target,String evidence) {
        return !"riftstrata".equals(target.getNamespace()) || !"lost_village".equals(target.getPath())
                || "verified_lost_village".equals(evidence);
    }

    boolean contains(ResourceLocation target, BlockPos at) {
        return demolished(target,at) || entries.getOrDefault(target,List.of()).stream().anyMatch(e -> e.at().equals(at));
    }

    boolean invalid(ResourceLocation target, BlockPos at) {
        return demolished(target,at) || entries.getOrDefault(target,List.of()).stream().anyMatch(e -> e.at().equals(at) && e.ruined());
    }

    boolean demolished(ResourceLocation target,BlockPos at) {
        return demolitions.contains(new RetiredAnchor(target,at.asLong()));
    }

    void note(ResourceLocation target, BlockPos at, String evidence, boolean ruined) {
        note(target,at,evidence,ruined,false);
    }

    void note(ResourceLocation target, BlockPos at, String evidence, boolean ruined, boolean demolished) {
        var records = entries.computeIfAbsent(target,key -> new ArrayList<>());
        var key = new RetiredAnchor(target,at.asLong());
        boolean changed = !ruined
                ? demolitions.remove(key)
                : demolished && demolitions.size() < MAX_DEMOLITIONS && demolitions.add(key);
        if (changed) setDirty();
        var next = new Entry(target,at.immutable(),evidence,ruined,demolitions.contains(key));
        if (records.contains(next)) return;
        records.removeIf(e -> e.at().equals(at));
        if (records.size() == PER_TARGET) records.remove(0);
        records.add(next);
        while (entries.values().stream().mapToInt(List::size).sum() > OVERALL) {
            var oldest = entries.entrySet().iterator().next();
            oldest.getValue().remove(0);
            if (oldest.getValue().isEmpty()) entries.remove(oldest.getKey());
        }
        setDirty();
    }

    List<BlockPos> near(ResourceLocation target, BlockPos pos) {
        return entries.getOrDefault(target,List.of()).stream().filter(e -> e.at().distSqr(pos) <= 100)
                .map(Entry::at).toList();
    }

    static WayfindingDirectory load(CompoundTag value) {
        var d = new WayfindingDirectory();
        ListTag list = value.getList("Entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), OVERALL); i++) {
            var row = list.getCompound(i);
            var target = ResourceLocation.tryParse(row.getString("Target"));
            if (target == null || WayfindingTargets.get(target) == null ||
                    !row.contains("Anchor",Tag.TAG_LONG)) continue;
            String evidence = row.getString("Evidence");
            if (!evidence.startsWith("verified_") || evidence.length() > 32) continue;
            d.note(target,BlockPos.of(row.getLong("Anchor")),evidence,row.getBoolean("Ruined"),row.getBoolean("Demolished"));
        }
        var retired = value.getList("Demolitions",Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(retired.size(), MAX_DEMOLITIONS); i++) {
            var row = retired.getCompound(i);
            var t = ResourceLocation.tryParse(row.getString("Target"));
            if (t != null && WayfindingTargets.get(t) != null && row.contains("Anchor",Tag.TAG_LONG)
                    && d.demolitions.size() < MAX_DEMOLITIONS)
                d.demolitions.add(new RetiredAnchor(t,row.getLong("Anchor")));
        }
        var replacements=value.getCompound("Recharts");
        for (var key:replacements.getAllKeys()) {
            if (!d.canRememberRechart()) break;
            try {
                int oldId=Integer.parseInt(key);
                var map=ItemStack.of(replacements.getCompound(key));
                if (VillageWayfinding.mapTarget(map)!=null && MapItem.getMapId(map)!=null)
                    d.rememberRechart(oldId,map);
            } catch (NumberFormatException ignored) {}
        }
        d.setDirty(false);
        return d;
    }

    @Override public CompoundTag save(CompoundTag value) {
        var retired = new ListTag();
        for (var key : demolitions) {
            var row = new CompoundTag();
            row.putString("Target",key.target().toString());
            row.putLong("Anchor",key.at());
            retired.add(row);
        }
        value.put("Demolitions",retired);
        var list = new ListTag();
        entries.values().forEach(rows -> rows.forEach(row -> {
            var data = new CompoundTag();
            data.putString("Target",row.target().toString());
            data.putLong("Anchor",row.at().asLong());
            data.putString("Evidence",row.evidence());
            data.putBoolean("Ruined",row.ruined());
            if (row.demolished()) data.putBoolean("Demolished",true);
            list.add(data);
        }));
        value.put("Entries",list);
        if (!replacements.isEmpty()) {
            var maps=new CompoundTag();
            replacements.forEach((id,stack)->maps.put(Integer.toString(id),stack.save(new CompoundTag())));
            value.put("Recharts",maps);
        }
        return value;
    }
}
