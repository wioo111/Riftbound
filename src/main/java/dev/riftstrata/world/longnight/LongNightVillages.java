package dev.riftstrata.world.longnight;

import java.util.List;
import dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure;
import dev.riftstrata.world.reshape.AdaptiveSurfacePiece;
import dev.riftstrata.world.lostvillage.LostVillageProductionStructure;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** The three authored village pieces. All runtime reads use already-loaded full chunks. */
public final class LongNightVillages {
    public static final ResourceLocation DECLINING = id("declining_village");
    public static final ResourceLocation LOST = id("lost_village");
    public static final ResourceLocation CURSED = id("cursed_village");
    public static final BlockPos ENTRY = new BlockPos(0,1,1);
    public static final BlockPos WEST_PIER=new BlockPos(1,6,3);
    public static final BlockPos EAST_PIER=new BlockPos(32,6,3);
    public static final BlockPos SIGN = new BlockPos(2,6,4);
    public static final BlockPos LECTERN = new BlockPos(22,6,14);
    public static final BlockPos FRAME = new BlockPos(18,7,15);
    public static final BlockPos CARTOGRAPHER_CACHE = new BlockPos(19,6,12);
    public static final BlockPos GRAVE_GATE = new BlockPos(7,2,17);
    private static final List<ResourceLocation> TYPES = List.of(DECLINING,LOST,CURSED);
    private static final List<ResourceLocation> LOST_ONLY = List.of(LOST);

    private LongNightVillages() {}
    private static ResourceLocation id(String name) {
        return new ResourceLocation("riftstrata","long_night/"+name);
    }

    public static boolean isLongNightVillage(ServerLevel level,BlockPos pos) {
        return siteAt(level,pos).isPresent();
    }
    public static boolean isLostVillage(ServerLevel level,BlockPos pos) {
        return siteAt(level,pos).map(site -> site.id().equals(LOST)).orElse(false);
    }
    public static boolean isCursedVillage(ServerLevel level,BlockPos pos) {
        return siteAt(level,pos).map(site -> site.id().equals(CURSED)).orElse(false);
    }

    public record Site(ResourceLocation id,Rotation rotation,BoundingBox bounds,
                       java.util.function.UnaryOperator<BlockPos> world,java.util.function.Predicate<BlockPos> witnessed,
                       boolean fullVillage,@javax.annotation.Nullable PoolElementStructurePiece piece) {
        public Site(ResourceLocation id,PoolElementStructurePiece piece){
            this(id,piece.getRotation(),piece.getBoundingBox(),
                    local->piece.getPosition().offset(StructureTemplate.transform(local,Mirror.NONE,piece.getRotation(),BlockPos.ZERO)),
                    at->true,false,piece);
        }
        public BlockPos anchor(BlockPos original){
            var at=fullVillage?LostVillageSourceMarkers.current(original):original;
            if(at==null)throw new IllegalArgumentException("Unregistered lost-village marker: "+original);
            return world.apply(at);
        }
        boolean matches(BlockPos original,BlockPos at){
            if(fullVillage&&LostVillageSourceMarkers.current(original)==null)return false;
            return at.equals(anchor(original))&&witnessed.test(at);
        }
        /** Spawn attempts, local caps and the one-shot encounter share this actual physical source check. */
        public boolean intactForge(ServerLevel level){
            if(!LOST.equals(id))return false;
            var anvil=anchor(LostVillageSourceMarkers.ANVIL);var bell=anchor(LostVillageSourceMarkers.BELL);
            var ac=level.getChunkSource().getChunkNow(anvil.getX()>>4,anvil.getZ()>>4);
            var bc=level.getChunkSource().getChunkNow(bell.getX()>>4,bell.getZ()>>4);
            if(ac==null||bc==null||!ac.getBlockState(anvil).is(BlockTags.ANVIL)||!bc.getBlockState(bell).is(Blocks.BELL)
                    ||!witnessed.test(anvil)||!witnessed.test(bell))return false;
            if(!fullVillage)return ac.getBlockState(anvil.below()).is(Blocks.MOSSY_COBBLESTONE)
                    &&bc.getBlockState(bell.below()).is(Blocks.MOSSY_COBBLESTONE);
            var source=bc.getBlockState(bell);
            return ac.getBlockState(anvil.below()).is(Blocks.STONE)
                    &&bc.getBlockState(bell.above()).is(Blocks.SPRUCE_LOG)
                    &&source.getValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT)
                            ==net.minecraft.world.level.block.state.properties.BellAttachType.CEILING;
        }
    }
    public static Optional<Site> siteAt(ServerLevel level,BlockPos pos) {
        return siteAt(level,pos,TYPES);
    }
    public static Optional<Site> lostSiteAt(ServerLevel level,BlockPos pos) {
        return siteAt(level,pos,LOST_ONLY);
    }
    private static Optional<Site> siteAt(ServerLevel level,BlockPos pos,List<ResourceLocation> types) {
        if (level.dimension()!=Level.OVERWORLD || level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) return Optional.empty();
        var source=level.getChunkSource();
        var chunk=source.getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if (chunk==null) return Optional.empty();
        var registry=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (var id:types) {
            var structure=registry.get(id);
            if (structure==null) continue;
            if(LOST.equals(id)&&structure instanceof LostVillageProductionStructure){
                var v=LostVillageProductionStructure.loadedInstance(level,chunk).orElse(null);
                if(v!=null){
                    var bounds=v.worldBox(0,0,0,144,64,144);
                    if(bounds.isInside(pos))return Optional.of(new Site(LOST,v.rotation(),bounds,v::world,p->{
                        if(!bounds.isInside(p))return false;
                        var c=source.getChunkNow(p.getX()>>4,p.getZ()>>4);
                        return c!=null&&LostVillageProductionStructure.loadedInstance(level,c).filter(v::equals).isPresent();
                    },true,null));
                }
            }
            var direct=pieceAt(level,chunk,structure,chunk.getStartForStructure(structure),pos,chunk.getPos().toLong());
            if (direct!=null) return Optional.of(new Site(id,direct));
            var refs=chunk.getReferencesForStructure(structure);
            if (refs.size()>8) continue;
            for (var it=refs.iterator();it.hasNext();) {
                long ref=it.nextLong();
                if (ref==chunk.getPos().toLong()) continue;
                var startChunk=source.getChunkNow(ChunkPos.getX(ref),ChunkPos.getZ(ref));
                if (startChunk==null) continue;
                var part=pieceAt(level,chunk,structure,startChunk.getStartForStructure(structure),pos,ref);
                if (part!=null) return Optional.of(new Site(id,part));
            }
        }
        return Optional.empty();
    }
    public static boolean authoredMarker(ServerLevel level,BlockPos pos,BlockPos local) {
        return siteAt(level,pos).map(site -> site.matches(local,pos)).orElse(false);
    }
    /** F's key may open this optional native gate, with no effect on arbitrary iron doors. */
    public static boolean openMarkedGraveGate(ServerPlayer player,BlockPos clicked) {
        if (!(player.level() instanceof ServerLevel level) || !player.isAlive() || player.isSpectator()
                || player.distanceToSqr(Vec3.atCenterOf(clicked))>25.0) return false;
        var match=siteAt(level,clicked);
        if (match.isEmpty()) return false;
        var site=match.get();
        var lower=site.anchor(GRAVE_GATE);
        if (!clicked.equals(lower) && !clicked.equals(lower.above())) return false;
        var chunk=level.getChunkSource().getChunkNow(lower.getX()>>4,lower.getZ()>>4);
        if (chunk==null || !chunk.getBlockState(lower.below()).is(Blocks.CHISELED_STONE_BRICKS)) return false;
        var bottom=chunk.getBlockState(lower);
        var top=chunk.getBlockState(lower.above());
        var facing=site.rotation().rotate(Direction.WEST);
        if (!bottom.is(Blocks.IRON_DOOR) || !top.is(Blocks.IRON_DOOR)
                || bottom.getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER || top.getValue(DoorBlock.HALF)!=DoubleBlockHalf.UPPER
                || bottom.getValue(DoorBlock.FACING)!=facing || top.getValue(DoorBlock.FACING)!=facing
                || bottom.getValue(DoorBlock.OPEN) || top.getValue(DoorBlock.OPEN)
                || bottom.getValue(DoorBlock.POWERED) || top.getValue(DoorBlock.POWERED)) return false;
        ((DoorBlock)bottom.getBlock()).setOpen(player,level,bottom,lower,true);
        return true;
    }
    private static PoolElementStructurePiece pieceAt(ServerLevel level,net.minecraft.world.level.chunk.LevelChunk local,Structure structure,
             net.minecraft.world.level.levelgen.structure.StructureStart start,BlockPos pos,long ref) {
        if (start==null || !start.isValid() || start.getStructure()!=structure || start.getChunkPos().toLong()!=ref
                || start.getPieces().size()!=1 || !(start.getPieces().get(0) instanceof PoolElementStructurePiece part)) return null;
        if(part instanceof AdaptiveSurfacePiece adaptive){
            boolean original=structure instanceof AdaptiveStockSurfaceStructure stock
                    &&List.of("declining_village","lost_village","cursed_village").contains(stock.nativeFamily())
                    &&AdaptiveStockSurfaceStructure.completeStart(start).orElse(null)==adaptive;
            // A save may contain the exact former adaptive child even after this same registry ID switches writer.
            boolean savedLost=structure instanceof LostVillageProductionStructure&&adaptive.validSurface()
                    &&start.getChunkPos().equals(adaptive.rootChunk())&&adaptive.nativeFamily().equals("lost_village")
                    &&LOST.toString().equals(adaptive.structureId())&&LOST.toString().equals(adaptive.templateId());
            if(!(original||savedLost)||!adaptive.authoredBox().isInside(pos)||!adaptive.loadedWitness(level,local))return null;
            return adaptive;
        }
        return part.getBoundingBox().isInside(pos)?part:null;
    }
}
