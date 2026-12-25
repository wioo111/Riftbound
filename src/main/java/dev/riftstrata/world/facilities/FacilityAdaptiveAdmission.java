package dev.riftstrata.world.facilities;

import com.mojang.serialization.JsonOps;
import dev.riftstrata.world.abyss.FacilityAccessPlan;
import dev.riftstrata.world.abyss.MarineAdaptivePiece;
import dev.riftstrata.world.reshape.NativeStructureProtection;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pools.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import static dev.riftstrata.world.abyss.MarineAdaptivePiece.Role.*;
import static dev.riftstrata.world.reshape.NativeStructureProtection.Verdict.*;

/** Exact stock root selection with local source-owned wet or dry approaches, no terrain-fit rejection. */
public final class FacilityAdaptiveAdmission {
    private FacilityAdaptiveAdmission(){}
    private static int clamp(int v,int lo,int hi){return Math.max(lo,Math.min(hi,v));}
    private static String expected(MarineAdaptivePiece.Role role){return switch(role){case SUPPLY->"riftstrata:ancient/facility/shallow_supply";case LIGHTHOUSE->"riftstrata:facility/coastal_lighthouse_narrow";case LIFT->"riftstrata:ancient/facility/water_lift_station";default->"";};}
    private static String poolId(MarineAdaptivePiece.Role role){return switch(role){case SUPPLY->"riftstrata:facility/shallow_supply";case LIGHTHOUSE->"riftstrata:facility/coastal_lighthouse";case LIFT->"riftstrata:facility/water_lift_station";default->"";};}
    private static String setId(MarineAdaptivePiece.Role role){return switch(role){case SUPPLY->"riftstrata:shallow_supply";case LIGHTHOUSE->"riftstrata:coastal_lighthouse";case LIFT->"riftstrata:water_lift_station";default->"";};}
    private static BlockPos at(BlockPos origin,Rotation turn,BlockPos local){return origin.offset(StructureTemplate.transform(local,Mirror.NONE,turn,BlockPos.ZERO));}
    private static int surface(Structure.GenerationContext c,BlockPos p){return c.chunkGenerator().getBaseHeight(p.getX(),p.getZ(),Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState());}
    public static MarineAdaptivePiece.Plan plan(Structure.GenerationContext c,Holder<StructureTemplatePool> pool,MarineAdaptivePiece.Role role,ChunkGeneratorStructureState confined){
        try{
            if(!FacilityAccessPlan.facility(role)||pool.unwrapKey().filter(k->k.location().toString().equals(poolId(role))).isEmpty()||pool.value().size()!=1)return MarineAdaptivePiece.Plan.failure(UNKNOWN);
            var origin=new BlockPos(c.chunkPos().getMiddleBlockX(),role==LIFT?-9:role==LIGHTHOUSE?-1:0,c.chunkPos().getMiddleBlockZ());
            Rotation intended=null;
            if(role==LIGHTHOUSE){var preview=new WorldgenRandom(new LegacyRandomSource(0));preview.setLargeFeatureSeed(c.seed(),c.chunkPos().x,c.chunkPos().z);intended=Rotation.getRandom(preview);origin=at(origin,intended,new BlockPos(2,0,4));}
            var result=JigsawPlacement.addPieces(c,pool,Optional.empty(),1,origin,false,Optional.of(role==SUPPLY?Heightmap.Types.OCEAN_FLOOR_WG:Heightmap.Types.WORLD_SURFACE_WG),role==SUPPLY?17:32);
            if(result.isEmpty())return MarineAdaptivePiece.Plan.failure(UNKNOWN);
            var stub=result.get();var parts=stub.getPiecesBuilder().build().pieces();
            if(parts.size()!=1||!(parts.get(0) instanceof PoolElementStructurePiece root)||!root.getJunctions().isEmpty()||intended!=null&&root.getRotation()!=intended)return MarineAdaptivePiece.Plan.failure(UNKNOWN);
            var encoded=StructurePoolElement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,c.registryAccess()),root.getElement()).result();
            if(encoded.isEmpty()||!encoded.get().isJsonObject())return MarineAdaptivePiece.Plan.failure(UNKNOWN);var obj=encoded.get().getAsJsonObject();
            if(!text(obj,"location").equals(expected(role))||!text(obj,"element_type").equals("minecraft:single_pool_element")||!text(obj,"processors").equals("minecraft:empty")||!text(obj,"projection").equals("rigid"))return MarineAdaptivePiece.Plan.failure(UNKNOWN);
            var point=stub.position();if(!c.validBiome().test(c.biomeSource().getNoiseBiome(point.getX()>>2,point.getY()>>2,point.getZ()>>2,c.randomState().sampler())))return MarineAdaptivePiece.Plan.failure(CONFLICT);
            int lo=c.heightAccessor().getMinBuildHeight()+6,hi=c.heightAccessor().getMaxBuildHeight()-1,sea=c.chunkGenerator().getSeaLevel();
            int height=role==LIGHTHOUSE?20:role==LIFT?13:8;if(hi-lo<height+5)return MarineAdaptivePiece.Plan.failure(CONFLICT);
            var turn=root.getRotation();int floor=root.getPosition().getY();
            if(role==SUPPLY)floor=clamp(floor,sea-17,sea-11);if(role==LIGHTHOUSE)floor=Math.max(sea,floor);
            floor=clamp(floor,lo,hi-height);var actual=root.getPosition().atY(floor);
            if(actual.getX()!=origin.getX()||actual.getZ()!=origin.getZ())return MarineAdaptivePiece.Plan.failure(UNKNOWN);
            var ports=FacilityAccessPlan.ports(role);int[] local=new int[2];
            for(int i=0;i<2;i++){
                var port=ports.get(i);int grade=Integer.MIN_VALUE;
                if(role==SUPPLY){for(int d=3;d<=4;d++)for(int lane=0;lane<=2;lane++)grade=Math.max(grade,surface(c,at(actual,turn,port.at(lane,d,0))));grade=clamp(Math.max(grade,floor+5),floor+5,hi-1);}
                else{for(int lane=0;lane<=1;lane++)grade=Math.max(grade,surface(c,at(actual,turn,port.at(lane,9,0))));grade=clamp(grade,lo,hi-4);}
                local[i]=grade-floor;
            }
            var p=MarineAdaptivePiece.createFacility(c,role,new ResourceLocation(expected(role)),actual,turn,local[0],local[1]);if(p.isEmpty())return MarineAdaptivePiece.Plan.failure(UNKNOWN);
            var pieces=List.of(p.get());var survey=confined==null?NativeStructureProtection.begin(c):NativeStructureProtection.begin(c,confined);var verdict=MarineAdaptivePiece.stock(c,survey,pieces);
            if(verdict!=CLEAR)return MarineAdaptivePiece.Plan.failure(verdict);
            if(role!=SUPPLY){
                // Genuine local land-native starts, not a shape/relief/biome guess.
                var box=p.get().getBoundingBox();
                for(var pair:new String[][]{{"minecraft:villages","8"},{"minecraft:pillager_outposts","4"},{"minecraft:desert_pyramids","4"},{"minecraft:jungle_temples","4"},{"minecraft:swamp_huts","3"},{"minecraft:igloos","3"},{"minecraft:woodland_mansions","8"},{"minecraft:trail_ruins","4"}}){
                    verdict=survey.checkStock(pair[0],box,Integer.parseInt(pair[1]),foreign->MarineAdaptivePiece.relation(c,pieces,foreign));if(verdict!=CLEAR)return MarineAdaptivePiece.Plan.failure(verdict);
                }
            }
            String caller=setId(role);String[][] higher=role==SUPPLY?new String[][]{{"riftstrata:wild_badlands_settlement","8"},{"riftstrata:abyss_trench","8"},{"riftstrata:ancient_waystations","8"},{"riftstrata:ancient_watchtowers","4"},{"riftstrata:expansion_dungeons_ocean","8"},{"riftstrata:shallow_library","6"},{"riftstrata:expansion_prison","6"},{"riftstrata:shallow_ice_temple","6"},{"riftstrata:expansion_corrupt_altar","6"}}:role==LIGHTHOUSE?new String[][]{{"riftstrata:shallow_supply","4"}}:new String[][]{{"riftstrata:shallow_library","6"},{"riftstrata:shallow_ice_temple","6"},{"riftstrata:shallow_supply","4"},{"riftstrata:coastal_lighthouse","4"}};
            for(var e:higher){verdict=MarineAdaptivePiece.higher(c,survey,pieces,caller,e[0],Integer.parseInt(e[1]));if(verdict!=CLEAR)return MarineAdaptivePiece.Plan.failure(verdict);}
            return new MarineAdaptivePiece.Plan(CLEAR,pieces,point);
        }catch(RuntimeException unavailable){return MarineAdaptivePiece.Plan.failure(UNKNOWN);}
    }
    private static String text(com.google.gson.JsonObject j,String k){var v=j.get(k);return v!=null&&v.isJsonPrimitive()&&v.getAsJsonPrimitive().isString()?v.getAsString():"";}
}
