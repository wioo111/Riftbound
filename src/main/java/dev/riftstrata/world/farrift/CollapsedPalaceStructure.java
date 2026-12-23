package dev.riftstrata.world.farrift;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.riftstrata.Riftstrata;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import java.util.HashSet;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Only the original Court Palace ID; no other station, terrain writes or chunk access. */
public final class CollapsedPalaceStructure extends Structure {
    private static final ResourceLocation PALACE=new ResourceLocation(Riftstrata.ID,"far_rift/sites/collapsed_palace");
    private static final ResourceLocation GALLERY=PALACE.withSuffix("_gallery");
    private static final ResourceKey<NoiseGeneratorSettings> FAR_RIFT=ResourceKey.create(
        Registries.NOISE_SETTINGS,new ResourceLocation(Riftstrata.ID,"far_rift"));
    private static final ResourceKey<StructureTemplatePool> POOL=ResourceKey.create(Registries.TEMPLATE_POOL,PALACE);
    private static final ResourceLocation COURT=new ResourceLocation(Riftstrata.ID,"far_rift_shattered_court");
    private static final Set<String> NORTH_RUBBLE=Set.of("minecraft:cracked_polished_blackstone_bricks",
        "minecraft:polished_blackstone_wall","minecraft:chiseled_polished_blackstone","minecraft:tuff");
    private static final Codec<CollapsedPalaceStructure> CODEC=RecordCodecBuilder.create(i->i.group(
        settingsCodec(i),StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s->s.pool)
    ).apply(i,CollapsedPalaceStructure::new));
    private static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,Riftstrata.ID);
    private static final RegistryObject<StructureType<CollapsedPalaceStructure>> TYPE=
        TYPES.register("collapsed_palace",()->()->CODEC);

    private final Holder<StructureTemplatePool> pool;
    private CollapsedPalaceStructure(StructureSettings settings,Holder<StructureTemplatePool> pool){super(settings);this.pool=pool;}
    public static void register(IEventBus bus){TYPES.register(bus);}
    @Override public StructureType<?> type(){return TYPE.get();}

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext c) {
        if(!(c.chunkGenerator() instanceof NoiseBasedChunkGenerator generator)||!generator.stable(FAR_RIFT)||!pool.is(POOL))
            return Optional.empty();
        // Preserve the historic relative projection: focus is at the native land surface.
        var anchor=new BlockPos(c.chunkPos().getMiddleBlockX(),0,c.chunkPos().getMiddleBlockZ());
        var layout=JigsawPlacement.addPieces(c,pool,Optional.empty(),1,anchor,false,
            Optional.of(Heightmap.Types.WORLD_SURFACE_WG),32);
        if(layout.isEmpty())return Optional.empty();
        var stub=layout.get();
        var biome=c.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(stub.position().getX()),
            QuartPos.fromBlock(stub.position().getY()),QuartPos.fromBlock(stub.position().getZ()),c.randomState().sampler());
        if(biome.unwrapKey().filter(k->k.location().equals(COURT)).isEmpty()||!c.validBiome().test(biome))return Optional.empty();
        var builder=stub.getPiecesBuilder();
        var pieces=builder.build().pieces();
        if(pieces.size()!=1||!(pieces.get(0) instanceof PoolElementStructurePiece root)
            ||root.getElement().getClass()!=SinglePoolElement.class
            ||!matches(root.getBoundingBox(),root.getPosition(),root.getRotation()))return Optional.empty();
        var p=root.getPosition();
        if(p.getY()<c.heightAccessor().getMinBuildHeight()+8 || p.getY()+15>=c.heightAccessor().getMaxBuildHeight())
            return Optional.empty();
        if(terrain(p,root.getRotation(),(x,z)->generator.getBaseColumn(x,z,c.heightAccessor(),c.randomState()))!=Terrain.CLEAR)
            return Optional.empty();
        var id=canonicalTemplate(root,c.registryAccess());
        if(id.isEmpty())return Optional.empty();
        var template=c.structureTemplateManager().get(id.get());
        if(template.isEmpty()||!authoredFootprint(template.get().save(new CompoundTag()),id.get().equals(GALLERY)))return Optional.empty();
        return Optional.of(new GenerationStub(stub.position(),Either.right(builder)));
    }

    static Optional<ResourceLocation> canonicalTemplate(PoolElementStructurePiece part,net.minecraft.core.RegistryAccess registry) {
        if(part.getElement().getClass()!=SinglePoolElement.class)return Optional.empty();
        var encoded=SinglePoolElement.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE,registry),(SinglePoolElement)part.getElement()).result();
        if(encoded.isEmpty()||!(encoded.get() instanceof CompoundTag row)
            ||!row.getString("processors").equals("minecraft:empty")||!row.getString("projection").equals("rigid"))return Optional.empty();
        var name=row.getString("location");
        if(name.equals(PALACE.toString()))return Optional.of(PALACE);
        if(name.equals(GALLERY.toString()))return Optional.of(GALLERY);
        return Optional.empty();
    }

    // Leaves the original 49-cell placement and natural south terrace untouched.
    private static boolean sidePassage(int x,int z) {
        return x==11&&z>=6&&z<=12
            || z==12&&x>=8&&x<=10;
    }

    // Also reject an overridden template that writes unsupported wings, blocks the
    // central arena, or injects entities. The resource ID alone is not a footprint.
    static boolean authoredFootprint(CompoundTag root) {
        return authoredFootprint(root,false);
    }

    static boolean authoredFootprint(CompoundTag root,boolean gallery) {
        if(root.contains("palettes")||!root.getList("entities",Tag.TAG_COMPOUND).isEmpty())return false;
        var palette=root.getList("palette",Tag.TAG_COMPOUND);
        var blocks=root.getList("blocks",Tag.TAG_COMPOUND);
        if(palette.isEmpty()||blocks.size()<50||blocks.size()>80)return false;
        int floors=0,pillars=0;boolean lamp=false,barrel=false;
        var seen=new HashSet<BlockPos>();
        for(int i=0;i<blocks.size();i++){
            var block=blocks.getCompound(i);var pos=block.getList("pos",Tag.TAG_INT);
            int state=block.getInt("state");
            if(pos.size()!=3||state<0||state>=palette.size())return false;
            int x=pos.getInt(0), y=pos.getInt(1), z=pos.getInt(2);
            if(x<5||x>11||y<0||y>3||z<6||z>12||!seen.add(new BlockPos(x,y,z)))return false;
            String key=palette.getCompound(state).getString("Name");
            if(y==0){
                if(!key.equals("minecraft:smooth_basalt"))return false;
                floors++;
            } else if(sidePassage(x,z)){
                return false;
            } else if(x==6&&y==1&&z==8){
                if(!key.equals("minecraft:sea_lantern"))return false;
                lamp=true;
            } else if(x==5&&y==1&&z==12&&key.equals("minecraft:barrel")){
                String loot=block.getCompound("nbt").getString("LootTable");
                if(!loot.equals("minecraft:chests/stronghold_corridor")
                    &&!loot.equals("riftstrata:chests/wilderness/court"))return false;
                barrel=true;
            } else if(z==6&&y==2&&(x==6||x==7||x==9||x==10)){
                if(!gallery||!key.equals("minecraft:cracked_polished_blackstone_bricks")||block.contains("nbt"))return false;
                pillars++;
            } else if(z!=6||!NORTH_RUBBLE.contains(key)){
                return false;
            }
        }
        return floors==49&&lamp&&barrel&&(!gallery||pillars==4);
    }

    enum Terrain { CLEAR, PAD_UNSUPPORTED, PAD_BLOCKED, TERRACE_BLOCKED }
    static Terrain terrain(BlockPos p,Rotation r,BiFunction<Integer,Integer,NoiseColumn> reader) {
        // All 49 actual floor columns (not proxies on omitted decorative wings).
        int floor=p.getY();
        for(int x=5;x<=11;x++)for(int z=6;z<=12;z++){
            var spot=world(p,r,x,0,z);
            var col=reader.apply(spot.getX(),spot.getZ());
            if(!solid(col,floor)&&!(col.getBlock(floor).isAir()&&solid(col,floor-1)))return Terrain.PAD_UNSUPPORTED;
            for(int y=floor+1;y<=floor+4;y++)if(!col.getBlock(y).isAir())return Terrain.PAD_BLOCKED;
        }
        return terrace(p,r,reader,false) ? Terrain.CLEAR : Terrain.TERRACE_BLOCKED;
    }

    /** Fixed eight rows and two lanes. Only the outer landing may step up once from the last R2 row. */
    static boolean terrace(BlockPos p,Rotation r,BiFunction<Integer,Integer,NoiseColumn> reader,boolean north) {
        final int rows=8, lanes=2, heights=5;
        int floor=p.getY();
        NoiseColumn[][] cols=new NoiseColumn[rows][lanes];
        boolean[][][] safe=new boolean[rows][lanes][heights];
        for(int row=0;row<rows;row++){
            int z=north?5-row:13+row;
            for(int lane=0;lane<lanes;lane++){
                var at=world(p,r,7+lane,0,z);
                cols[row][lane]=reader.apply(at.getX(),at.getZ());
            }
            int limit=row==rows-1 ? 4 : 3;
            for(int a=0;a<=limit;a++){
                if(!footing(cols[row][0],floor+a)||!lastStep(cols,safe,row,0,a,floor))continue;
                for(int b=Math.max(0,a-1);b<=Math.min(limit,a+1);b++){
                    if(!footing(cols[row][1],floor+b)||!lastStep(cols,safe,row,1,b,floor)
                        ||!step(cols[row][0],floor+a,cols[row][1],floor+b))continue;
                    // Both lanes have a real supported shoulder and can cross
                    // safely; a single narrow ledge above void does not admit.
                    safe[row][0][a]=true;
                    safe[row][1][b]=true;
                }
            }
        }
        boolean[][][] seen=new boolean[rows][lanes][heights];
        int[] pending=new int[rows*lanes*heights];
        int head=0,tail=0;
        for(int lane=0;lane<lanes;lane++)for(int h=0;h<heights;h++){
            if(!safe[0][lane][h]||Math.abs(h-1)>1)continue;
            // The exact two authored threshold cells have full headroom. When
            // the natural first step is lower, its rising step still needs space.
            if(h<1&&!cols[0][lane].getBlock(floor+2).isAir())continue;
            seen[0][lane][h]=true;
            pending[tail++]=lane*heights+h;
        }
        while(head<tail){
            int id=pending[head++],row=id/(lanes*heights),lane=(id/heights)%lanes,h=id%heights;
            if(row==rows-1)return true;
            for(int direction=0;direction<3;direction++){
                int a=row+(direction==0?-1:direction==1?1:0);
                int b=direction==2?1-lane:lane;
                if(a<0||a>=rows)continue;
                for(int level=Math.max(0,h-1);level<=Math.min(heights-1,h+1);level++){
                    if(!safe[a][b][level]||seen[a][b][level]
                        ||!step(cols[row][lane],floor+h,cols[a][b],floor+level))continue;
                    seen[a][b][level]=true;
                    pending[tail++]=(a*lanes+b)*heights+level;
                }
            }
        }
        return false;
    }

    private static boolean lastStep(NoiseColumn[][] columns,boolean[][][] safe,int row,int lane,int level,int floor) {
        // A plus-four landing must have a same-lane, supported plus-three
        // predecessor and a reversible one-block transition with extra headroom.
        return level<=3 || (row==7&&level==4&&safe[6][lane][3]
            &&step(columns[6][lane],floor+3,columns[7][lane],floor+4));
    }

    private static boolean step(NoiseColumn a,int ay,NoiseColumn b,int by) {
        if(Math.abs(ay-by)>1)return false;
        if(ay==by)return true;
        // The lower cell must clear the higher foot height's head both ways.
        return (ay<by?a:b).getBlock(Math.max(ay,by)+1).isAir();
    }

    private static boolean footing(NoiseColumn c,int feet){
        return solid(c,feet-1)&&c.getBlock(feet).isAir()&&c.getBlock(feet+1).isAir();
    }
    private static boolean solid(NoiseColumn c,int y){
        var s=c.getBlock(y);
        return s.getFluidState().isEmpty() && (s.is(Blocks.END_STONE)||s.is(Blocks.SMOOTH_BASALT));
    }
    static BlockPos world(BlockPos p,Rotation r,int x,int y,int z){
        return p.offset(StructureTemplate.transform(new BlockPos(x,y,z),Mirror.NONE,r,BlockPos.ZERO));
    }
    static boolean matches(BoundingBox b,BlockPos p,Rotation r){
        var e=BoundingBox.fromCorners(p,world(p,r,16,13,18));
        return b.minX()==e.minX()&&b.maxX()==e.maxX()&&b.minY()==e.minY()&&b.maxY()==e.maxY()
            &&b.minZ()==e.minZ()&&b.maxZ()==e.maxZ();
    }
}
