package dev.riftstrata.world.dungeon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

/** #133 only. Refuse every clip of a full hall if any touched chunk predates
 * this exact native structure start/reference. Never requests generation or writes state.
 * A refused start can remain in native structure metadata; no player map may advertise an entrance.
 */
public final class FullIceSeamGuard extends StructureProcessor {
    private static final ResourceLocation STRUCTURE=new ResourceLocation("riftstrata","expansion_ice_temple");
    private static final FullIceSeamGuard INSTANCE=new FullIceSeamGuard();
    private static final Codec<FullIceSeamGuard> CODEC=Codec.unit(INSTANCE);
    private static final DeferredRegister<StructureProcessorType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_PROCESSOR,"riftstrata");
    private static final RegistryObject<StructureProcessorType<?>> TYPE=TYPES.register("full_ice_seam_guard",
        ()->(StructureProcessorType<FullIceSeamGuard>)()->CODEC);
    public static void register(IEventBus bus){TYPES.register(bus);}
    private FullIceSeamGuard(){}
    @Override protected StructureProcessorType<?> getType(){return TYPE.get();}

    @Override public List<StructureTemplate.StructureBlockInfo> finalizeProcessing(ServerLevelAccessor level,BlockPos origin,BlockPos pivot,
            List<StructureTemplate.StructureBlockInfo> original,List<StructureTemplate.StructureBlockInfo> processed,StructurePlaceSettings settings){
        // Deliberately not used by other templates or direct /place calls.
        if(!(level instanceof WorldGenRegion region)||settings.getMirror()!=Mirror.NONE||!settings.getRotationPivot().equals(BlockPos.ZERO)||original.size()!=5244||processed.size()!=5244)return List.of();
        try{
            var center=origin.offset(StructureTemplate.transform(new BlockPos(9,0,11),Mirror.NONE,settings.getRotation(),BlockPos.ZERO));
            if((center.getX()&15)!=0||(center.getZ()&15)!=0)return List.of();
            var key=new ChunkPos((center.getX()-1)>>4,(center.getZ()-1)>>4);
            var now=region.getCenter();
            if(now.x<key.x||now.x>key.x+1||now.z<key.z||now.z>key.z+1)return List.of();
            var type=region.registryAccess().registryOrThrow(Registries.STRUCTURE).get(STRUCTURE);
            if(type==null)return List.of();
            // Root is always one of the four supplied chunks and at most one
            // horizontal chunk away. FEATURES holds its already-created STARTS.
            if(!region.hasChunk(key.x,key.z))return List.of();
            var root=region.getChunk(key.x,key.z,ChunkStatus.STRUCTURE_STARTS,false);
            if(root==null)return List.of();
            var start=root.getStartForStructure(type);
            if(start==null||!start.isValid()||!start.getChunkPos().equals(key)||start.getPieces().size()!=1
                ||!(start.getPieces().get(0) instanceof FullIceHallPiece piece)
                ||!piece.getPosition().equals(origin)||piece.getRotation()!=settings.getRotation())return List.of();
            var box=piece.getBoundingBox();
            if((box.minX()>>4)!=key.x||(box.maxX()>>4)!=key.x+1||(box.minZ()>>4)!=key.z||(box.maxZ()>>4)!=key.z+1
                ||box.getYSpan()!=12||!(box.getXSpan()==19&&box.getZSpan()==23||box.getXSpan()==23&&box.getZSpan()==19))return List.of();
            return piece.admit(root,()->fullPreflight(region,origin,settings,key,now,type,piece))?processed:List.of();
        }catch(RuntimeException missingOrInvalid){return List.of();}
    }
    private static boolean fullPreflight(WorldGenRegion region,BlockPos origin,StructurePlaceSettings settings,ChunkPos key,
            ChunkPos now,net.minecraft.world.level.levelgen.structure.Structure type,FullIceHallPiece piece){
        // This is called under the canonical piece lock exactly once, before the first
        // authored block. Other clip FEATURES may later replace natural rock with ore;
        // repeating the mutable check would leave a real truncated hall (R8).
            for(int dx=0;dx<2;dx++)for(int dz=0;dz<2;dz++){
                int x=key.x+dx,z=key.z+dz;
                if(Math.abs(now.x-x)>1||Math.abs(now.z-z)>1||!region.hasChunk(x,z))return false;
                var c=region.getChunk(x,z,ChunkStatus.STRUCTURE_REFERENCES,false);
                if(c==null||c.isOldNoiseGeneration()||!c.getPos().equals(new ChunkPos(x,z)))return false;
                var refs=c.getReferencesForStructure(type);
                if(refs.size()!=1||!refs.contains(key.toLong()))return false;
                // These native horizontal references are computed before FEATURES for
                // the exact supplied chunk. Any other referenced actual start, even
                // at a different height, conservatively excludes this hall.
                if(c.getAllReferences().entrySet().stream().anyMatch(e->e.getKey()!=type&&!e.getValue().isEmpty()))return false;
                if(c.getAllStarts().entrySet().stream().anyMatch(e->e.getKey()!=type&&e.getValue().isValid()))return false;
            }
            // Snowy Slopes can have powder snow from the actual surface rules even when
            // the noise column looked safe. Inspect every original exterior column AFTER
            // the actual surface/carvers, before the first written block of any clip.
            if(!(piece.getElement() instanceof SinglePoolElement element))return false;
            var encoded=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,region.registryAccess()),element).result();
            if(encoded.isEmpty()||!encoded.get().isJsonObject())return false;
            var obj=encoded.get().getAsJsonObject();
            if(!obj.has("location")||!obj.get("location").isJsonPrimitive())return false;
            int front=switch(obj.get("location").getAsString()){
              case "riftstrata:ancient/expansion_ice_temple_0" -> 5;
              case "riftstrata:ancient/expansion_ice_temple_1" -> 13;
              default -> -1;
            };
            if(front<0)return false;
            int[][][] grades=new int[2][3][4];
            for(int side=0;side<2;side++)for(int lane=0;lane<3;lane++)for(int step=0;step<4;step++){
                int u=(side==0?front:9)+lane-1,v=side==0?-(step+1):23+step;
                Integer grade=realGrade(region,origin,settings,u,v);
                if(grade==null)return false;
                grades[side][lane][step]=grade;
            }
            if(!FullIceTempleStructure.routesOpen(grades,origin.getY()))return false;
            // Check all real bearings once before any authored block. Later natural
            // ore replacement may be observed by other clips, but does not change admission.
            // Genuine cavities and powder snow still reject the complete hall.
            for(int u=0;u<19;u++)for(int v=0;v<23;v++){
                var q=origin.offset(StructureTemplate.transform(new BlockPos(u,-1,v),Mirror.NONE,settings.getRotation(),BlockPos.ZERO));
                var state=region.getBlockState(q);
                if(!FullIceTempleStructure.rock(state,q)||!state.isFaceSturdy(region,q,net.minecraft.core.Direction.UP))return false;
            }
            return true;
    }
    private static Integer realGrade(WorldGenRegion region,BlockPos origin,StructurePlaceSettings settings,int x,int z){
        var base=origin.offset(StructureTemplate.transform(new BlockPos(x,0,z),Mirror.NONE,settings.getRotation(),BlockPos.ZERO));
        // Four ordinary steps from the doorway imply at most ±4 in grade.
        // Inspect only this supplied exterior column and three cells of upper
        // clearance. Never excavate a blocked mouth, build an apron, or force a chunk.
        for(int dy=7;dy>=-4;dy--){
            var floor=base.above(dy);var state=region.getBlockState(floor);
            if(state.isAir()||(state.is(Blocks.SNOW)&&state.getValue(BlockStateProperties.LAYERS)==1))continue;
            if(dy>4||!FullIceTempleStructure.rock(state,floor)||!state.isFaceSturdy(region,floor,net.minecraft.core.Direction.UP))return null;
            if(!FullIceTempleStructure.coldHost(region.getBiome(floor.above())))return null;
            for(int h=1;h<=3;h++){
                var q=floor.above(h);var head=region.getBlockState(q);
                if(!head.getFluidState().isEmpty()||!head.getCollisionShape(region,q).isEmpty())return null;
                if(!head.isAir()&&!(h==1&&head.is(Blocks.SNOW)&&head.getValue(BlockStateProperties.LAYERS)==1))return null;
            }
            return floor.getY();
        }
        return null;
    }
}
