package dev.riftstrata.world.reshape;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.resources.RegistryOps;
import net.minecraft.nbt.*;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pools.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Original Far Rift native source/pool selection, with finite suspended
 * foundation and real owned return deck. Do not search for favorable islands. */
public final class AdaptiveFloatingSites {
    private AdaptiveFloatingSites(){}
    public static AdaptiveStockSurfaceStructure.Plan plan(Structure.GenerationContext c,Optional<Structure.GenerationStub> selected,String structureId,ChunkGeneratorStructureState confined){
        try{
            if(selected.isEmpty())return AdaptiveStockSurfaceStructure.Plan.unknown();var stub=selected.get();var anchor=stub.position();
            if(!c.validBiome().test(c.biomeSource().getNoiseBiome(QuartPos.fromBlock(anchor.getX()),QuartPos.fromBlock(anchor.getY()),QuartPos.fromBlock(anchor.getZ()),c.randomState().sampler())))return AdaptiveStockSurfaceStructure.Plan.absent();
            var pieces=stub.getPiecesBuilder().build().pieces();if(pieces.size()!=1||!(pieces.get(0) instanceof PoolElementStructurePiece root)||!root.getJunctions().isEmpty()
                    ||!(root.getElement() instanceof SinglePoolElement single)||single.getProjection()!=StructureTemplatePool.Projection.RIGID)return AdaptiveStockSurfaceStructure.Plan.unknown();
            var data=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE,c.registryAccess()),single).result();
            if(data.isEmpty()||!(data.get() instanceof CompoundTag row)||!row.getString("processors").equals("minecraft:empty")||!row.getString("projection").equals("rigid"))return AdaptiveStockSurfaceStructure.Plan.unknown();
            var family=AdaptiveSurfacePiece.Family.floatingAsset(structureId,row.getString("location")).orElse(null);
            if(family==null)return AdaptiveStockSurfaceStructure.Plan.unknown();
            int low=c.heightAccessor().getMinBuildHeight()+12,high=c.heightAccessor().getMaxBuildHeight()-family.size.getY()-4;
            if(low>high)return AdaptiveStockSurfaceStructure.Plan.unknown();
            int original=root.getPosition().getY(),intent=original<low?Math.max(low,64):original;
            int y=Math.max(low,Math.min(high,intent));if(y!=original)root.move(0,y-original,0);
            var approaches=new ArrayList<SurfaceRoute>();
            for(var p:family.ports()){
                var at=root.getPosition().offset(StructureTemplate.transform(p.local(),Mirror.NONE,root.getRotation(),BlockPos.ZERO));
                approaches.add(SurfaceRoute.adaptFloating(c,at,root.getRotation().rotate(p.direction())));
            }
            var body=new AdaptiveSurfacePiece(c.structureTemplateManager(),root,c.chunkPos(),family,approaches);
            var b=body.getBoundingBox();
            // Preserve the original actual return arrival island and its
            // native safety corridor, including our new exterior footprint.
            if(b.maxX()>=-24&&b.minX()<=24&&b.maxZ()>=-24&&b.minZ()<=24)return AdaptiveStockSurfaceStructure.Plan.absent();
            var plan=AdaptiveStockSurfaceStructure.Plan.complete(c,anchor,body);
            var order=List.of("riftstrata:far_rift_relay","riftstrata:far_rift_suspended_village","riftstrata:far_rift_collapsed_palace","riftstrata:far_rift_starlit_observatory","riftstrata:far_rift_whale_skeleton","riftstrata:far_rift_lost_shipyard");
            String own=structureId.equals("riftstrata:far_rift_relay")?structureId:"riftstrata:far_rift_"+structureId.substring(structureId.lastIndexOf('/')+1);
            int rank=order.indexOf(own);if(rank<0)return AdaptiveStockSurfaceStructure.Plan.unknown();
            if(rank==0)return plan;
            var survey=confined==null?NativeStructureProtection.begin(c):NativeStructureProtection.begin(c,confined);
            var protection=plan.protection();
            for(int i=0;i<rank;i++){
                var verdict=survey.checkDirected(own,order.get(i),protection.searchBounds(),order.get(i).equals("riftstrata:far_rift_suspended_village")?8:4,plan.logicalBoxes(),protection::relation,NativeStructureProtection::knownDirected);
                if(verdict!=NativeStructureProtection.Verdict.CLEAR)return verdict==NativeStructureProtection.Verdict.CONFLICT?AdaptiveStockSurfaceStructure.Plan.absent():AdaptiveStockSurfaceStructure.Plan.unknown();
            }
            return plan;
        }catch(RuntimeException unresolved){return AdaptiveStockSurfaceStructure.Plan.unknown();}
    }
}
