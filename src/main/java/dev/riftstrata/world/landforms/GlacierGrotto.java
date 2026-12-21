package dev.riftstrata.world.landforms;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Open ice alcove. The natural cavern outside is deliberately left open. */
@Mod.EventBusSubscriber(modid = "riftstrata", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class GlacierGrotto extends Feature<NoneFeatureConfiguration> {
    record P(int x,int y,int z) {
        P add(int a,int b,int c){return new P(x+a,y+b,z+c);}
        P high(int h){return add(0,h,0);}
    }
    private static final P[] DECK={new P(0,2,2),new P(0,2,3),new P(0,2,4),
        new P(1,2,2),new P(1,2,3),new P(1,2,4),new P(2,2,2),new P(2,2,4),new P(3,2,2),new P(3,2,4)};
    private static final P[] CUT={new P(0,3,4),new P(1,3,4),new P(2,3,4)};
    private static final P[] INLAY={new P(0,2,5),new P(1,2,5)};
    private static final P[][] WAYS={{new P(3,2,2),new P(4,1,2),new P(5,1,2)},
        {new P(3,2,4),new P(4,2,4),new P(5,2,4)}};
    private static final int[][] A={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
    GlacierGrotto(){super(NoneFeatureConfiguration.CODEC);}
    @SubscribeEvent
    public static void registerType(RegisterEvent event){
        event.register(Registries.FEATURE,new ResourceLocation("riftstrata","glacier_grotto"),GlacierGrotto::new);
    }
    interface View {
        BlockState state(BlockPos p);
        boolean full(BlockPos p,BlockState s);
        boolean cold(BlockPos p);
        boolean canWrite(BlockPos p);
    }
    interface Editor {
        BlockState state(BlockPos p);
        boolean set(BlockPos p, BlockState s);
    }
    record Draft(Map<BlockPos,BlockState> before,Map<BlockPos,BlockState> writes,int inspected) {}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        if(!(ctx.level() instanceof WorldGenRegion l)||!Level.OVERWORLD.equals(l.getLevel().dimension()))return false;
        var o=ctx.origin();var c=l.getCenter();
        if(c.x!=(o.getX()>>4)||c.z!=(o.getZ()>>4)||o.getY()<-42||o.getY()>34
            ||o.getY()-1<l.getMinBuildHeight()||o.getY()+8>=l.getMaxBuildHeight()||!cold(l,o))return false;
        var chunk=l.getChunk(c.x,c.z);
        if(chunk.isUpgrading()||chunk.isOldNoiseGeneration()||!chunk.getAllStarts().isEmpty()||!chunk.getAllReferences().isEmpty())return false;
        // Same admitted centre, four finite turns, never search adjacent chunks or heights.
        var view=new View(){
            public BlockState state(BlockPos p){return l.getBlockState(p);}
            public boolean full(BlockPos p,BlockState s){return s.isCollisionShapeFullBlock(l,p);}
            public boolean cold(BlockPos p){return GlacierGrotto.cold(l,p);}
            public boolean canWrite(BlockPos p){return l.ensureCanWrite(p);}
        };
        var editor=new Editor(){
            public BlockState state(BlockPos p){return l.getBlockState(p);}
            public boolean set(BlockPos p,BlockState s){return l.setBlock(p,s,2);}
        };
        for(int d=0;d<4;d++){
            var draft=plan(view,o,d);
            if(draft!=null)return apply(editor,draft);
        }
        return false;
    }
    private static BlockPos at(BlockPos o,P p,int d){
        return switch(d){
            case 1->o.offset(-p.z,p.y,p.x);case 2->o.offset(-p.x,p.y,-p.z);
            case 3->o.offset(p.z,p.y,-p.x);default->o.offset(p.x,p.y,p.z);
        };
    }
    static Draft plan(View l,BlockPos o,int d){
        if(d<0||d>3)return null;
        var writes=new LinkedHashMap<P,BlockState>();
        for(var p:CUT)writes.put(p,Blocks.CAVE_AIR.defaultBlockState());
        writes.put(INLAY[0],Blocks.PACKED_ICE.defaultBlockState());
        writes.put(INLAY[1],Blocks.BLUE_ICE.defaultBlockState());
        var walk=new LinkedHashSet<P>(List.of(DECK));
        walk.addAll(List.of(WAYS[0]));walk.addAll(List.of(WAYS[1]));
        var collar=new LinkedHashSet<P>();
        for(var p:walk){
            for(int h=-2;h<=3;h++)collar.add(p.high(h));
            for(var v:A)if(v[1]==0)for(int h=-1;h<=2;h++)collar.add(p.add(v[0],h,v[2]));
        }
        for(var p:writes.keySet()){
            collar.add(p);for(var v:A)collar.add(p.add(v[0],v[1],v[2]));
            for(int h=1;h<=3;h++)collar.add(p.high(h));
        }
        if(collar.size()>200)return null;
        for(var p:collar){
            var q=at(o,p,d);
            if((q.getX()>>4)!=(o.getX()>>4)||(q.getZ()>>4)!=(o.getZ()>>4))return null;
        }
        var before=new LinkedHashMap<P,BlockState>();
        for(var p:collar){
            var q=at(o,p,d);var s=l.state(q);
            // Unknown, waterlogged, unstable or attached states fail before changing anything.
            if(!safe(s)||!s.isAir()&&!l.full(q,s))return null;
            before.put(p,s);
        }
        for(var p:writes.keySet()){
            if(!stone(before.get(p))||stand(before,p.high(1))||!l.canWrite(at(o,p,d)))return null;
        }
        var after=new LinkedHashMap<P,BlockState>(before);after.putAll(writes);
        for(var p:DECK)if(!stand(after,p))return null;
        for(var way:WAYS){
            for(var p:way)if(!stand(before,p)||!stand(after,p)||!l.cold(at(o,p,d)))return null;
            if(!step(before,way[0],way[1])||!step(before,way[1],way[2])
                ||!step(after,way[0],way[1])||!step(after,way[1],way[2]))return null;
        }
        if(!l.cold(at(o,new P(0,2,4),d)))return null;
        // Every old route retains its feet/head air and supports: edits only open
        // headroom or replace dry full walls, never any old natural support.
        var saved=new LinkedHashMap<BlockPos,BlockState>();
        var target=new LinkedHashMap<BlockPos,BlockState>();
        for(var e:writes.entrySet()){
            var at=at(o,e.getKey(),d);
            saved.put(at,before.get(e.getKey()));
            target.put(at,e.getValue());
        }
        return new Draft(Collections.unmodifiableMap(saved),Collections.unmodifiableMap(target),collar.size());
    }
    static boolean apply(Editor e,Draft d){
        // Repeat snapshot equality for every target before the first edit.
        for(var s:d.before.entrySet())if(!e.state(s.getKey()).equals(s.getValue()))return false;
        var written=new ArrayList<BlockPos>(5);
        for(var change:d.writes.entrySet()){
            var p=change.getKey();
            if(!e.state(p).equals(d.before.get(p))||!e.set(p,change.getValue())){
                if(!e.state(p).equals(d.before.get(p)))written.add(p);
                Collections.reverse(written);
                for(var undo:written)
                    if(!e.set(undo,d.before.get(undo)))
                        throw new IllegalStateException("Glacier grotto rollback could not restore a natural wall");
                return false;
            }
            written.add(p);
        }
        return true;
    }
    private static boolean cold(WorldGenRegion l,BlockPos p){
        var b=l.getBiome(p);return b.is(Biomes.FROZEN_PEAKS)||b.is(Biomes.SNOWY_SLOPES);
    }
    private static boolean air(BlockState s){return s!=null&&s.isAir()&&s.getFluidState().isEmpty();}
    private static boolean stand(Map<P,BlockState> m,P p){
        var f=m.get(p.high(-1));return safe(f)&&!f.isAir()&&air(m.get(p))&&air(m.get(p.high(1)));
    }
    private static boolean step(Map<P,BlockState> m,P p,P q){
        if(Math.abs(p.x-q.x)+Math.abs(p.z-q.z)!=1||Math.abs(p.y-q.y)>1)return false;
        return p.y==q.y||air(m.get((p.y<q.y?p:q).high(2)));
    }
    private static boolean stone(BlockState s){
        return s!=null&&s.getFluidState().isEmpty()&&(s.is(Blocks.DEEPSLATE)||s.is(Blocks.STONE)||s.is(Blocks.TUFF)
            ||s.is(Blocks.ANDESITE)||s.is(Blocks.GRANITE)||s.is(Blocks.DIORITE));
    }
    private static boolean safe(BlockState s){
        return s!=null&&s.getFluidState().isEmpty()&&(s.isAir()||stone(s)||s.is(Blocks.COPPER_ORE)
            ||s.is(Blocks.DEEPSLATE_COPPER_ORE)||s.is(Blocks.IRON_ORE)||s.is(Blocks.DEEPSLATE_IRON_ORE)
            ||s.is(Blocks.REDSTONE_ORE)||s.is(Blocks.DEEPSLATE_REDSTONE_ORE)||s.is(Blocks.PACKED_ICE)||s.is(Blocks.BLUE_ICE));
    }
}
