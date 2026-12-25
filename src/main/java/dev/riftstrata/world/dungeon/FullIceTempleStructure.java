package dev.riftstrata.world.dungeon;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.*;
import net.minecraft.world.level.levelgen.structure.pools.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

/** Independent #133 hall; never changes the active compact shrines or their map routing.
 * One bounded vanilla pool piece, founded entirely on native dry cold rock.
 */
public final class FullIceTempleStructure extends Structure {
    private static final String MOD="riftstrata", NAME="expansion_ice_temple", SET="full_ice_temple";
    private static final int SALT=0x35E89C67; // shape/rotation RNG only, independent of placement salt
    private static final Codec<FullIceTempleStructure> CODEC=RecordCodecBuilder.create(i->i.group(
        settingsCodec(i),StructureTemplatePool.CODEC.fieldOf("west_pool").forGetter(s->s.west),
        StructureTemplatePool.CODEC.fieldOf("east_pool").forGetter(s->s.east)).apply(i,FullIceTempleStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,MOD);
    private static final RegistryObject<StructureType<FullIceTempleStructure>> TYPE=TYPES.register("full_ice_temple",()->()->CODEC);
    private final Holder<StructureTemplatePool> west,east;
    private FullIceTempleStructure(StructureSettings s,Holder<StructureTemplatePool> w,Holder<StructureTemplatePool> e){super(s);west=w;east=e;}
    public static void register(IEventBus bus){TYPES.register(bus);FullIceHallPiece.register(bus);FullIceSeamGuard.register(bus);}
    @Override public StructureType<?> type(){return TYPE.get();}

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){
        if(c.chunkGenerator().getClass()!=NoiseBasedChunkGenerator.class||
           !((NoiseBasedChunkGenerator)c.chunkGenerator()).stable(NoiseGeneratorSettings.OVERWORLD)||
           c.biomeSource().getClass()!=MultiNoiseBiomeSource.class||
           !((MultiNoiseBiomeSource)c.biomeSource()).stable(MultiNoiseBiomeSourceParameterLists.OVERWORLD))return Optional.empty();
        var gen=(NoiseBasedChunkGenerator)c.chunkGenerator();
        // Both 19x23 rotations plus each 4-cell exterior fit exactly the 2x2 supplied footprint.
        int x=c.chunkPos().getMinBlockX()+16,z=c.chunkPos().getMinBlockZ()+16;
        int baseline=gen.getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState())-1;
        if(baseline<64||baseline+11>=c.heightAccessor().getMaxBuildHeight()||!cold(c,new BlockPos(x,baseline+1,z)))return Optional.empty();
        // Exactly one deterministic arm. Native preferred rotation first, then at most three alternatives.
        var r=new WorldgenRandom(new LegacyRandomSource(0));r.setLargeFeatureWithSalt(c.seed(),c.chunkPos().x,c.chunkPos().z,SALT);
        int arm=r.nextInt(2),front=arm==0?5:13;Rotation preferred=Rotation.getRandom(r);
        var holder=arm==0?west:east;
        String name="ancient/"+NAME+"_"+arm;
        if(holder.unwrapKey().filter(k->k.location().equals(new ResourceLocation(MOD,name))).isEmpty()||holder.value().size()!=1)return Optional.empty();
        var element=holder.value().getRandomTemplate(r);
        if(!(element instanceof SinglePoolElement single)||single.getProjection()!=StructureTemplatePool.Projection.RIGID)return Optional.empty();
        var encoded=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE,c.registryAccess()),single).result();
        if(encoded.isEmpty()||!encoded.get().isJsonObject())return Optional.empty();
        var obj=encoded.get().getAsJsonObject();
        if(!str(obj.get("location")).equals(MOD+":"+name)||!str(obj.get("processors")).equals(MOD+":full_ice_seam_guard")||!str(obj.get("projection")).equals("rigid"))return Optional.empty();
        try{if(!separate(c))return Optional.empty();}catch(RuntimeException unknownPlacement){return Optional.empty();}
        // Actual R6 terrain: both entrances can differ by one native step from a common
        // authored floor, while the old fixed central surface prevented nearly all halls.
        // Consider 4 turns, at most 3 candidate floor levels/turn, never outside ±4 of
        // the native central grade. Cache one real NoiseColumn per horizontal cell.
        for(var offset:Rotation.values()){
            Rotation rot=preferred.getRotated(offset);
            BlockPos zero=new BlockPos(x,0,z).subtract(StructureTemplate.transform(new BlockPos(9,0,11),Mirror.NONE,rot,BlockPos.ZERO));
            var columns=new HashMap<BlockPos,NoiseColumn>();
            int[][][] grades=approachGrades(c,gen,columns,zero,rot,front);
            if(grades==null)continue;
            var candidates=floorCandidates(grades,baseline);
            for(int floor:candidates){
                if(floor<64||floor+11>=c.heightAccessor().getMaxBuildHeight()||!cold(c,new BlockPos(x,floor+1,z)))continue;
                BlockPos origin=zero.atY(floor);
                var bounds=element.getBoundingBox(c.structureTemplateManager(),origin,rot);
                if(bounds.getYSpan()!=12||!(bounds.getXSpan()==19&&bounds.getZSpan()==23||bounds.getXSpan()==23&&bounds.getZSpan()==19)
                        ||(bounds.minX()>>4)!=c.chunkPos().x||(bounds.maxX()>>4)!=c.chunkPos().x+1
                        ||(bounds.minZ()>>4)!=c.chunkPos().z||(bounds.maxZ()>>4)!=c.chunkPos().z+1)return Optional.empty();
                if(!foundation(c,gen,columns,origin,rot))continue;
                if(iceSpikesNear(c,bounds))continue;
                var template=c.structureTemplateManager().get(new ResourceLocation(MOD,name));
                if(template.isEmpty()||!exactMask(template.get(),arm))return Optional.empty();
                return Optional.of(new GenerationStub(new BlockPos(x,floor+1,z),builder->builder.addPiece(
                    new FullIceHallPiece(c.structureTemplateManager(),element,origin,element.getGroundLevelDelta(),rot,bounds))));
            }
        }
        return Optional.empty();
    }
    // Natural ICE_SPIKES features can extend PACKED_ICE into authored air after
    // surface structures. Exclude that source biome from the bounded hall vicinity.
    // No chunk access; only a deterministic finite noise-biome census after all
    // earlier geometry gates. Quart corners include the vanilla biome zoom margin.
    private static boolean iceSpikesNear(GenerationContext c,BoundingBox box){
        int x0=(box.minX()-10)>>2,x1=(box.maxX()+10)>>2;
        int z0=(box.minZ()-10)>>2,z1=(box.maxZ()+10)>>2;
        // Vanilla max main spike rise is 3+39+13=55; its narrow stem
        // may descend from any surface to y=50. Check the relevant full
        // build-height quart band rather than assuming a symmetric +/-Y.
        int y0=Math.max(c.heightAccessor().getMinBuildHeight(),box.minY()-56)>>2;
        int y1=(c.heightAccessor().getMaxBuildHeight()-1)>>2;
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)for(int y=y0;y<=y1;y++)
            if(c.biomeSource().getNoiseBiome(x,y,z,c.randomState().sampler()).is(Biomes.ICE_SPIKES))return true;
        return false;
    }
    // Every authored column still needs real continuous support; adaptive grade
    // does not fill air/caves, create platforms, or relax any footprint material.
    private static boolean foundation(GenerationContext c,NoiseBasedChunkGenerator gen,Map<BlockPos,NoiseColumn> cache,
                                      BlockPos origin,Rotation rot){
        int floor=origin.getY();
        for(int u=0;u<19;u++)for(int v=0;v<23;v++){
            var p=point(origin,rot,u,0,v);var col=column(c,gen,cache,p);
            if(!rock(col.getBlock(floor-1),p.below()))return false;
            for(int h=0;h<12;h++){
                BlockState state=col.getBlock(floor+h);
                if(!state.isAir()&&!rock(state,p.above(h)))return false;
            }
        }
        return true;
    }
    // All 24 actual natural approach columns: three adjacent lanes per mouth,
    // four cells deep. Ground and three free head cells at native grade.
    private static int[][][] approachGrades(GenerationContext c,NoiseBasedChunkGenerator gen,Map<BlockPos,NoiseColumn> cache,
                                             BlockPos zero,Rotation rot,int front){
        int[][][] grades=new int[2][3][4];
        for(int side=0;side<2;side++)for(int lane=0;lane<3;lane++)for(int step=0;step<4;step++){
            int u=(side==0?front:9)+lane-1,v=side==0?-(step+1):23+step;
            var p=point(zero,rot,u,0,v);
            int y=gen.getBaseHeight(p.getX(),p.getZ(),Heightmap.Types.WORLD_SURFACE_WG,c.heightAccessor(),c.randomState())-1;
            if(y-1<c.heightAccessor().getMinBuildHeight()||y+3>=c.heightAccessor().getMaxBuildHeight())return null;
            p=p.atY(y);var col=column(c,gen,cache,p);
            if(!cold(c,p.above())||!rock(col.getBlock(y),p))return null;
            for(int h=1;h<=3;h++)if(!col.getBlock(y+h).isAir())return null;
            grades[side][lane][step]=y;
        }
        return grades;
    }
    static List<Integer> floorCandidates(int[][][] grades,int baseline){
        int lo=baseline-4,hi=baseline+4;
        for(int side=0;side<2;side++)for(int lane=0;lane<3;lane++){
            lo=Math.max(lo,grades[side][lane][0]-1);hi=Math.min(hi,grades[side][lane][0]+1);
        }
        var candidates=new ArrayList<Integer>(3);
        for(int y=lo;y<=hi;y++)if(routesOpen(grades,y))candidates.add(y);
        candidates.sort(Comparator.<Integer>comparingInt(y->Math.abs(y-baseline)).thenComparingInt(y->y));
        return candidates;
    }
    // The same symmetric, non-carving grade predicate is reused by actual
    // pre-write processing. Every first column connects to the 3-high authored
    // mouth, each of the four cells can be traversed with an ordinary <=1-block
    // step/jump, and the cross-lane connection never forms an unwalkable cliff.
    static boolean routesOpen(int[][][] grades,int floor){
        for(int side=0;side<2;side++)for(int lane=0;lane<3;lane++)for(int step=0;step<4;step++){
            int y=grades[side][lane][step];
            if(Math.abs(y-floor)>step+1)return false;
            if(step>0&&Math.abs(y-grades[side][lane][step-1])>1)return false;
            if(lane>0&&Math.abs(y-grades[side][lane-1][step])>1)return false;
        }
        return true;
    }
    private static String str(JsonElement e){return e!=null&&e.isJsonPrimitive()&&e.getAsJsonPrimitive().isString()?e.getAsString():"";}
    private static BlockPos point(BlockPos o,Rotation r,int x,int y,int z){
        return o.offset(StructureTemplate.transform(new BlockPos(x,y,z),Mirror.NONE,r,BlockPos.ZERO));
    }
    private static NoiseColumn column(GenerationContext c,NoiseBasedChunkGenerator gen,Map<BlockPos,NoiseColumn> cache,BlockPos p){
        return cache.computeIfAbsent(p.atY(0),q->gen.getBaseColumn(q.getX(),q.getZ(),c.heightAccessor(),c.randomState()));
    }
    static boolean rock(BlockState q,BlockPos p){
        return q.getFluidState().isEmpty()&&q.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,p)&&
            (q.is(Blocks.STONE)||q.is(Blocks.DEEPSLATE)||q.is(Blocks.ANDESITE)||q.is(Blocks.DIORITE)||q.is(Blocks.GRANITE)||
             q.is(Blocks.TUFF)||q.is(Blocks.CALCITE)||q.is(Blocks.DIRT)||q.is(Blocks.COARSE_DIRT)||q.is(Blocks.GRASS_BLOCK)||
             q.is(Blocks.SNOW_BLOCK)||q.is(Blocks.PACKED_ICE)||q.is(Blocks.BLUE_ICE)||q.is(Blocks.COAL_ORE)||q.is(Blocks.DEEPSLATE_COAL_ORE)||q.is(Blocks.COPPER_ORE)||q.is(Blocks.DEEPSLATE_COPPER_ORE));
    }
    // Original peaks/slopes and additional native snow plains/ice spikes; same physical rules in every host.
    static boolean coldHost(Holder<Biome> h){return h.is(Biomes.FROZEN_PEAKS)||h.is(Biomes.SNOWY_SLOPES)||h.is(Biomes.SNOWY_PLAINS);}
    private static boolean cold(GenerationContext c,BlockPos p){
        if(!c.validBiome().test(c.biomeSource().getNoiseBiome(p.getX()>>2,p.getY()>>2,p.getZ()>>2,c.randomState().sampler())))return false;
        var bm=new BiomeManager((x,y,z)->c.biomeSource().getNoiseBiome(x,y,z,c.randomState().sampler()),BiomeManager.obfuscateSeed(c.seed()));
        for(int dy=-1;dy<=2;dy++){
            var cell=p.offset(0,dy,0);
            if(!coldHost(bm.getBiome(cell)))return false;
            int x=(cell.getX()-2)>>2,y=(cell.getY()-2)>>2,z=(cell.getZ()-2)>>2;
            for(int a=0;a<2;a++)for(int b=0;b<2;b++)for(int e=0;e<2;e++)
                if(!coldHost(c.biomeSource().getNoiseBiome(x+a,y+b,z+e,c.randomState().sampler())))return false;
        }
        return true;
    }
    // The original mine apron can require a sole actual structure reference.
    // Retain its prior prospective radius8 protection even if this new hall
    // would later be rejected by the seam guard; do not leave a competing ghost ref.
    // Other structures are protected by the actual four supplied native reference maps
    // before any placement, rather than rejecting globally possible but nonexistent roots.
    private static boolean separate(GenerationContext c){
        var reg=c.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        var mine=reg.getHolder(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation(MOD,"expansion_mine")));
        if(mine.isEmpty()||!(mine.get().value().placement() instanceof RandomSpreadStructurePlacement))return false;
        var state=ChunkGeneratorStructureState.createForNormal(c.randomState(),c.seed(),c.biomeSource(),reg.asLookup());
        return !state.hasStructureChunkInRange(mine.get(),c.chunkPos().x,c.chunkPos().z,8);
    }
    // Verify every authored block is bounded and retains the expected material and support.
    private static boolean exactMask(StructureTemplate t,int arm){
        var n=t.save(new CompoundTag());var recs=n.getList("blocks",10);var pal=n.getList("palette",10);
        if(recs.size()!=5244||pal.isEmpty()||!n.getList("entities",10).isEmpty())return false;
        var positions=new HashSet<BlockPos>();
        for(var tag:recs){
            var rec=(CompoundTag)tag;var p=rec.getList("pos",3);
            if(p.size()!=3)return false;
            int x=p.getInt(0),y=p.getInt(1),z=p.getInt(2),state=rec.getInt("state");
            if(x<0||x>=19||y<0||y>=12||z<0||z>=23||state<0||state>=pal.size()||!positions.add(new BlockPos(x,y,z)))return false;
            var block=pal.getCompound(state);String expected=expected(x,y,z,arm);
            if(!block.getString("Name").equals("minecraft:"+expected))return false;
            var props=block.getCompound("Properties");
            if(expected.equals("water")&&!props.getString("level").equals("0"))return false;
            if(expected.equals("lever")&&(!props.getString("face").equals("wall")||!props.getString("facing").equals("east")||!props.getString("powered").equals("false")))return false;
            if(expected.equals("redstone_lamp")&&!props.getString("lit").equals("false"))return false;
            if(expected.equals("barrel")){
                var loot=rec.getCompound("nbt");
                if(!loot.getString("id").equals("minecraft:barrel")
                    ||(!loot.getString("LootTable").equals("minecraft:chests/igloo_chest")
                        &&!loot.getString("LootTable").equals("riftstrata:chests/wilderness/full_ice_temple"))
                    ||loot.contains("Items"))return false;
            }else if(rec.contains("nbt"))return false;
        }
        return true;
    }
    private static String expected(int x,int y,int z,int arm){
        int front=arm==0?5:13;
        if(x==3&&y==1&&z==18)return "barrel";
        if(x>=2&&x<=4&&y>=1&&y<=3&&z==14)return "packed_ice";
        if(z==4||z==9||z==14||z==19){
            if(x==5&&y==3)return "redstone_lamp";
            if(x==6&&y==3)return "lever";
            if(x==5&&y==2)return "blue_ice";
        }
        if(y==1&&x==8&&(z==4||z==17))return "packed_ice";
        if(y==1&&z>=5&&z<=16&&(x==7||x==8||x==9))return x==8?"water":"packed_ice";
        if(x==11&&y==0&&z>=1&&z<=21)return "blue_ice";
        if(y>=1&&y<=3&&(z==0&&Math.abs(x-front)<=1||z==22&&Math.abs(x-9)<=1))return "air";
        return x>0&&x<18&&y>0&&y<11&&z>0&&z<22?"air":"packed_ice";
    }
}
