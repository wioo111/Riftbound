package dev.riftstrata.world.dungeon;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.structures.OceanMonumentStructure;
import dev.riftstrata.world.abyss.AbyssTrench;

/** Bounded horizontal veto for known candidate starts, not actual structure detection. */
final class PalaceOceanReservations {
    enum Decision { RESERVED, CLEAR, UNSUPPORTED }
    // Coordinates relative to candidate chunk min. Nominal Abyss half spans 15/14
    // around chunk local (8,8); add a one-block dry planning clearance at the seam.
    static final Footprint ABYSS = new Footprint(-8,24,-7,23);
    // Monument chunk-min -29 + rotated postProcess water applications [-5..62],
    // inclusive symmetric union [-34..34], plus one-block seam clearance.
    static final Footprint MONUMENT = new Footprint(-35,35,-35,35);
    record Footprint(int minX, int maxX, int minZ, int maxZ) {}
    @FunctionalInterface interface Candidates { ChunkPos at(long seed,int x,int z); }
    private static final ResourceLocation ABYSS_SET = new ResourceLocation("riftstrata","abyss_trench");
    private static final ResourceLocation MONUMENT_SET = new ResourceLocation("minecraft","ocean_monuments");

    private PalaceOceanReservations() {}

    static boolean blocksPalace(Structure.GenerationContext context, BoundingBox root,BlockPos origin,Rotation rotation) {
        var sets=context.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        var abyss=sets.get(ABYSS_SET);
        var monument=sets.get(MONUMENT_SET);
        var protectedArea=zone(root,origin,rotation);
        if(protectedArea==null)return true;
        return blocksKnown(context.seed(),protectedArea,abyss,ABYSS_SET,AbyssTrench.class,ABYSS,40,15,RandomSpreadType.LINEAR)
            || blocksKnown(context.seed(),protectedArea,monument,new ResourceLocation("minecraft","monument"),
                  OceanMonumentStructure.class,MONUMENT,32,5,RandomSpreadType.TRIANGULAR);
    }
    static boolean blocksKnown(long seed,Zone area,StructureSet set,ResourceLocation key,Class<? extends Structure> type,
                               Footprint f,int spacing,int separation,RandomSpreadType spread) {
        // Neither current known optional set nor candidate can generate under an absent key.
        if(set==null)return false;
        var p=knownPlacement(set,key,type).orElse(null);
        return p==null || p.spacing()!=spacing || p.separation()!=separation
            || p.spreadType()!=spread || assessCells(seed,area,p.spacing(),p::getPotentialStructureChunk,f)!=Decision.CLEAR;
    }
    static final int FRONT_A=5, FRONT_B=13, REAR=9, FRONT_NEAR=-1, FRONT_FAR=-2, REAR_NEAR=23, REAR_FAR=24;
    record Zone(BoundingBox root,BoundingBox frontA,BoundingBox frontB,BoundingBox rear) {
        java.util.List<BoundingBox> boxes(){return java.util.List.of(root,frontA,frontB,rear);}
    }
    static Zone zone(BoundingBox root,BlockPos origin,Rotation rotation){
        var expected=rect(origin,rotation,0,0,18,22);
        if(!supportedRoot(root)||root.minX()!=expected.minX()||root.maxX()!=expected.maxX()
           ||root.minZ()!=expected.minZ()||root.maxZ()!=expected.maxZ())return null;
        return new Zone(root,rect(origin,rotation,FRONT_A-1,FRONT_FAR,FRONT_A+1,FRONT_NEAR),
            rect(origin,rotation,FRONT_B-1,FRONT_FAR,FRONT_B+1,FRONT_NEAR),
            rect(origin,rotation,REAR-1,REAR_NEAR,REAR+1,REAR_FAR));
    }
    private static BoundingBox rect(BlockPos origin,Rotation rotation,int x0,int z0,int x1,int z1){
        var a=origin.offset(StructureTemplate.transform(new BlockPos(x0,0,z0),Mirror.NONE,rotation,BlockPos.ZERO));
        var b=origin.offset(StructureTemplate.transform(new BlockPos(x1,0,z1),Mirror.NONE,rotation,BlockPos.ZERO));
        return BoundingBox.fromCorners(a,b);
    }
    static Optional<RandomSpreadStructurePlacement> knownPlacement(StructureSet set, ResourceLocation key,
                                                                  Class<? extends Structure> type) {
        if(set==null || set.structures().size()!=1 || !(set.placement() instanceof RandomSpreadStructurePlacement p)
                || p.getClass()!=RandomSpreadStructurePlacement.class) return Optional.empty();
        var member=set.structures().get(0).structure();
        if(!member.is(ResourceKey.create(Registries.STRUCTURE,key)) || member.value().getClass()!=type)
            return Optional.empty();
        return Optional.of(p);
    }
    static Decision assess(long seed,BoundingBox box,RandomSpreadStructurePlacement p,Footprint reserve) {
        if(p==null || p.getClass()!=RandomSpreadStructurePlacement.class) return Decision.UNSUPPORTED;
        return assessCells(seed,box,p.spacing(),p::getPotentialStructureChunk,reserve);
    }
    static Decision assessCells(long seed,BoundingBox box,int spacing,Candidates generator,Footprint f) {
        return assessCells(seed,new Zone(box,box,box,box),spacing,generator,f);
    }
    static Decision assessCells(long seed,Zone zone,int spacing,Candidates generator,Footprint f) {
        if(spacing<1 || !supportedRoot(zone.root())) return Decision.UNSUPPORTED;
        var regions=zone.boxes();
        var box=BoundingBox.encapsulatingBoxes(regions).orElseThrow();
        long minChunkX=ceil16((long)box.minX()-f.maxX());
        long maxChunkX=Math.floorDiv((long)box.maxX()-f.minX(),16L);
        long minChunkZ=ceil16((long)box.minZ()-f.maxZ());
        long maxChunkZ=Math.floorDiv((long)box.maxZ()-f.minZ(),16L);
        if(minChunkX>maxChunkX || minChunkZ>maxChunkZ)return Decision.CLEAR;
        long minCellX=Math.floorDiv(minChunkX,spacing),maxCellX=Math.floorDiv(maxChunkX,spacing);
        long minCellZ=Math.floorDiv(minChunkZ,spacing),maxCellZ=Math.floorDiv(maxChunkZ,spacing);
        // With at most 27 palace blocks including lanes, 71 reserved and granularity 16, at most 7 cells/axis.
        if(maxCellX-minCellX>6 || maxCellZ-minCellZ>6)return Decision.UNSUPPORTED;
        for(long x=minCellX;x<=maxCellX;x++)for(long z=minCellZ;z<=maxCellZ;z++){
            int rx=Math.toIntExact(Math.max(minChunkX,x*spacing));
            int rz=Math.toIntExact(Math.max(minChunkZ,z*spacing));
            var q=generator.at(seed,rx,rz);
            // Ask the exact spread object once per distinct spacing cell. Do not test a whole world,
            // or apply candidate count filters that could miss a genuine other start.
                        long startX=16L*q.x,startZ=16L*q.z;
            for(var r:regions)
                if(startX+f.minX()<=r.maxX()&&startX+f.maxX()>=r.minX()
                    &&startZ+f.minZ()<=r.maxZ()&&startZ+f.maxZ()>=r.minZ())return Decision.RESERVED;
        }
        return Decision.CLEAR;
    }
    static boolean supportedRoot(BoundingBox b) {
        return b.getYSpan()==12 && ((b.getXSpan()==19 && b.getZSpan()==23)||(b.getXSpan()==23 && b.getZSpan()==19));
    }
    private static long ceil16(long n){return -Math.floorDiv(-n,16L);}
}
