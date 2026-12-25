package dev.riftstrata.world.ancient;

import dev.riftstrata.world.reshape.*;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.riftstrata.Riftstrata;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.util.RandomSource;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * The one Ancient template has two marked, stair-sized approaches. Use
 * vanilla Jigsaw for its geometry, and reject origins where neither short
 * approach meets the undisturbed mountain. Never inspect a loaded chunk.
 */
public final class AncientWaystationStructure extends Structure {
    public static final Codec<AncientWaystationStructure> CODEC = RecordCodecBuilder.create(i -> i.group(
        settingsCodec(i),
        StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool)
    ).apply(i, AncientWaystationStructure::new));

    private static final DeferredRegister<StructureType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_TYPE, Riftstrata.ID);
    private static final RegistryObject<StructureType<AncientWaystationStructure>> TYPE =
        TYPES.register("ancient_waystation", () -> () -> CODEC);
    private static final int SUBFLOOR = 10;
    private static final int START_Y_OFFSET = -19 - SUBFLOOR;
    private static final int MAX_FROM_CENTER = 40;

    private final Holder<StructureTemplatePool> startPool;

    private AncientWaystationStructure(StructureSettings settings, Holder<StructureTemplatePool> startPool) {
        super(settings);
        this.startPool = startPool;
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext c){return AdaptiveStockSurfaceStructure.stub(nativePlan(c,null));}
    public AdaptiveStockSurfaceStructure.Plan nativePlan(GenerationContext context,ChunkGeneratorStructureState confined){
        if(startPool.unwrapKey().filter(k->k.location().toString().equals("riftstrata:ancient/start")).isEmpty()||startPool.value().size()!=1)return AdaptiveStockSurfaceStructure.Plan.unknown();
        var original=JigsawPlacement.addPieces(context,startPool,Optional.empty(),1,
            new BlockPos(context.chunkPos().getMinBlockX(),START_Y_OFFSET,context.chunkPos().getMinBlockZ()),false,Optional.of(Heightmap.Types.WORLD_SURFACE_WG),MAX_FROM_CENTER);
        if(original.isEmpty())return AdaptiveStockSurfaceStructure.Plan.unknown();
        var stub=original.get();var center=stub.position().above(SUBFLOOR);
        var biome=context.chunkGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(center.getX()),QuartPos.fromBlock(center.getY()),QuartPos.fromBlock(center.getZ()),context.randomState().sampler());
        if(!context.validBiome().test(biome))return AdaptiveStockSurfaceStructure.Plan.absent();
        var pieces=stub.getPiecesBuilder().build().pieces();
        if(pieces.size()!=6||!(pieces.get(0) instanceof PoolElementStructurePiece root)||!hasConnectedLivingRooms(root,pieces))return AdaptiveStockSurfaceStructure.Plan.unknown();
        var ops=net.minecraft.resources.RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE,context.registryAccess());
        var children=new ArrayList<WaystationChild>();
        for(var raw:pieces){
            if(!(raw instanceof PoolElementStructurePiece p)||!(p.getElement() instanceof SinglePoolElement element)||p.getRotation()!=root.getRotation())return AdaptiveStockSurfaceStructure.Plan.unknown();
            var encoded=SinglePoolElement.CODEC.encodeStart(ops,element).result();if(encoded.isEmpty()||!encoded.get().isJsonObject())return AdaptiveStockSurfaceStructure.Plan.unknown();
            var data=encoded.get().getAsJsonObject();if(!data.get("processors").getAsString().equals("minecraft:empty")||!data.get("projection").getAsString().equals("rigid"))return AdaptiveStockSurfaceStructure.Plan.unknown();
            String asset=data.get("location").getAsString();
            if(p==root){if(!asset.equals("riftstrata:ancient/waystation_living_railway"))return AdaptiveStockSurfaceStructure.Plan.unknown();continue;}
            var child=WaystationChild.of(asset);if(child.isEmpty()||asset.equals("riftstrata:ancient/mechanical_yard")||!p.getPosition().equals(world(root,child.get().offset().getX(),child.get().offset().getY(),child.get().offset().getZ())))return AdaptiveStockSurfaceStructure.Plan.unknown();
            var expected=child.get().bounds(root.getPosition(),root.getRotation());var box=p.getBoundingBox();
            if(expected.minX()!=box.minX()||expected.minY()!=box.minY()||expected.minZ()!=box.minZ()||expected.maxX()!=box.maxX()||expected.maxY()!=box.maxY()||expected.maxZ()!=box.maxZ())return AdaptiveStockSurfaceStructure.Plan.unknown();
            children.add(child.get());
        }
        var yard=context.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL).getHolder(YARD_POOL);
        if(yard.isEmpty()||yard.get().value().size()!=1||!(yard.get().value().getRandomTemplate(RandomSource.create(0L)) instanceof SinglePoolElement element))return AdaptiveStockSurfaceStructure.Plan.unknown();
        var encoded=SinglePoolElement.CODEC.encodeStart(ops,element).result();if(encoded.isEmpty()||!encoded.get().isJsonObject())return AdaptiveStockSurfaceStructure.Plan.unknown();
        var data=encoded.get().getAsJsonObject();if(!data.get("location").getAsString().equals("riftstrata:ancient/mechanical_yard")||!data.get("processors").getAsString().equals("minecraft:empty")||!data.get("projection").getAsString().equals("rigid"))return AdaptiveStockSurfaceStructure.Plan.unknown();
        children.add(WaystationChild.of("riftstrata:ancient/mechanical_yard").orElseThrow());
        return AdaptiveBuriedSites.waystation(context,center,root,children,confined);
    }

    private static boolean suitableSubgrade(GenerationContext c, PoolElementStructurePiece root) {
        // Sixteen pre-carver checks inside the bounded, sealed rail cellar.
        // Bad cuts reject the candidate before placement; never cut through
        // lava or turn a sampled cavern into a hanging tunnel. No force-loads.
        for (int x : new int[]{2, 8, 14, 20}) {
            for (int z : new int[]{2, 6, 10, 13}) {
                BlockPos floor = world(root, x, 0, z);
                if (!drySupportedRailColumn(naturalColumn(c, floor), floor.getY())) return false;
            }
        }
        return true;
    }

    static boolean hasConnectedLivingRooms(PoolElementStructurePiece root, List<? extends StructurePiece> pieces) {
        // An unmatched socket would leave a two-block opening in the root.
        // Reject such candidates before any template is placed. Both probes
        // are inside the child volume at opposite ends of the entry line.
        for (int x : new int[]{5, 12, 19}) {
            BlockPos threshold = world(root, x, 2, -1);
            BlockPos interior = world(root, x, 2, -7);
            boolean joined = pieces.stream().anyMatch(piece -> piece != root && piece instanceof PoolElementStructurePiece
                && piece.getBoundingBox().isInside(threshold) && piece.getBoundingBox().isInside(interior));
            if (!joined) return false;
        }
        return true;
    }

    private static boolean suitableLivingRooms(GenerationContext context, PoolElementStructurePiece root) {
        // Nine additional columns, confined to the optional room strip.
        // The coordinates rotate with the root; height is the room height.
        for (int x : new int[]{5, 12, 19}) {
            for (int z : new int[]{-2, -5, -8}) {
                BlockPos floor = world(root, x, 1, z);
                if (!drySupportedColumn(naturalColumn(context, floor), floor.getY(), 5)) return false;
            }
        }
        return true;
    }

    static boolean drySupportedRailColumn(NoiseColumn column, int y) {
        return drySupportedColumn(column, y, SUBFLOOR);
    }

    private static boolean drySupportedColumn(NoiseColumn column, int y, int height) {
        int gap = 0;
        for (int i = -1; i < height; i++) {
            var state = column.getBlock(y+i);
            if (!state.getFluidState().isEmpty() || state.is(Blocks.BEDROCK)
                    || state.is(Blocks.REINFORCED_DEEPSLATE)) return false;
            if (i < 1 && state.isAir()) return false; // Both natural footing layers support the shell.
            if (state.isAir()) {
                if (++gap >= 4) return false;
            } else {
                gap = 0;
            }
        }
        return true;
    }

    private static boolean approach(GenerationContext c, PoolElementStructurePiece root, int nearZ, int farZ, int apronY) {
        // These coordinates are template-local, including after 90/180° turns.
        // At most 2 edges × 2 lanes × 2 columns are sampled per candidate.
        for (int x = 11; x <= 12; x++) {
            BlockPos near = world(root, x, apronY, nearZ);
            BlockPos far = world(root, x, apronY, farZ);
            var closeColumn = naturalColumn(c, near);
            var farColumn = naturalColumn(c, far);
            if (walkable(closeColumn, farColumn, near.getY())) return true;
        }
        return false;
    }

    private static BlockPos world(PoolElementStructurePiece root, int x, int y, int z) {
        return root.getPosition().offset(StructureTemplate.transform(
            new BlockPos(x, y, z), Mirror.NONE, root.getRotation(), BlockPos.ZERO));
    }

    private static NoiseColumn naturalColumn(GenerationContext c, BlockPos pos) {
        return c.chunkGenerator().getBaseColumn(pos.getX(), pos.getZ(), c.heightAccessor(), c.randomState());
    }

    static boolean walkable(NoiseColumn near, NoiseColumn far, int apronY) {
        for (int y = apronY - 1; y <= apronY + 1; y++) {
            if (!footing(near, y)) continue;
            for (int yy = y - 1; yy <= y + 1; yy++) {
                if (footing(far, yy)
                        && (y == yy || (y > yy ? far : near).getBlock(Math.max(y, yy) + 1).isAir())
                        && (y >= apronY || near.getBlock(apronY + 1).isAir())) return true;
            }
        }
        return false;
    }

    private static boolean footing(NoiseColumn column, int feetY) {
        var ground = column.getBlock(feetY - 1);
        return !ground.isAir() && ground.getFluidState().isEmpty()
            && !ground.is(Blocks.POWDER_SNOW) && !ground.is(Blocks.WATER) && !ground.is(Blocks.LAVA)
            && column.getBlock(feetY).isAir() && column.getBlock(feetY + 1).isAir();
    }


    private static final ResourceKey<StructureTemplatePool> YARD_POOL=ResourceKey.create(Registries.TEMPLATE_POOL,new ResourceLocation(Riftstrata.ID,"ancient/mechanical_yard"));
    private static final int[] YARD_X={9,8,10}, YARD_LEVEL={0,1,-1}, YARD_FIELD_LEVEL={0,-1,1,-2,2,-3,3};
    private static final int[][] YARD_STEPS={{1,0},{-1,0},{0,1},{0,-1}};

    /** Optional surface repair area; the accepted original railway is always retained. */
    private static void appendOptionalYard(GenerationContext c,PoolElementStructurePiece root,StructurePiecesBuilder builder,List<? extends StructurePiece> pieces,BlockPos center){
        var held=c.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL).getHolder(YARD_POOL);
        if(held.isEmpty()||held.get().value().size()!=1||!yardAvoids(c))return;
        var element=held.get().value().getRandomTemplate(RandomSource.create(0L));
        if(!(element instanceof SinglePoolElement)||element.getProjection()!=StructureTemplatePool.Projection.RIGID)return;
        var cache=new HashMap<Long,NoiseColumn>();
        for(int side:new int[]{1,-1}){
            int apron=side>0?17+SUBFLOOR:22+SUBFLOOR, near=side>0?15:-1, far=side>0?16:-2, z0=side>0?17:-7;
            if(!approach(c,root,near,far,apron))continue;
            for(int x0:YARD_X)for(int delta:YARD_LEVEL){
                int localFoot=apron+delta;
                BlockPos origin=world(root,x0,localFoot-2,z0);int foot=origin.getY()+2;
                if(foot<=c.chunkGenerator().getSeaLevel()||foot-4<c.heightAccessor().getMinBuildHeight()||foot+7>=c.heightAccessor().getMaxBuildHeight())continue;
                var bounds=element.getBoundingBox(c.structureTemplateManager(),origin,root.getRotation());
                if(bounds.getXSpan()!=5||bounds.getYSpan()!=3||bounds.getZSpan()!=5
                        ||Math.max(Math.abs(bounds.minX()-center.getX()),Math.abs(bounds.maxX()-center.getX()))>MAX_FROM_CENTER
                        ||Math.max(Math.abs(bounds.minZ()-center.getZ()),Math.abs(bounds.maxZ()-center.getZ()))>MAX_FROM_CENTER
                        ||pieces.stream().anyMatch(piece->piece.getBoundingBox().intersects(bounds)))continue;
                if(!yardGround(c,root,localFoot,x0,z0,cache)
                        ||!yardApproach(c,root,apron,localFoot,x0,near,far,cache)
                        ||!yardOpenField(c,root,localFoot,x0,z0,side,cache))continue;
                builder.addPiece(new PoolElementStructurePiece(c.structureTemplateManager(),element,origin,element.getGroundLevelDelta(),root.getRotation(),bounds));
                return;
            }
        }
    }
    private static NoiseColumn yardColumn(GenerationContext c,PoolElementStructurePiece root,int x,int z,Map<Long,NoiseColumn> cache){
        var p=world(root,x,0,z);long key=((long)p.getX()<<32)|Integer.toUnsignedLong(p.getZ());
        return cache.computeIfAbsent(key,ignored->naturalColumn(c,p));
    }
    private static boolean yardStable(net.minecraft.world.level.block.state.BlockState s,BlockPos p){
        return !(s.getBlock() instanceof FallingBlock)&&!s.is(Blocks.POWDER_SNOW)&&!s.is(Blocks.BEDROCK)
                &&!s.is(Blocks.REINFORCED_DEEPSLATE)&&s.getFluidState().isEmpty()
                &&s.isFaceSturdy(EmptyBlockGetter.INSTANCE,p,Direction.UP)&&s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,p);
    }
    private static boolean yardGround(GenerationContext c,PoolElementStructurePiece root,int localFoot,int x0,int z0,Map<Long,NoiseColumn> cache){
        int foot=root.getPosition().getY()+localFoot;
        for(int x=x0;x<x0+5;x++)for(int z=z0;z<z0+5;z++){
            var p=world(root,x,0,z);var q=yardColumn(c,root,x,z,cache);
            if(!yardStable(q.getBlock(foot-3),p.atY(foot-3)))return false;
            for(int y=foot-2;y<foot;y++)if(!q.getBlock(y).isAir()&&!yardStable(q.getBlock(y),p.atY(y)))return false;
            for(int y=foot;y<foot+4;y++)if(!q.getBlock(y).isAir())return false;
        }
        return true;
    }
    private static boolean yardStand(NoiseColumn q,BlockPos p,int foot){
        if(!yardStable(q.getBlock(foot-1),p.atY(foot-1)))return false;
        for(int i=0;i<4;i++)if(!q.getBlock(foot+i).isAir())return false;
        return true;
    }
    private static boolean yardApproach(GenerationContext c,PoolElementStructurePiece root,int apron,int localFoot,int x0,int near,int far,Map<Long,NoiseColumn> cache){
        int start=root.getPosition().getY()+apron,foot=root.getPosition().getY()+localFoot;
        for(int x=11;x<=12;x++)if(x>=x0&&x<x0+5){
            var p=world(root,x,0,near);var q=world(root,x,0,far);var a=yardColumn(c,root,x,near,cache);var b=yardColumn(c,root,x,far,cache);
            for(int n=start-1;n<=start+1;n++)if(yardStand(a,p,n))for(int f=n-1;f<=n+1;f++)
                if(Math.abs(f-foot)<=1&&yardStand(b,q,f)
                    &&(n==f||(n<f?a:b).getBlock(Math.max(n,f)+1).isAir())
                    &&(n>=start||a.getBlock(start+1).isAir())&&(f>=foot||b.getBlock(foot+1).isAir()))return true;
        }
        return false;
    }
    private static boolean yardOpenField(GenerationContext c,PoolElementStructurePiece root,int localFoot,int x0,int z0,int side,Map<Long,NoiseColumn> cache){
        int foot=root.getPosition().getY()+localFoot,mid=x0+2,first=side>0?z0+5:z0-1;
        int[][] h=new int[9][8];
        for(int i=0;i<9;i++)for(int j=0;j<8;j++){
            int x=mid-4+i,z=first+side*j;var p=world(root,x,0,z);var q=yardColumn(c,root,x,z,cache);h[i][j]=Integer.MIN_VALUE;
            for(int d:YARD_FIELD_LEVEL)if(yardStand(q,p,foot+d)){h[i][j]=foot+d;break;}
        }
        // The original worm summons seven blocks out from the lamp center.
        if(h[4][4]==Integer.MIN_VALUE)return false;
        boolean[][] seen=new boolean[9][8];var queue=new ArrayDeque<int[]>();queue.add(new int[]{4,4});seen[4][4]=true;
        int count=0,minI=8,maxI=0,minJ=7,maxJ=0,padLinks=0;boolean left=false,right=false,outward=false;
        while(!queue.isEmpty()){
            var at=queue.removeFirst();int i=at[0],j=at[1],y=h[i][j],x=mid-4+i,z=first+side*j;
            count++;minI=Math.min(minI,i);maxI=Math.max(maxI,i);minJ=Math.min(minJ,j);maxJ=Math.max(maxJ,j);
            if(j==0&&i>=2&&i<=6&&Math.abs(y-foot)<=1){
                var q=yardColumn(c,root,x,z,cache);if(y>=foot||q.getBlock(foot+1).isAir())padLinks++;
            }
            if(i==0&&!left)left=yardEscape(c,root,x-1,z,y,cache);
            if(i==8&&!right)right=yardEscape(c,root,x+1,z,y,cache);
            if(j==7&&!outward)outward=yardEscape(c,root,x,z+side,y,cache);
            for(int[] d:YARD_STEPS){
                int a=i+d[0],b=j+d[1];
                if(a<0||a>=9||b<0||b>=8||seen[a][b]||h[a][b]==Integer.MIN_VALUE||Math.abs(h[a][b]-y)>1)continue;
                seen[a][b]=true;queue.addLast(new int[]{a,b});
            }
        }
        int escapes=(left?1:0)+(right?1:0)+(outward?1:0);
        return count>=56&&maxI-minI>=6&&maxJ-minJ>=6&&padLinks>=2&&escapes>=2;
    }
    private static boolean yardEscape(GenerationContext c,PoolElementStructurePiece root,int x,int z,int y,Map<Long,NoiseColumn> cache){
        var p=world(root,x,0,z);var q=yardColumn(c,root,x,z,cache);
        for(int d:YARD_LEVEL)if(yardStand(q,p,y+d))return true;
        return false;
    }
    private static boolean yardAvoids(GenerationContext c){
        var reg=c.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        return yardAvoids(c,reg,"minecraft",Map.of("ancient_cities",8,"villages",4,"pillager_outposts",3),false)
                &&yardAvoids(c,reg,"riftstrata",Map.of("ancient_watchtowers",2,"abandoned_farm",2,"shallow_supply",2,"far_rift_gate",2,"long_night_villages",4,"shallow_library",3),true);
    }
    private static boolean yardAvoids(GenerationContext c,net.minecraft.core.Registry<StructureSet> reg,String ns,Map<String,Integer> keys,boolean optional){
        int x=c.chunkPos().x,z=c.chunkPos().z; // conservatively include the adjacent child
        for(var e:keys.entrySet()){
            var held=reg.getHolder(ResourceKey.create(Registries.STRUCTURE_SET,new ResourceLocation(ns,e.getKey())));
            if(held.isEmpty()&&optional)continue;
            if(held.isEmpty()||!(held.get().value().placement() instanceof RandomSpreadStructurePlacement p))return false;
            int d=e.getValue()+2;
            for(int gx=Math.floorDiv(x-d,p.spacing());gx<=Math.floorDiv(x+d,p.spacing());gx++)for(int gz=Math.floorDiv(z-d,p.spacing());gz<=Math.floorDiv(z+d,p.spacing());gz++){
                var q=p.getPotentialStructureChunk(c.seed(),gx*p.spacing(),gz*p.spacing());
                if(Math.abs(q.x-x)<=d&&Math.abs(q.z-z)<=d)return false;
            }
        }
        return true;
    }
    @Override
    public StructureType<?> type() {
        return TYPE.get();
    }
}
