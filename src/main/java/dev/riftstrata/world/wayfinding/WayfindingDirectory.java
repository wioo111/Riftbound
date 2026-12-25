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
import net.minecraft.world.level.ChunkPos;

/** Witnessed entrances and separately registered survey roots. An unloaded chunk is not a negative observation. */
final class WayfindingDirectory extends SavedData {
    static final int PER_TARGET = 8;
    private static final int OVERALL = 96;
    private static final int MAX_RECHARTS = 4096;
    private static final int MAX_DEMOLITIONS = 4096;
    private static final long RANGE_SQUARED = 3072L * 3072;
    private static final String LANDMARK_EVIDENCE = "verified_landmark_area";
    private record Entry(ResourceLocation target, BlockPos at, String evidence, boolean ruined, boolean demolished,
                         @Nullable Long landmarkRoot) {}
    private final Map<ResourceLocation, List<Entry>> entries = new LinkedHashMap<>();

    // Part of the original dimension directory; no extra saved data or ticking system.
    // Permanent evidence has its own hard cap and does not compete with route search history.
    private record RetiredAnchor(ResourceLocation target, long at) {}
    private final java.util.Set<RetiredAnchor> demolitions = new java.util.LinkedHashSet<>();

    private final Map<Integer,ItemStack> replacements = new LinkedHashMap<>();

    // Surveyed roots are separate from true entrances/demolitions; an equal
    // coordinate in a different route never inherits the other route's proof.
    private static final int MAX_SURVEYS=4096;
    private record SurveyKey(ResourceLocation target,long root){}
    private final Map<SurveyKey,Boolean> surveys=new LinkedHashMap<>();
    boolean hasSurvey(ResourceLocation target,long root){return surveys.containsKey(new SurveyKey(target,root));}
    boolean surveyUsable(ResourceLocation target,long root){
        if(!WayfindingTargets.isSurveyTarget(target))return false;
        var key=new SurveyKey(target,root);
        return surveys.containsKey(key)?!surveys.get(key):surveys.size()<MAX_SURVEYS;
    }
    boolean rememberSurvey(ResourceLocation target,long root){
        if(!surveyUsable(target,root))return false;
        if(surveys.putIfAbsent(new SurveyKey(target,root),false)==null)setDirty();
        return true;
    }
    void observeSurvey(ResourceLocation target,long root,boolean actual){
        var key=new SurveyKey(target,root);
        if(!actual && Boolean.FALSE.equals(surveys.get(key))){
            surveys.put(key,true);setDirty();
        }
    }
    private void readSurvey(ResourceLocation target,long root,boolean invalid){
        if(!WayfindingTargets.isSurveyTarget(target))return;
        var key=new SurveyKey(target,root);
        if(surveys.containsKey(key)||surveys.size()<MAX_SURVEYS)
            surveys.merge(key,invalid,(a,b)->a||b);
    }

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
        return closest(level,target,origin,origin,-1L,java.util.Set.of());
    }

    @Nullable Wayfinding.Result closest(ServerLevel level, ResourceLocation target, BlockPos origin,
                                         BlockPos excludeCenter,long excludeSquared,java.util.Set<BlockPos> skipped) {
        Entry best = null;
        long dist = RANGE_SQUARED + 1;
        for (var item : entries.getOrDefault(target, List.of())) {
            if (skipped.contains(item.at()) || item.landmarkRoot() != null || item.ruined() || !matchesTargetEvidence(target,item.evidence())
                    || demolished(target,item.at()) || !level.getWorldBorder().isWithinBounds(item.at())
                    || Wayfinding.horizontalDistance(item.at(),excludeCenter) <= excludeSquared) continue;
            long current = Wayfinding.horizontalDistance(origin,item.at());
            if (current < dist) { best = item; dist = current; }
        }
        return best == null ? null : new Wayfinding.Result(Wayfinding.Status.ENTRANCE,level.dimension(),best.at(),best.evidence());
    }

    /** Horizontal bearing only; never exposed by the entrance directory's closest() query. */
    @Nullable Wayfinding.Result closestLandmark(ServerLevel level, ResourceLocation target, BlockPos origin) {
        var spec=WayfindingTargets.get(target);
        if (!WayfindingTargets.telescopeLandmark(target) || spec == null
                || !spec.dimension().equals(level.dimension())) return null;
        // Only the remembered root itself may refute its presence; missing/unloaded is UNKNOWN.
        // Recheck at most the existing eight rows, and never request a chunk.
        var uncertain=new java.util.HashSet<Long>();
        for (var item : List.copyOf(entries.getOrDefault(target,List.of()))) {
            if (item.landmarkRoot()==null) continue;
            long root=item.landmarkRoot();
            var chunk=level.getChunkSource().getChunkNow(ChunkPos.getX(root),ChunkPos.getZ(root));
            if(chunk!=null){var seen=WayfindingTargets.observeLandmark(level,target,chunk);
                if(seen==null)uncertain.add(root);else observeLandmarkRoot(target,root,seen.at());}
        }
        Entry best = null;
        long distance = RANGE_SQUARED + 1;
        for (var item : entries.getOrDefault(target,List.of())) {
            if (item.landmarkRoot() == null || uncertain.contains(item.landmarkRoot()) || !LANDMARK_EVIDENCE.equals(item.evidence()) || item.ruined()
                    || item.demolished() || !level.getWorldBorder().isWithinBounds(item.at())) continue;
            long candidate = Wayfinding.horizontalDistance(origin,item.at());
            if (candidate < distance) { distance=candidate;best=item; }
        }
        return best == null ? null : new Wayfinding.Result(Wayfinding.Status.AREA,level.dimension(),best.at(),
                "generated_structure_area");
    }

    /** Only called from a genuine loaded root. Unloading or player block edits are not negative evidence. */
    void observeLandmarkRoot(ResourceLocation target,long root,@Nullable BlockPos center) {
        if (!WayfindingTargets.telescopeLandmark(target)) return;
        var rows=entries.get(target);
        if (rows != null && rows.removeIf(e -> e.landmarkRoot()!=null && e.landmarkRoot()==root
                && (center==null || !center.equals(e.at())))) {
            if (rows.isEmpty()) entries.remove(target);
            setDirty();
        }
        if (center==null) return;
        // Keep any pre-existing true entrance at the same location, rather than replacing it with an AREA.
        rows=entries.get(target);
        if (rows!=null && rows.stream().anyMatch(e -> e.landmarkRoot()==null && e.at().equals(center) && !e.ruined())) return;
        addEntry(new Entry(target,center.immutable(),LANDMARK_EVIDENCE,false,false,root));
    }

    // Legacy verified_village is preserved on disk for old offers and held maps, but
    // is not precise enough to issue a new Lost Village chart before a live recheck.
    static boolean matchesTargetEvidence(ResourceLocation target,String evidence) {
        return !LANDMARK_EVIDENCE.equals(evidence) && (!"riftstrata".equals(target.getNamespace()) || !"lost_village".equals(target.getPath())
                || "verified_lost_village".equals(evidence));
    }

    boolean contains(ResourceLocation target, BlockPos at) {
        return demolished(target,at) || entries.getOrDefault(target,List.of()).stream().anyMatch(e -> e.landmarkRoot()==null && e.at().equals(at));
    }

    boolean positiveEntrance(ResourceLocation target,BlockPos at){
        return !demolished(target,at)&&entries.getOrDefault(target,List.of()).stream().anyMatch(e ->
                e.landmarkRoot()==null&&!e.ruined()&&e.at().equals(at)&&matchesTargetEvidence(target,e.evidence()));
    }

    boolean invalid(ResourceLocation target, BlockPos at) {
        return demolished(target,at) || entries.getOrDefault(target,List.of()).stream().anyMatch(e -> e.landmarkRoot()==null && e.at().equals(at) && e.ruined());
    }

    boolean demolished(ResourceLocation target,BlockPos at) {
        return demolitions.contains(new RetiredAnchor(target,at.asLong()));
    }

    void note(ResourceLocation target, BlockPos at, String evidence, boolean ruined) {
        note(target,at,evidence,ruined,false);
    }

    void note(ResourceLocation target, BlockPos at, String evidence, boolean ruined, boolean demolished) {
        if (LANDMARK_EVIDENCE.equals(evidence)) return; // use observeLandmarkRoot() instead.
        var key = new RetiredAnchor(target,at.asLong());
        boolean changed = !ruined
                ? demolitions.remove(key)
                : demolished && demolitions.size() < MAX_DEMOLITIONS && demolitions.add(key);
        if (changed) setDirty();
        addEntry(new Entry(target,at.immutable(),evidence,ruined,demolitions.contains(key),null));
    }

    private void addEntry(Entry next) {
        var records=entries.computeIfAbsent(next.target(),key -> new ArrayList<>());
        if (records.contains(next)) return;
        records.removeIf(e -> e.at().equals(next.at()) && (next.landmarkRoot()==null || e.landmarkRoot()!=null));
        if (records.size() == PER_TARGET) {
            int candidate = -1;
            for (int i=0;i<records.size();i++) if (records.get(i).landmarkRoot()!=null) { candidate=i;break; }
            if (candidate<0 && next.landmarkRoot()!=null) return; // bearings never evict eight genuine entrances
            records.remove(candidate<0?0:candidate);
        }
        records.add(next);
        while (entries.values().stream().mapToInt(List::size).sum() > OVERALL) {
            // The shared cap stays 96. Prefer evicting a bearing; an actual entrance always outranks it.
            var iterator=entries.entrySet().iterator();
            boolean removed=false;
            while (iterator.hasNext() && !removed) {
                var row=iterator.next();
                for (int i=0;i<row.getValue().size();i++) if (row.getValue().get(i).landmarkRoot()!=null) {
                    row.getValue().remove(i);
                    if (row.getValue().isEmpty()) iterator.remove();
                    removed=true;break;
                }
            }
            if (!removed) {
                var oldest=entries.entrySet().iterator().next();
                oldest.getValue().remove(0);
                if (oldest.getValue().isEmpty()) entries.remove(oldest.getKey());
            }
        }
        setDirty();
    }

    List<BlockPos> near(ResourceLocation target, BlockPos pos) {
        return entries.getOrDefault(target,List.of()).stream().filter(e -> e.landmarkRoot()==null && e.at().distSqr(pos) <= 100)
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
            if (LANDMARK_EVIDENCE.equals(evidence)) {
                if (WayfindingTargets.telescopeLandmark(target) && row.contains("LandmarkRoot",Tag.TAG_LONG)
                        && !row.getBoolean("Ruined") && !row.getBoolean("Demolished"))
                    d.observeLandmarkRoot(target,row.getLong("LandmarkRoot"),BlockPos.of(row.getLong("Anchor")));
            } else {
                d.note(target,BlockPos.of(row.getLong("Anchor")),evidence,row.getBoolean("Ruined"),row.getBoolean("Demolished"));
            }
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
        var surveyed=value.getList("CorruptionSurveys",Tag.TAG_COMPOUND);
        for(int i=0;i<Math.min(surveyed.size(),MAX_SURVEYS);i++){
            var row=surveyed.getCompound(i);
            if(row.contains("Root",Tag.TAG_LONG))d.readSurvey(VillageWayfinding.CORRUPTION,row.getLong("Root"),row.getBoolean("Invalid"));
        }
        var legacy = new LinkedHashMap<>(d.surveys);
        var typed=value.getList("StructureSurveys",Tag.TAG_COMPOUND);
        Map<SurveyKey,Boolean> typedRead=new LinkedHashMap<>();
        for(int i=0;i<Math.min(typed.size(),MAX_SURVEYS);i++){
            var row=typed.getCompound(i);var target=ResourceLocation.tryParse(row.getString("Target"));
            if(WayfindingTargets.isSurveyTarget(target)&&row.contains("Root",Tag.TAG_LONG)){
                long root=row.getLong("Root");boolean invalid=row.getBoolean("Invalid");
                d.readSurvey(target,root,invalid);
                var key=new SurveyKey(target,root);
                if(typedRead.containsKey(key)||typedRead.size()<MAX_SURVEYS)
                    typedRead.merge(key,invalid,(a,b)->a||b);
            }
        }
        Map<SurveyKey,Boolean> purpleProjection=new LinkedHashMap<>();
        d.surveys.forEach((key,invalid)->{
            if(VillageWayfinding.CORRUPTION.equals(key.target()))purpleProjection.put(key,invalid);
        });
        // Save a genuine legacy or conflicting record migration once; clean
        // already-migrated saves remain read-only until ordinary evidence changes.
        d.setDirty(!d.surveys.equals(typedRead)||!legacy.equals(purpleProjection));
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
            if (row.landmarkRoot()!=null) data.putLong("LandmarkRoot",row.landmarkRoot());
            if (row.demolished()) data.putBoolean("Demolished",true);
            list.add(data);
        }));
        value.put("Entries",list);
        if (!replacements.isEmpty()) {
            var maps=new CompoundTag();
            replacements.forEach((id,stack)->maps.put(Integer.toString(id),stack.save(new CompoundTag())));
            value.put("Recharts",maps);
        }
        if(!surveys.isEmpty()){
            var surveyed=new ListTag();
            var typed=new ListTag();
            surveys.forEach((key,invalid)->{
                var row=new CompoundTag();row.putLong("Root",key.root());row.putBoolean("Invalid",invalid);
                if(VillageWayfinding.CORRUPTION.equals(key.target()))surveyed.add(row.copy());
                row.putString("Target",key.target().toString());typed.add(row);
            });
            value.put("CorruptionSurveys",surveyed);
            value.put("StructureSurveys",typed);
        }
        return value;
    }
}
