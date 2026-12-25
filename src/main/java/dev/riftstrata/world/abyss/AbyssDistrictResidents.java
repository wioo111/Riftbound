package dev.riftstrata.world.abyss;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.ForgeEventFactory;
import org.slf4j.Logger;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Finite, one-time native inhabitants of the five actual new authored sea districts.
 *  Called only after the supplied fresh native piece-local source and footing readback.
 *  Ordinary natural spawn rules, loot, the original legacy root resident and old chunks remain unchanged.
 */
final class AbyssDistrictResidents {
    private static final Logger LOG=LogUtils.getLogger();
    private static final int MAX_LOCAL_NATIVE_RECORDS=256;
    private static final String DEPTH="RiftstrataAbyssDistrictDepth";
    private enum Kind {
        STALKER("riftstrata:abyss_stalker"),HERMIT("riftstrata:wreck_hermit"),JELLY("riftstrata:lantern_jelly");
        final String id;
        Kind(String id){this.id=id;}
        Mob create(WorldGenRegion region){
            return switch(this){
                case STALKER -> AbyssEcology.ABYSS_STALKER.get().create(region.getLevel());
                case HERMIT -> AbyssEcology.WRECK_HERMIT.get().create(region.getLevel());
                case JELLY -> AbyssEcology.LANTERN_JELLY.get().create(region.getLevel());
            };
        }
    }
    private record Site(int index,Kind kind,BlockPos local){}
    private static Site site(int index,Kind kind,int x,int y,int z){return new Site(index,kind,new BlockPos(x,y,z));}
    private static final List<Site> ARCHIVE=List.of(site(0,Kind.STALKER,12,9,12),site(1,Kind.HERMIT,12,2,5),site(2,Kind.HERMIT,12,2,19));
    private static final List<Site> RELAY=List.of(site(0,Kind.STALKER,12,10,12),site(1,Kind.HERMIT,7,2,5),site(2,Kind.HERMIT,17,2,19));
    private static final List<Site> MARKET=List.of(site(0,Kind.HERMIT,12,2,19),site(1,Kind.JELLY,8,9,8),site(2,Kind.JELLY,16,9,16));
    private static final List<Site> FOUNDRY=List.of(site(0,Kind.HERMIT,7,2,5),site(1,Kind.HERMIT,12,2,16),site(2,Kind.HERMIT,19,2,17));
    private static final List<Site> OSSUARY=List.of(site(0,Kind.HERMIT,12,2,5),site(1,Kind.HERMIT,7,2,19),site(2,Kind.HERMIT,17,2,19));
    private static final int[][] CENTER_OPTIONS={{0,0},{-1,0},{0,-1},{0,1},{1,0},{-1,-1},{-1,1},{1,-1},{1,1}};
    private static final int[] REFUGE_XZ={-3,0,3},REFUGE_Y={-1,0,5};
    private static List<Site> sites(ResourceLocation name){
        if(!name.getNamespace().equals("riftstrata"))return List.of();
        return switch(name.getPath()){
            case "abyss/district/body_archive", "abyss/district/body_archive_full" -> ARCHIVE;
            case "abyss/district/body_relay", "abyss/district/body_relay_full" -> RELAY;
            case "abyss/district/body_market", "abyss/district/body_market_full" -> MARKET;
            case "abyss/district/body_foundry", "abyss/district/body_foundry_full" -> FOUNDRY;
            case "abyss/district/body_ossuary", "abyss/district/body_ossuary_full" -> OSSUARY;
            default -> List.of();
        };
    }

    /** Every alternative is exact independently source-proven water with a
     *  real native orbit option. Selection depends only on rotation and
     *  chunk phase, not native outcomes or terrain; keep the full Stalker
     *  physical body in one supplied tile. Hermit/Jelly bodies fit one cell.
     */
    private static BlockPos placed(BlockPos origin,Rotation rotation,Site site){
        if(site.kind!=Kind.STALKER)return origin.offset(StructureTemplate.transform(site.local,Mirror.NONE,rotation,BlockPos.ZERO));
        for(var offset:CENTER_OPTIONS){
            var p=origin.offset(StructureTemplate.transform(site.local.offset(offset[0],0,offset[1]),Mirror.NONE,rotation,BlockPos.ZERO));
            int x=p.getX()&15,z=p.getZ()&15;
            if(x>=1&&x<=14&&z>=1&&z<=14)return p;
        }
        throw new IllegalStateException("independently proven source center selection missing");
    }

    /** No ticket, world search, scheduler, or delayed entity injection. */
    static boolean populate(WorldGenRegion region,ProtoChunk supplied,ChunkPos root,ResourceLocation template,BlockPos origin,Rotation rotation){
        var sites=sites(template);
        if(sites.isEmpty())return true; // old pool and non-body pieces untouched
        boolean local=false;
        for(var site:sites)if(new ChunkPos(placed(origin,rotation,site)).equals(supplied.getPos()))local=true;
        if(!local)return true;
        if(!region.getLevel().dimension().equals(Level.OVERWORLD)||supplied instanceof ImposterProtoChunk
                ||supplied.isUpgrading()||supplied.isOldNoiseGeneration()||supplied.getStatus()!=ChunkStatus.CARVERS
                ||!region.getCenter().equals(supplied.getPos())
                ||!supplied.getAllReferences().entrySet().stream().anyMatch(e->e.getKey() instanceof AbyssTrench&&e.getValue().contains(root.toLong())))
            return hold(root,template,-1,"fresh native local identity");
        // Preserve native opt-outs. A normal fresh city has these finite authored
        // residents; peaceful or doMobSpawning=false generates no hostile actors.
        if(region.getLevel().getDifficulty()==Difficulty.PEACEFUL||!region.getLevel().getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING))return true;
        for(var site:sites){
            var p=placed(origin,rotation,site);
            if(new ChunkPos(p).equals(supplied.getPos())&&!birth(region,supplied,root,template,site,p))return false;
        }
        return true;
    }

    /** One finite large-wreck shark; this table is independently checked against the actual hull NBT.
     * The first source-backed center owning a full 1.52-wide AABB is fixed by rotation/chunk phase.
     * Never search terrain, add a natural spawn loop, or affect compact/old wrecks. */
    private static final int[][] WRECK_CENTERS={{59,9,16},{61,9,13},{56,9,15},{59,9,14}};
    private static final ResourceLocation WRECK_ASSET=new ResourceLocation("riftstrata","abyss/large_wreck_hull"),WRECK_STRUCTURE=new ResourceLocation("riftstrata","abyss/large_wreck");
    static boolean populateWreck(WorldGenRegion region,ProtoChunk supplied,ChunkPos root,ResourceLocation asset,BlockPos origin,Rotation rotation){
        if(!WRECK_ASSET.equals(asset))return hold(root,asset,0,"wrong exact wreck asset");
        BlockPos p=null;
        for(int[] q:WRECK_CENTERS){var w=origin.offset(StructureTemplate.transform(new BlockPos(q[0],q[1],q[2]),Mirror.NONE,rotation,BlockPos.ZERO));int x=w.getX()&15,z=w.getZ()&15;if(x>=1&&x<=14&&z>=1&&z<=14){p=w;break;}}
        if(p==null)return hold(root,asset,0,"no supplied full-body phase");
        if(!new ChunkPos(p).equals(supplied.getPos()))return true;
        if(!region.getLevel().dimension().equals(Level.OVERWORLD)||supplied.getClass()!=ProtoChunk.class||supplied.isUpgrading()||supplied.isOldNoiseGeneration()||supplied.getStatus()!=ChunkStatus.CARVERS||!region.getCenter().equals(supplied.getPos())||!region.hasChunk(root.x,root.z))return hold(root,asset,0,"fresh exact wreck tile");
        var registry=region.registryAccess().registryOrThrow(Registries.STRUCTURE);var structure=registry.get(WRECK_STRUCTURE);if(structure==null)return hold(root,asset,0,"actual wreck registry missing");
        var refs=supplied.getReferencesForStructure(structure);if(!refs.contains(root.toLong())&&!supplied.getPos().equals(root))return hold(root,asset,0,"no owned wreck native reference");
        var rootChunk=region.getChunk(root.x,root.z,ChunkStatus.STRUCTURE_STARTS,false);if(rootChunk==null)return hold(root,asset,0,"actual wreck root unavailable");
        var start=rootChunk.getStartForStructure(structure);if(start==null||!start.isValid()||!start.getChunkPos().equals(root)||start.getPieces().size()!=1||!(start.getPieces().get(0) instanceof MarineAdaptivePiece piece)||!piece.validMarine()||!piece.role().name().equals("WRECK")||!piece.asset().equals(asset)||!piece.getPosition().equals(origin)||piece.getRotation()!=rotation)return hold(root,asset,0,"wrong native wreck source piece");
        if(region.getLevel().getDifficulty()==Difficulty.PEACEFUL||!region.getLevel().getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING))return true;
        return birth(region,supplied,root,asset,site(0,Kind.STALKER,59,9,16),p);
    }

    private static UUID uuid(WorldGenRegion region,ChunkPos root,ResourceLocation template,int index){
        String key="riftstrata:abyss/district:"+region.getLevel().getSeed()+":"+root.x+":"+root.z+":"+template+":"+index;
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }
    private static boolean center(Mob mob,BlockPos p){
        return mob.getX()==p.getX()+.5&&mob.getY()==p.getY()&&mob.getZ()==p.getZ()+.5;
    }
    private static boolean row(CompoundTag tag,UUID uuid,Kind kind,BlockPos p,int depth){
        if(!tag.hasUUID("UUID")||!tag.getUUID("UUID").equals(uuid)||!tag.getString("id").equals(kind.id)
                ||!tag.getBoolean("PersistenceRequired")||!tag.contains("Pos",9)||!tag.getList("Passengers",10).isEmpty()
                ||!tag.contains("Health",99)||!Float.isFinite(tag.getFloat("Health"))||tag.getFloat("Health")<=0
                ||!tag.contains("DeathTime",99)||tag.getShort("DeathTime")!=0)return false;
        var pos=tag.getList("Pos",6);
        if(pos.size()!=3||pos.getDouble(0)!=p.getX()+.5||pos.getDouble(1)!=p.getY()||pos.getDouble(2)!=p.getZ()+.5)return false;
        return kind==Kind.JELLY&&depth>30?tag.contains(DEPTH,3)&&tag.getInt(DEPTH)==depth:!tag.contains(DEPTH);
    }

    private static boolean wet(ProtoChunk c,BlockPos p,Set<BlockPos> blockEntities){
        if(!new ChunkPos(p).equals(c.getPos())||p.getY()<c.getMinBuildHeight()||p.getY()>=c.getMaxBuildHeight())return false;
        var s=c.getBlockState(p);
        return s.is(Blocks.WATER)&&s.getFluidState().isSource()&&!s.hasBlockEntity()&&!blockEntities.contains(p)
            &&s.getCollisionShape(EmptyBlockGetter.INSTANCE,p).isEmpty();
    }
    private static boolean habitat(WorldGenRegion region,ProtoChunk c,Site site,BlockPos p,Mob mob,int depth){
        var be=c.getBlockEntitiesPos();
        if(!wet(c,p,be)||!wet(c,p.above(),be)||depth<6)return false;
        if(site.kind==Kind.HERMIT){
            if(p.getY()<=c.getMinBuildHeight())return false;
            var q=p.below();var foot=c.getBlockState(q);
            if(be.contains(q)||foot.hasBlockEntity()||!foot.getFluidState().isEmpty()||foot.is(Blocks.MAGMA_BLOCK)
                    ||!foot.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,q))return false;
        }else if(site.kind==Kind.JELLY){
            if(!wet(c,p.below(),be))return false;
        }else {
            if(depth<18)return false; // deeper authored residents are legitimate; ordinary natural <=39 unchanged
            for(int x:REFUGE_XZ)for(int y:REFUGE_Y)for(int z:REFUGE_XZ){
                var q=p.offset(x,y,z);
                // The exact authored neighboring rows are independently checked
                // in the source and full physical contract; do not read their
                // live state before those owners have run their initial writer.
                if(new ChunkPos(q).equals(c.getPos())&&!wet(c,q,be))return false;
            }
        }
        AABB box=mob.getBoundingBox();
        for(var q:BlockPos.betweenClosed(BlockPos.containing(box.minX+1e-6,box.minY+1e-6,box.minZ+1e-6),
                BlockPos.containing(box.maxX-1e-6,box.maxY-1e-6,box.maxZ-1e-6)))if(!wet(c,q,be))return false;
        // Actual native collision query is confined to the bounded supplied
        // region; WorldGenRegion has no live server getChunk path. Check its
        // provided chunk footprint first, including native collision margin.
        for(int x=(int)Math.floor(box.minX-1)>>4;x<=(int)Math.floor(box.maxX+1)>>4;x++)
            for(int z=(int)Math.floor(box.minZ-1)>>4;z<=(int)Math.floor(box.maxZ+1)>>4;z++)
                if(!region.hasChunk(x,z))return false;
        return region.getWorldBorder().isWithinBounds(box)&&region.noCollision(mob,box);
    }
    private static boolean birth(WorldGenRegion region,ProtoChunk c,ChunkPos root,ResourceLocation template,Site site,BlockPos p){
        UUID id=uuid(region,root,template,site.index);
        int depth=region.getSeaLevel()-p.getY();
        var stored=c.getEntities();
        if(stored.size()>MAX_LOCAL_NATIVE_RECORDS)return hold(root,template,site.index,"local native actor cap");
        var existing=stored.stream().filter(r->r.hasUUID("UUID")&&r.getUUID("UUID").equals(id)).toList();
        if(!existing.isEmpty())return existing.size()==1&&row(existing.get(0),id,site.kind,p,depth)
                ||hold(root,template,site.index,"existing source UUID mismatch");
        if(stored.size()==MAX_LOCAL_NATIVE_RECORDS)return hold(root,template,site.index,"local native actor cap");
        Mob mob=site.kind.create(region);
        if(mob==null)return hold(root,template,site.index,"native create");
        mob.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
        mob.setUUID(id);
        mob.setPersistenceRequired();
        if(mob instanceof LanternJelly jelly)jelly.markDistrictDepth(depth);
        if(!habitat(region,c,site,p,mob,depth))return hold(root,template,site.index,"native water/footing/collision");
        ForgeEventFactory.onFinalizeSpawn(mob,region,region.getCurrentDifficultyAt(p),MobSpawnType.STRUCTURE,null,null);
        if(mob.isSpawnCancelled()||!mob.getUUID().equals(id)||!center(mob,p)||!mob.isPersistenceRequired()
                ||mob.isPassenger()||mob.isVehicle()||!mob.isAlive()||mob.getHealth()!=mob.getMaxHealth()
                ||!BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString().equals(site.kind.id)
                ||!habitat(region,c,site,p,mob,depth))
            return hold(root,template,site.index,"native finalize");
        // Direct WorldGenRegion addition serializes to this supplied ProtoChunk.
        // Record identity snapshot first. Do not remove a pre-existing UUID or
        // a record introduced outside this exact synchronous operation.
        Set<CompoundTag> before=Collections.newSetFromMap(new IdentityHashMap<>());
        before.addAll(stored);
        boolean accepted=false;
        try{
            accepted=region.addFreshEntity(mob);
            List<CompoundTag> added=new ArrayList<>();
            Set<CompoundTag> after=Collections.newSetFromMap(new IdentityHashMap<>());
            for(var tag:stored){after.add(tag);if(!before.contains(tag))added.add(tag);}
            if(accepted&&stored.size()==before.size()+1&&added.size()==1&&row(added.get(0),id,site.kind,p,depth)
                    &&after.containsAll(before)){
                LOG.info("RIFTSTRATA_ABYSS_RESIDENT root={} template={} site={} type={} uuid={} pos={}",root,template,site.index,site.kind.id,id,p);
                return true;
            }
        }catch(RuntimeException failed){
            LOG.warn("RIFTSTRATA_ABYSS_RESIDENT native serialize HOLD root={} template={} site={}",root,template,site.index,failed);
        }
        // A hook may have introduced an unrelated record, even as the sole new
        // row. Only this deterministic UUID is ours; preserve all other records.
        stored.removeIf(tag->!before.contains(tag)&&tag.hasUUID("UUID")&&tag.getUUID("UUID").equals(id));
        return hold(root,template,site.index,accepted?"native serialization readback":"native add rejected");
    }
    private static boolean hold(ChunkPos root,ResourceLocation template,int site,String reason){
        LOG.warn("RIFTSTRATA_ABYSS_RESIDENT_HOLD root={} template={} site={} reason={}",root,template,site,reason);
        return false;
    }
}
