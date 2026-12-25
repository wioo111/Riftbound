package dev.riftstrata.world.reshape;

import com.mojang.serialization.JsonOps;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pools.*;

/** Exact original shallow stair-mouth source, existing arm/turn, local
 * grade adjustment only. Explicit authored underground air stays local. */
public final class AdaptiveBuriedSites {
    private AdaptiveBuriedSites(){}
    public static AdaptiveStockSurfaceStructure.Plan plan(Structure.GenerationContext c,AdaptiveSurfacePiece.Family family,
            StructurePoolElement element,Rotation turn,int originalGrade,ChunkGeneratorStructureState confined){
        try{
            if(!(element instanceof SinglePoolElement single)||single.getProjection()!=StructureTemplatePool.Projection.RIGID)
                return AdaptiveStockSurfaceStructure.Plan.unknown();
            var raw=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,c.registryAccess()),single).result();
            if(raw.isEmpty()||!raw.get().isJsonObject())return AdaptiveStockSurfaceStructure.Plan.unknown();
            var data=raw.get().getAsJsonObject();
            if(!data.get("location").getAsString().equals(family.templateId())||!data.get("processors").getAsString().equals(family.processor()))
                return AdaptiveStockSurfaceStructure.Plan.unknown();
            var host=family.micro()?family.rootOrigin(c.chunkPos(),turn).offset(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(new BlockPos(5,0,2),Mirror.NONE,turn,BlockPos.ZERO)).atY(originalGrade-7):family.ice()?new BlockPos(c.chunkPos().getMinBlockX()+16,originalGrade+1,c.chunkPos().getMinBlockZ()+16):family.library()?family.rootOrigin(c.chunkPos(),turn).offset(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(new BlockPos(9,0,11),Mirror.NONE,turn,BlockPos.ZERO)).atY(originalGrade-family.deck+1):new BlockPos(c.chunkPos().getMiddleBlockX(),originalGrade+1,c.chunkPos().getMiddleBlockZ());
            if(!c.validBiome().test(c.biomeSource().getNoiseBiome(QuartPos.fromBlock(host.getX()),QuartPos.fromBlock(host.getY()),QuartPos.fromBlock(host.getZ()),c.randomState().sampler())))
                return AdaptiveStockSurfaceStructure.Plan.absent();
            int min=c.heightAccessor().getMinBuildHeight()+family.deck+2,max=Math.min(315,c.heightAccessor().getMaxBuildHeight()-family.size.getY()+family.deck-1);
            if(min>max)return AdaptiveStockSurfaceStructure.Plan.unknown();
            int grade=Math.max(min,Math.min(max,Math.max(originalGrade,c.chunkGenerator().getSeaLevel()+1)));
            var origin=family.rootOrigin(c.chunkPos(),turn).atY(grade-family.deck);
            var box=element.getBoundingBox(c.structureTemplateManager(),origin,turn);
            if(box.getYSpan()!=family.size.getY()||!((box.getXSpan()==family.size.getX()&&box.getZSpan()==family.size.getZ())||(box.getXSpan()==family.size.getZ()&&box.getZSpan()==family.size.getX())))return AdaptiveStockSurfaceStructure.Plan.unknown();
            var source=new PoolElementStructurePiece(c.structureTemplateManager(),element,origin,element.getGroundLevelDelta(),turn,box);
            var routes=new ArrayList<SurfaceRoute>();for(var port:family.ports()){
                var p=origin.offset(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(port.local(),Mirror.NONE,turn,BlockPos.ZERO));
                routes.add(SurfaceRoute.adapt(c,p,turn.rotate(port.direction())));
            }
            var piece=new AdaptiveSurfacePiece(c.structureTemplateManager(),source,c.chunkPos(),family,routes);
            if(!piece.validSurface())return AdaptiveStockSurfaceStructure.Plan.unknown();
            return reserve(c,AdaptiveStockSurfaceStructure.Plan.complete(c,host,piece),family,confined);
        }catch(RuntimeException unavailable){return AdaptiveStockSurfaceStructure.Plan.unknown();}
    }
    public static AdaptiveStockSurfaceStructure.Plan deepMine(Structure.GenerationContext c,Structure.GenerationStub stub,
            PoolElementStructurePiece source,AdaptiveSurfacePiece.Family family,ChunkGeneratorStructureState confined){
        try{
            var host=stub.position();if(!c.validBiome().test(c.biomeSource().getNoiseBiome(QuartPos.fromBlock(host.getX()),QuartPos.fromBlock(host.getY()),QuartPos.fromBlock(host.getZ()),c.randomState().sampler())))return AdaptiveStockSurfaceStructure.Plan.absent();
            if(!family.mine()||!source.getPosition().atY(0).equals(family.rootOrigin(c.chunkPos(),source.getRotation())))return AdaptiveStockSurfaceStructure.Plan.unknown();
            var box=source.getBoundingBox();
            if(box.getYSpan()!=family.size.getY()||!((box.getXSpan()==family.size.getX()&&box.getZSpan()==family.size.getZ())||(box.getXSpan()==family.size.getZ()&&box.getZSpan()==family.size.getX())))return AdaptiveStockSurfaceStructure.Plan.unknown();
            var routes=new ArrayList<SurfaceRoute>();for(var port:family.ports()){
                var p=source.getPosition().offset(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(port.local(),Mirror.NONE,source.getRotation(),BlockPos.ZERO));
                routes.add(SurfaceRoute.adapt(c,p,source.getRotation().rotate(port.direction())));
            }
            var piece=new AdaptiveSurfacePiece(c.structureTemplateManager(),source,c.chunkPos(),family,routes);
            return reserve(c,AdaptiveStockSurfaceStructure.Plan.complete(c,host,piece),family,confined);
        }catch(RuntimeException unavailable){return AdaptiveStockSurfaceStructure.Plan.unknown();}
    }
    public static AdaptiveStockSurfaceStructure.Plan corruption(Structure.GenerationContext c,Structure.GenerationStub stub,
            PoolElementStructurePiece original,AdaptiveSurfacePiece.Family family,ChunkGeneratorStructureState confined){
        try{
            var host=stub.position();if(!c.validBiome().test(c.biomeSource().getNoiseBiome(QuartPos.fromBlock(host.getX()),QuartPos.fromBlock(host.getY()),QuartPos.fromBlock(host.getZ()),c.randomState().sampler())))return AdaptiveStockSurfaceStructure.Plan.absent();
            if(!family.corruption()||!original.getPosition().atY(0).equals(family.rootOrigin(c.chunkPos(),original.getRotation())))return AdaptiveStockSurfaceStructure.Plan.unknown();
            var box=original.getBoundingBox();if(box.getYSpan()!=family.size.getY()||!((box.getXSpan()==family.size.getX()&&box.getZSpan()==family.size.getZ())||(box.getXSpan()==family.size.getZ()&&box.getZSpan()==family.size.getX())))return AdaptiveStockSurfaceStructure.Plan.unknown();
            int grade=Math.max(c.chunkGenerator().getSeaLevel()+1,original.getPosition().getY()+family.deck);
            for(var port:family.ports()){var p=original.getPosition().offset(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(port.local(),Mirror.NONE,original.getRotation(),BlockPos.ZERO));grade=Math.max(grade,SurfaceRoute.exposedWaterTop(c,p)+1);}
            int low=c.heightAccessor().getMinBuildHeight()+family.deck+2,high=Math.min(315,c.heightAccessor().getMaxBuildHeight()-family.size.getY()+family.deck-1);
            if(low>high)return AdaptiveStockSurfaceStructure.Plan.unknown();grade=Math.max(low,Math.min(high,grade));
            original.move(0,grade-family.deck-original.getPosition().getY(),0);
            var routes=new ArrayList<SurfaceRoute>();for(var port:family.ports()){
                var p=original.getPosition().offset(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(port.local(),Mirror.NONE,original.getRotation(),BlockPos.ZERO));
                routes.add(SurfaceRoute.adapt(c,p,original.getRotation().rotate(port.direction())));
            }
            var piece=new AdaptiveSurfacePiece(c.structureTemplateManager(),original,c.chunkPos(),family,routes);
            return reserve(c,AdaptiveStockSurfaceStructure.Plan.complete(c,host,piece),family,confined);
        }catch(RuntimeException unavailable){return AdaptiveStockSurfaceStructure.Plan.unknown();}
    }
    public static AdaptiveStockSurfaceStructure.Plan waystation(Structure.GenerationContext c,BlockPos host,
            PoolElementStructurePiece source,List<WaystationChild> children,ChunkGeneratorStructureState confined){
        try{
            var family=AdaptiveSurfacePiece.Family.WAYSTATION;
            if(!WaystationChild.exact(children)||!source.getPosition().atY(0).equals(family.rootOrigin(c.chunkPos(),source.getRotation())))return AdaptiveStockSurfaceStructure.Plan.unknown();
            int low=c.heightAccessor().getMinBuildHeight()+2,high=Math.min(284,c.heightAccessor().getMaxBuildHeight()-family.size.getY()-1);
            if(low>high)return AdaptiveStockSurfaceStructure.Plan.unknown();
            int y=Math.max(source.getPosition().getY(),c.chunkGenerator().getSeaLevel()+1-26);
            for(var port:family.ports()){
                var p=source.getPosition().offset(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(port.local(),Mirror.NONE,source.getRotation(),BlockPos.ZERO));
                y=Math.max(y,SurfaceRoute.exposedWaterTop(c,p)+1-port.local().getY());
            }
            y=Math.max(low,Math.min(high,y));source.move(0,y-source.getPosition().getY(),0);
            var routes=new ArrayList<SurfaceRoute>();for(var port:family.ports()){
                var p=source.getPosition().offset(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(port.local(),Mirror.NONE,source.getRotation(),BlockPos.ZERO));
                routes.add(SurfaceRoute.adapt(c,p,source.getRotation().rotate(port.direction())));
            }
            var piece=new AdaptiveSurfacePiece(c.structureTemplateManager(),source,c.chunkPos(),family,routes,children);
            return reserve(c,AdaptiveStockSurfaceStructure.Plan.complete(c,host,piece),family,confined);
        }catch(RuntimeException unavailable){return AdaptiveStockSurfaceStructure.Plan.unknown();}
    }
    private static AdaptiveStockSurfaceStructure.Plan reserve(Structure.GenerationContext c,AdaptiveStockSurfaceStructure.Plan plan,
            AdaptiveSurfacePiece.Family family,ChunkGeneratorStructureState confined){
        try{
            var protection=plan.protection();
            var survey=confined==null?NativeStructureProtection.begin(c):NativeStructureProtection.begin(c,confined);
            for(var e:new TreeMap<>(Map.of("minecraft:mineshafts",8,"minecraft:strongholds",8,"minecraft:ancient_cities",8,"minecraft:villages",9,"minecraft:pillager_outposts",8,"minecraft:woodland_mansions",8,"minecraft:trail_ruins",6,"minecraft:ruined_portals",5,"minecraft:ocean_monuments",8)).entrySet()){
                var result=survey.checkStock(e.getKey(),protection.searchBounds(),e.getValue(),protection::relation);
                if(result!=NativeStructureProtection.Verdict.CLEAR)return result==NativeStructureProtection.Verdict.CONFLICT?AdaptiveStockSurfaceStructure.Plan.absent():AdaptiveStockSurfaceStructure.Plan.unknown();
            }
            String own=family.waystation()?"riftstrata:ancient_waystations":family.ice()?"riftstrata:full_ice_temple":"riftstrata:"+family.id;
            var higher=new TreeMap<String,Integer>(Map.of("riftstrata:far_rift_gate",6,"riftstrata:wild_badlands_settlement",15,"riftstrata:abyss_trench",8,"riftstrata:ancient_waystations",8,"riftstrata:corruption_rift",8,"riftstrata:crimson_nest",8,"riftstrata:expansion_mine",8,"riftstrata:long_night_villages",8,"riftstrata:ancient_watchtowers",3));
            if(family.waystation()){
                higher.keySet().retainAll(Set.of("riftstrata:far_rift_gate","riftstrata:wild_badlands_settlement","riftstrata:abyss_trench"));
            }else if(family.corruption()){
                higher.remove("riftstrata:expansion_mine");higher.remove("riftstrata:long_night_villages");higher.remove("riftstrata:ancient_watchtowers");
                higher.remove("riftstrata:crimson_nest");if(family.purple())higher.remove("riftstrata:corruption_rift");
            }
            else if(family.mine()){higher.remove("riftstrata:expansion_mine");higher.remove("riftstrata:long_night_villages");higher.remove("riftstrata:ancient_watchtowers");}
            else if(!family.library())higher.put("riftstrata:shallow_library",8);
            if(family.ice()||family.micro())higher.put("riftstrata:expansion_prison",8);
            if(family.micro())higher.put("riftstrata:full_ice_temple",8);
            if(own.equals("riftstrata:expansion_corrupt_altar")){higher.put("riftstrata:expansion_prison",8);higher.put("riftstrata:full_ice_temple",8);higher.put("riftstrata:shallow_ice_temple",8);}
            for(var e:higher.entrySet()){
                var result=survey.checkDirected(own,e.getKey(),protection.searchBounds(),e.getValue(),plan.logicalBoxes(),protection::relation,NativeStructureProtection::knownDirected);
                if(result!=NativeStructureProtection.Verdict.CLEAR)return result==NativeStructureProtection.Verdict.CONFLICT?AdaptiveStockSurfaceStructure.Plan.absent():AdaptiveStockSurfaceStructure.Plan.unknown();
            }
            return plan;
        }catch(RuntimeException unavailable){return AdaptiveStockSurfaceStructure.Plan.unknown();}
    }
}
