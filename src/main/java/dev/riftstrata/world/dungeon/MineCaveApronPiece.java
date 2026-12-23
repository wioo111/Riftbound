package dev.riftstrata.world.dungeon;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Late, chunk-local clearance for the preselected natural entrance of a newly generated mine. */
final class MineCaveApronPiece extends StructurePiece {
    private static final int FORMAT=1, SIDE_FORMAT=2;
    static final ResourceLocation SIDE_TEMPLATE = new ResourceLocation("riftstrata","ancient/expansion_mine_0");
    private static final ResourceLocation MINE = new ResourceLocation("riftstrata","expansion_mine");
    private static final DeferredRegister<StructurePieceType> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_PIECE,"riftstrata");
    private static final RegistryObject<StructurePieceType> TYPE =
        TYPES.register("mine_cave_apron",()->MineCaveApronPiece::new);
    static void register(IEventBus bus) { TYPES.register(bus); }

    record Apron(BlockPos threshold,Direction along,Direction out) {
        BlockPos at(int lane,int step,int up) {
            return threshold.relative(along,lane).relative(out,step).above(up);
        }
        BoundingBox box() {
            BlockPos a=at(0,0,-1),b=at(1,3,1);
            return new BoundingBox(Math.min(a.getX(),b.getX()),a.getY(),Math.min(a.getZ(),b.getZ()),
                Math.max(a.getX(),b.getX()),b.getY(),Math.max(a.getZ(),b.getZ()));
        }
        boolean bounded() {
            return along!=null && out!=null && along.getAxis().isHorizontal() && out.getAxis().isHorizontal()
                && along.getAxis()!=out.getAxis() && threshold.getY()>=-29 && threshold.getY()<=-11
                && new ChunkPos(at(0,0,0)).equals(new ChunkPos(at(1,3,0)));
        }
    }

    record Side(BlockPos root, Rotation rotation) {
        BlockPos local(int x,int y,int z) {
            return root.offset(StructureTemplate.transform(new BlockPos(x,y,z),Mirror.NONE,rotation,BlockPos.ZERO));
        }
        Apron apron() {
            return new Apron(local(18,1,14),rotation.rotate(Direction.SOUTH),rotation.rotate(Direction.EAST));
        }
        BoundingBox wallBox() {
            var a=local(18,0,14);
            var b=local(18,3,15);
            return new BoundingBox(Math.min(a.getX(),b.getX()),a.getY(),Math.min(a.getZ(),b.getZ()),
                Math.max(a.getX(),b.getX()),b.getY(),Math.max(a.getZ(),b.getZ()));
        }
        boolean bounded() {
            return apron().bounded() && new ChunkPos(local(17,1,14)).equals(new ChunkPos(local(18,1,14)))
                && new ChunkPos(local(17,1,15)).equals(new ChunkPos(local(18,1,14)));
        }
    }

    private final Apron apron;
    private final Side side;
    MineCaveApronPiece(Apron apron) {
        super(TYPE.get(),0,apron.box());
        this.apron=apron;
        this.side=null;
    }

    MineCaveApronPiece(Side side) {
        super(TYPE.get(),0,side.wallBox());
        this.apron=side.apron();
        this.side=side;
    }

    private static Side decodeSide(CompoundTag tag) {
        if(tag.getInt("Format")!=SIDE_FORMAT || !tag.contains("Root",Tag.TAG_LONG)
                || !SIDE_TEMPLATE.toString().equals(tag.getString("Template"))) return null;
        for(var r:Rotation.values()) if(r.name().equals(tag.getString("Rotation")))
            return new Side(BlockPos.of(tag.getLong("Root")),r);
        return null;
    }

    private MineCaveApronPiece(StructurePieceSerializationContext context,CompoundTag tag) {
        super(TYPE.get(),tag);
        side=decodeSide(tag);
        apron=side!=null ? side.apron() : tag.getInt("Format")==FORMAT && tag.contains("Threshold",Tag.TAG_LONG)
            ? new Apron(BlockPos.of(tag.getLong("Threshold")),Direction.byName(tag.getString("Across")),
                Direction.byName(tag.getString("Out"))) : null;
    }

    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context,CompoundTag tag) {
        if(apron==null || !apron.bounded()) return;
        if(side!=null) {
            tag.putInt("Format",SIDE_FORMAT);
            tag.putLong("Root",side.root().asLong());
            tag.putString("Rotation",side.rotation().name());
            tag.putString("Template",SIDE_TEMPLATE.toString());
            return;
        }
        tag.putInt("Format",FORMAT);
        tag.putLong("Threshold",apron.threshold().asLong());
        tag.putString("Across",apron.along().getName());
        tag.putString("Out",apron.out().getName());
    }

    @Override public void postProcess(WorldGenLevel level,StructureManager structures,ChunkGenerator generator,
                                      RandomSource random,BoundingBox writable,ChunkPos chunk,BlockPos start) {
        if(!(level instanceof WorldGenRegion region) || apron==null || !apron.bounded()) return;
        var expected=side==null ? apron.box() : side.wallBox();
        var stored=getBoundingBox();
        if(expected.minX()!=stored.minX() || expected.minY()!=stored.minY() || expected.minZ()!=stored.minZ()
                || expected.maxX()!=stored.maxX() || expected.maxY()!=stored.maxY() || expected.maxZ()!=stored.maxZ()) return;
        if(!chunk.equals(new ChunkPos(apron.threshold())) || !chunk.equals(region.getCenter())) return;
        var supplied=region.getChunk(chunk.x,chunk.z,ChunkStatus.CARVERS,false);
        if(supplied==null || supplied.isUpgrading() || supplied.getStatus().isOrAfter(ChunkStatus.FULL)) return;
        if(side!=null) {
            trySide(region,supplied,writable);
            return;
        }
        // Trim only complete dry pointed tips inside a single lane; a longer
        // formation stays entirely untouched. A one-block lane is traversable.
        if(supplied.getClass()!=ProtoChunk.class || supplied.isOldNoiseGeneration()) return;
        var removals=List.of(new ArrayList<BlockPos>(6),new ArrayList<BlockPos>(6));
        int heldLanes=0;
        for(int lane=0;lane<2;lane++) {
            boolean held=false;
            for(int step=0;step<=3;step++) {
                var floor=apron.at(lane,step,-1);
                if(!writable.isInside(floor) || !writable.isInside(floor.above(2))) return;
                var bearing=region.getBlockState(floor);
                if(step==0 ? !bearing.is(Blocks.DEEPSLATE_BRICKS) : !CaveMineStructure.naturalSupport(bearing)) return;
                for(int u=0;u<2;u++) {
                    var pos=apron.at(lane,step,u);
                    var current=region.getBlockState(pos);
                    if(!current.getFluidState().isEmpty()) return;
                    if(current.isAir()) continue;
                    if(step==0) return;
                    if(current.is(Blocks.DRIPSTONE_BLOCK)||safePointTip(region,pos,current,u)) {
                        removals.get(lane).add(pos);
                    } else if(current.is(Blocks.POINTED_DRIPSTONE)) {
                        held=true;
                    } else return;
                }
            }
            if(held) { heldLanes++; removals.get(lane).clear(); }
        }
        if(heldLanes==2) return;
        for(var lane:removals) for(var pos:lane) region.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
    }

    private void trySide(WorldGenRegion region,net.minecraft.world.level.chunk.ChunkAccess supplied,BoundingBox writable) {
        if(!side.bounded() || supplied.getClass()!=ProtoChunk.class || supplied.isOldNoiseGeneration()) return;
        var registry=region.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var mine=registry.get(MINE);
        if(mine==null) return;
        var refs=supplied.getAllReferences();
        var owners=refs.get(mine);
        if(refs.size()!=1 || owners==null || owners.size()!=1 || !owners.contains(new ChunkPos(side.root()).toLong())) return;
        if(supplied.getAllStarts().entrySet().stream().anyMatch(e -> e.getKey()!=mine && e.getValue().isValid())) return;
        var removable=new ArrayList<BlockPos>(4);
        for(int lane=0;lane<2;lane++) {
            int z=14+lane;
            var sill=side.local(18,0,z);
            var lintel=side.local(18,3,z);
            var insideFloor=side.local(17,0,z);
            if(!brick(region,sill) || !brick(region,lintel)) return;
            var footing=region.getBlockState(insideFloor);
            if(!footing.getFluidState().isEmpty() || !footing.isFaceSturdy(region,insideFloor,Direction.UP)) return;
            for(int y=1;y<=2;y++) {
                var wall=side.local(18,y,z);
                if(!writable.isInside(wall) || !brick(region,wall) || !dryAir(region,side.local(17,y,z))) return;
                removable.add(wall);
            }
            for(int step=1;step<=3;step++) {
                var floor=apron.at(lane,step,-1);
                if(!CaveMineStructure.naturalSupport(region.getBlockState(floor))
                        || !dryAir(region,floor.above()) || !dryAir(region,floor.above(2))) return;
            }
        }
        // Preflight all four owned wall cells and all dry route cells before the first write.
        // No changes to the lintel, sill, original routes, or any outside cell.
        for(var p:removable) region.setBlock(p,Blocks.AIR.defaultBlockState(),2);
    }

    private static boolean safePointTip(WorldGenRegion r,BlockPos p,
            net.minecraft.world.level.block.state.BlockState state,int up) {
        if(!state.is(Blocks.POINTED_DRIPSTONE)||!state.getFluidState().isEmpty()) return false;
        // Do not cut a formation which extends outside the checked two-block slab.
        return !r.getBlockState(up==0?p.below():p.above()).is(Blocks.POINTED_DRIPSTONE);
    }

    private static boolean brick(WorldGenRegion r,BlockPos p) {
        var s=r.getBlockState(p);
        return s.is(Blocks.DEEPSLATE_BRICKS) && s.getFluidState().isEmpty();
    }

    private static boolean dryAir(WorldGenRegion r,BlockPos p) {
        var s=r.getBlockState(p);
        return s.isAir() && s.getFluidState().isEmpty();
    }
}
