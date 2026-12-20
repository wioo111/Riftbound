package dev.riftstrata.world.dungeon;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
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
    private static final int FORMAT=1;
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

    private final Apron apron;
    MineCaveApronPiece(Apron apron) {
        super(TYPE.get(),0,apron.box());
        this.apron=apron;
    }

    private MineCaveApronPiece(StructurePieceSerializationContext context,CompoundTag tag) {
        super(TYPE.get(),tag);
        apron=tag.getInt("Format")==FORMAT && tag.contains("Threshold",Tag.TAG_LONG)
            ? new Apron(BlockPos.of(tag.getLong("Threshold")),Direction.byName(tag.getString("Across")),
                Direction.byName(tag.getString("Out"))) : null;
    }

    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context,CompoundTag tag) {
        if(apron==null || !apron.bounded()) return;
        tag.putInt("Format",FORMAT);
        tag.putLong("Threshold",apron.threshold().asLong());
        tag.putString("Across",apron.along().getName());
        tag.putString("Out",apron.out().getName());
    }

    @Override public void postProcess(WorldGenLevel level,StructureManager structures,ChunkGenerator generator,
                                      RandomSource random,BoundingBox writable,ChunkPos chunk,BlockPos start) {
        if(!(level instanceof WorldGenRegion region) || apron==null || !apron.bounded()) return;
        var expected=apron.box();
        var stored=getBoundingBox();
        if(expected.minX()!=stored.minX() || expected.minY()!=stored.minY() || expected.minZ()!=stored.minZ()
                || expected.maxX()!=stored.maxX() || expected.maxY()!=stored.maxY() || expected.maxZ()!=stored.maxZ()) return;
        if(!chunk.equals(new ChunkPos(apron.threshold())) || !chunk.equals(region.getCenter())) return;
        var supplied=region.getChunk(chunk.x,chunk.z,ChunkStatus.CARVERS,false);
        if(supplied==null || supplied.isUpgrading() || supplied.getStatus().isOrAfter(ChunkStatus.FULL)) return;
        var removal=new ArrayList<BlockPos>(12);
        for(int lane=0;lane<2;lane++) {
            for(int step=0;step<=3;step++) {
                var floor=apron.at(lane,step,-1);
                if(!writable.isInside(floor) || !writable.isInside(floor.above(2))) return;
                var bearing=region.getBlockState(floor);
                if(step==0 ? !bearing.is(Blocks.DEEPSLATE_BRICKS) : !CaveMineStructure.naturalSupport(bearing)) return;
                for(int u=0;u<2;u++) {
                    var p=apron.at(lane,step,u);
                    var current=region.getBlockState(p);
                    if(!current.getFluidState().isEmpty()) return;
                    if(current.isAir()) continue;
                    if(step==0 || !current.is(Blocks.DRIPSTONE_BLOCK)) return;
                    removal.add(p);
                }
            }
        }
        for(var p:List.copyOf(removal)) region.setBlock(p,Blocks.AIR.defaultBlockState(),2);
    }
}
