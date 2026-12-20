package dev.riftstrata.boss.skywhale;

import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("riftstrata")
@PrefixGameTestTemplate(false)
public final class WhaleSurfaceRearFixture {
    private static final String TEMPLATE="polish_synthetic_empty";
    private static final String[] BIOMES={"sky_isles","starlit_woods","void_wastes","shattered_court"};
    private static final Block[] SURFACES={Blocks.END_STONE,Blocks.MOSS_BLOCK,Blocks.COBBLED_DEEPSLATE,Blocks.SMOOTH_BASALT};
    private static final ResourceKey<Level> FAR=ResourceKey.create(Registries.DIMENSION,new ResourceLocation("riftstrata","far_rift"));
    private static ServerLevel far(GameTestHelper h){
        var level=h.getLevel().getServer().getLevel(FAR);
        h.assertTrue(level!=null,"real registered Far Rift level is missing");return level;
    }
    private static void set(GameTestHelper h,ServerLevel level,BlockPos p,BlockState s){
        h.assertTrue(!level.isOutsideBuildHeight(p),"fixture position is outside actual build height");
        if(level.getBlockState(p)!=s)h.assertTrue(level.setBlock(p,s,3),"fixture block placement failed");
        h.assertTrue(level.getBlockState(p)==s,"wrong block after fixture placement");
    }

    @GameTest(template=TEMPLATE,timeoutTicks=100)
    public static void fourSurfacePredicateAndExactBoundaries(GameTestHelper h){
        var level=far(h);var site=new BlockPos(-20,112,-20);
        level.getChunkAt(site);
        var original=new java.util.HashMap<BlockPos,BlockState>();
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)for(int y=-1;y<=1;y++){
            var p=site.offset(x,y,z);original.put(p,level.getBlockState(p));
        }
        try{
            for(Block surface:SURFACES){
                for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
                    var floor=site.offset(x,-1,z);
                    set(h,level,floor,surface.defaultBlockState());
                    set(h,level,floor.above(),Blocks.AIR.defaultBlockState());
                    set(h,level,floor.above(2),Blocks.AIR.defaultBlockState());
                }
                h.assertTrue(SkyWhaleContent.usableGround(level,site),"exact 7x7 clear native surface rejected: "+surface);
                var corner=site.offset(3,-1,3);
                set(h,level,corner,Blocks.AIR.defaultBlockState());
                h.assertTrue(!SkyWhaleContent.usableGround(level,site),"accepted a missing corner");
                set(h,level,corner,surface.defaultBlockState());
                set(h,level,corner.above(2),Blocks.BARRIER.defaultBlockState());
                h.assertTrue(!SkyWhaleContent.usableGround(level,site),"accepted blocked headroom");
                set(h,level,corner.above(2),Blocks.AIR.defaultBlockState());
                set(h,level,corner,Blocks.SAND.defaultBlockState());
                h.assertTrue(!SkyWhaleContent.usableGround(level,site),"accepted unsupported material");
            }
            h.assertTrue(!SkyWhaleContent.usableGround(level,new BlockPos(-20,level.getMinBuildHeight(),-20)),
                "accepted lower build boundary");
            var remote=new BlockPos(30000,112,30000);
            h.assertTrue(!level.hasChunkAt(remote),"fixture remote chunk unexpectedly loaded");
            h.assertTrue(!SkyWhaleContent.usableGround(level,remote)&&!level.hasChunkAt(remote),
                "remote chunk should not be loaded by footing guard");
        }finally{original.forEach((p,s)->level.setBlock(p,s,3));}
        h.succeed();
    }

    // Read-only sampling of actual generated ground. This bounded GameTest must not
    // relabel a synthetic platform as a natural site or treat a missing hit as success.
    @GameTest(template=TEMPLATE,timeoutTicks=130)
    public static void generatedFarRiftSurfaceProbe(GameTestHelper h){
        var l=far(h);var log=com.mojang.logging.LogUtils.getLogger();
        int materialHits=0;
        var missing=new java.util.ArrayList<String>();
        for(int i=0;i<BIOMES.length;i++){
            ResourceKey<Biome> key=ResourceKey.create(Registries.BIOME,new ResourceLocation("riftstrata","far_rift_"+BIOMES[i]));
            var point=l.findClosestBiome3d(b->b.is(key),new BlockPos(0,72,0),1536,32,16);
            if(point==null){missing.add(BIOMES[i]+":no biome in radius");continue;}
            var at=point.getFirst();
            // Fixed local sample; at most a 3x3 set of distinct chunk centers per biome.
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)l.getChunkAt(at.offset(x*16,0,z*16));
            BlockPos material=null,flat=null;
            for(int x=-12;x<=12;x++)for(int z=-12;z<=12;z++){
                var foot=l.getHeightmapPos(Heightmap.Types.WORLD_SURFACE,at.offset(x,0,z));
                if(l.isOutsideBuildHeight(foot)||!l.getBiome(foot.below()).is(key)||!l.getBlockState(foot.below()).is(SURFACES[i]))continue;
                if(material==null)material=foot;
                if(l.canSeeSky(foot)&&SkyWhaleContent.usableGround(l,foot)&&flat==null)flat=foot;
            }
            if(material==null)missing.add(BIOMES[i]+":no matching surface in local read");
            else materialHits++;
            log.info("Whale natural fixture biome={} anchor={} naturalMaterial={} naturallyFlat7x7={}",BIOMES[i],at,material,flat);
        }
        h.assertTrue(materialHits==4,"natural surface reachability remains incomplete in bounded seed0 sample: "+missing);
        // Flat-footing coordinates are observation only, separately printed; no claim
        // about ritual availability in a biome without a naturallyFlat7x7 hit.
        h.succeed();
    }

    public static final class Beep {
        final ServerLevel level; final Vec3 site; int count;
        Beep(ServerLevel level,Vec3 site){this.level=level;this.site=site;}
        @SubscribeEvent
        public void play(PlayLevelSoundEvent.AtPosition event){
            if(event.getLevel()==level&&event.getSound()!=null&&event.getSound().value()==SoundEvents.AMETHYST_BLOCK_CHIME
                &&event.getPosition().distanceToSqr(site)<.01)count++;
        }
    }
    private record Trial(float loss,int beeps,boolean hurt) {}
    private static Trial trial(GameTestHelper h,boolean recovering,boolean rear,boolean immune,boolean low) throws Exception {
        var level=h.getLevel();
        var whale=h.spawn(SkyWhaleContent.WHALE.get(),new BlockPos(2,3,2));
        var pig=h.spawn(EntityType.PIG,new BlockPos(5,3,2));
        whale.setNoAi(true);whale.setNoGravity(true);pig.setNoAi(true);pig.setNoGravity(true);
        whale.setYRot(0);whale.setXRot(0); whale.setInvulnerable(immune);
        pig.moveTo(whale.getX(),whale.getY()+(low?-2:1),whale.getZ()+(rear?-4:4),0,0);
        var action=SkyWhale.class.getDeclaredMethod("action",int.class);action.setAccessible(true);
        var phase=SkyWhale.class.getDeclaredField(recovering?"RECOVER":"CRUISE");phase.setAccessible(true);
        action.invoke(whale,phase.getInt(null));
        h.assertTrue(whale.weakPointOpen()==recovering,"unexpected production recovery state");
        var watch=new Beep(level,whale.position()); MinecraftForge.EVENT_BUS.register(watch);
        try{
            float before=whale.getHealth();
            boolean applied=whale.hurt(whale.damageSources().mobAttack(pig),10);
            return new Trial(before-whale.getHealth(),watch.count,applied);
        }finally{
            MinecraftForge.EVENT_BUS.unregister(watch); whale.discard();pig.discard();
        }
    }

    @GameTest(template=TEMPLATE,timeoutTicks=70)
    public static void genuineDamageAndSoundFeedback(GameTestHelper h)throws Exception{
        Trial front=trial(h,true,false,false,false),rear=trial(h,true,true,false,false);
        Trial denied=trial(h,true,true,true,false),closed=trial(h,false,true,false,false);
        Trial low=trial(h,true,true,false,true);
        h.assertTrue(front.hurt()&&rear.hurt()&&rear.loss()>front.loss(),"native recovery rear bonus is missing");
        h.assertTrue(front.beeps()==0&&denied.loss()==0&&denied.beeps()==0&&closed.beeps()==0&&low.beeps()==0,
            "false rear feedback: front, rejected, closed, or low hit");
        h.assertTrue(rear.beeps()==1,"real HP loss at the recovering rear emitted no single native amethyst chime");
        // This fixture observes a real server sound event and HP; no player connection
        // is present, so actual particle packet delivery and audiovisual play remain separate.
        h.succeed();
    }
}
