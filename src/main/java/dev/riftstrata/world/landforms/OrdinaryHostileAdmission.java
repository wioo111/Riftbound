package dev.riftstrata.world.landforms;

import dev.riftstrata.Riftstrata;
import java.lang.invoke.MethodType;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.EventBus;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.IEventBusInvokeDispatcher;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Four ordinary vanilla species compete for the existing native monster slots.
 * A lower weighted draw alone cannot reduce their absolute occupancy because
 * the native spawner retries until the shared category cap fills. This gate
 * limits only proven ordinary NATURAL births; nothing already present is removed.
 * Forge's native group sizes, rare vanilla species and structure/spawner/event
 * paths retain their original rules. */
@Mod.EventBusSubscriber(modid=Riftstrata.ID)
public final class OrdinaryHostileAdmission {
    private OrdinaryHostileAdmission(){}
    private static final ResourceLocation MODIFIER=new ResourceLocation(Riftstrata.ID,"ordinary_hostile_weights");
    private static final int LIMIT=24,SURFACE_LIMIT=5,UNDERGROUND_LIMIT=19,TTL=20;
    private static final Heightmap.Types FLOOR=Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
    private enum Layer{SURFACE,UNDERGROUND,UNKNOWN}
    private static final int RADIUS=MobCategory.MONSTER.getDespawnDistance();
    private static final double RADIUS_SQR=(double)RADIUS*RADIUS,MOVE_SQR=64D;

    // Native PotentialSpawns copies the list but retains each SpawnerData
    // object. In pinned Forge the actual candidate membership query at its
    // position immediately precedes SpawnPlacementCheck. Consume once, and
    // fail open if another source/list/position/reason does not prove identity.
    private record Source(WeakReference<ServerLevel> level,BlockPos pos,long at,int types,
                          List<MobSpawnSettings.SpawnerData> liveRows){}
    // Pinned native call-site proof by adjacent declaring classes and JVM
    // descriptors, independent of remapped/obfuscated method names. Accept
    // only the actual membership query (not the earlier weighted draw), then
    // the actual immediately following native placement path. A third-party
    // direct or nested event cannot consume stale proof into a denial.
    private record Frame(Class<?> owner,MethodType type){}
    private static final StackWalker WALKER=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static final Frame DISPATCH=new Frame(EventBus.class,MethodType.methodType(boolean.class,Event.class,IEventBusInvokeDispatcher.class));
    private static final Frame POST=new Frame(EventBus.class,MethodType.methodType(boolean.class,Event.class));
    private static final Frame VALID_POSITION=new Frame(NaturalSpawner.class,MethodType.methodType(boolean.class,
            ServerLevel.class,MobCategory.class,StructureManager.class,ChunkGenerator.class,
            MobSpawnSettings.SpawnerData.class,BlockPos.MutableBlockPos.class,double.class));
    private static final Frame[] MEMBER_PATH={
        new Frame(ForgeEventFactory.class,MethodType.methodType(WeightedRandomList.class,
            LevelAccessor.class,MobCategory.class,BlockPos.class,WeightedRandomList.class)),
        new Frame(NaturalSpawner.class,MethodType.methodType(WeightedRandomList.class,
            ServerLevel.class,StructureManager.class,ChunkGenerator.class,MobCategory.class,BlockPos.class,Holder.class)),
        new Frame(NaturalSpawner.class,MethodType.methodType(boolean.class,
            ServerLevel.class,StructureManager.class,ChunkGenerator.class,MobCategory.class,MobSpawnSettings.SpawnerData.class,BlockPos.class)),
        VALID_POSITION};
    private static final Frame[] PLACEMENT_PATH={
        new Frame(ForgeEventFactory.class,MethodType.methodType(boolean.class,EntityType.class,ServerLevelAccessor.class,
            MobSpawnType.class,BlockPos.class,RandomSource.class,boolean.class)),
        new Frame(SpawnPlacements.class,MethodType.methodType(boolean.class,EntityType.class,ServerLevelAccessor.class,
            MobSpawnType.class,BlockPos.class,RandomSource.class)),VALID_POSITION};
    private static boolean matches(StackWalker.StackFrame frame,Frame expected){
        return frame.getDeclaringClass()==expected.owner()&&frame.getMethodType().equals(expected.type());
    }
    private static boolean nativePath(Frame[] expected){
        return WALKER.walk(stream->{
            var it=stream.limit(32).iterator();
            while(it.hasNext()){
                var frame=it.next();
                if(frame.getDeclaringClass()!=EventBus.class)continue;
                // Forge EventBus 6.0.5: the nearest actual two-arg dispatcher
                // is called by one-arg post, then immediately by the factory.
                // A direct nested post must fail here, even if a legitimate
                // outer ForgeFactory/native placement remains deeper down.
                if(!matches(frame,DISPATCH)||!it.hasNext()||!matches(it.next(),POST))return false;
                for(var wanted:expected)if(!it.hasNext()||!matches(it.next(),wanted))return false;
                return true;
            }
            return false;
        });
    }
    private static final ThreadLocal<Source> SOURCE=new ThreadLocal<>();
    private static final ThreadLocal<Map<ServerPlayer,Stock>> STOCK=ThreadLocal.withInitial(WeakHashMap::new);
    private static final class Stock {
        final WeakReference<ServerLevel> level;final Vec3 origin;final long at;
        int count,surface,underground;boolean layersKnown;
        Stock(ServerLevel level,Vec3 origin,long at,int count,boolean layersKnown){
            this.level=new WeakReference<>(level);this.origin=origin;this.at=at;this.count=count;this.layersKnown=layersKnown;
        }
        boolean full(Layer layer){
            return count>=LIMIT||layersKnown&&(layer==Layer.SURFACE&&surface>=SURFACE_LIMIT
                    ||layer==Layer.UNDERGROUND&&underground>=UNDERGROUND_LIMIT);
        }
        void reserve(Layer layer){
            count++;
            if(layer==Layer.UNKNOWN)layersKnown=false;
            else if(layersKnown){if(layer==Layer.SURFACE)surface++;else underground++;}
        }
        boolean current(ServerLevel world,ServerPlayer player,long now){
            return level.get()==world&&now>=at&&now-at<TTL&&origin.distanceToSqr(player.position())<MOVE_SQR;
        }
    }
    private static int bit(EntityType<?> t){
        if(t==EntityType.ZOMBIE)return 1;if(t==EntityType.SKELETON)return 2;
        if(t==EntityType.SPIDER)return 4;if(t==EntityType.CREEPER)return 8;return 0;
    }
    public static boolean enabled(ServerLevel l){
        // Test control and user/data-pack replacements must not silently
        // retain this production gate after the exact modifier is disabled.
        try{
            return l.registryAccess().registry(ForgeRegistries.Keys.BIOME_MODIFIERS)
                .map(registry->registry.get(MODIFIER) instanceof OrdinaryHostileWeights).orElse(false);
        }catch(RuntimeException unknown){return false;}
    }
    private static boolean eligible(ServerLevel l){
        return l.getServer().isSameThread()&&l.dimension().equals(Level.OVERWORLD)
            &&l.getDifficulty()!=Difficulty.PEACEFUL&&l.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
    }
    private static boolean loaded(ServerLevel l,BlockPos p){return l.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null;}
    private static boolean standardOverworld(ServerLevel l){
        var generator=l.getChunkSource().getGenerator();
        if(generator.getClass()!=NoiseBasedChunkGenerator.class)return false;
        var settings=((NoiseBasedChunkGenerator)generator).generatorSettings();
        return settings.is(NoiseGeneratorSettings.OVERWORLD)||settings.is(NoiseGeneratorSettings.LARGE_BIOMES)
                ||settings.is(NoiseGeneratorSettings.AMPLIFIED);
    }
    private static Layer layer(ServerLevel l,BlockPos p){
        int x=p.getX(),z=p.getZ();
        // Same inclusive native Level.getHeight semantics as the independent
        // observer: ChunkAccess.getHeight = firstAvailable - 1, Level adds 1.
        // Refuse any missing FULL heightmap BEFORE reading: native getHeight
        // would otherwise prime it by calculating terrain.
        if(x< -30_000_000||x>=30_000_000||z< -30_000_000||z>=30_000_000)return Layer.UNKNOWN;
        var chunk=l.getChunkSource().getChunkNow(x>>4,z>>4);
        if(chunk==null||!chunk.hasPrimedHeightmap(FLOOR))return Layer.UNKNOWN;
        int top=chunk.getHeight(FLOOR,x&15,z&15)+1;
        return p.getY()>=top-2?Layer.SURFACE:Layer.UNDERGROUND;
    }
    private static int exactTypes(List<MobSpawnSettings.SpawnerData> actual,List<MobSpawnSettings.SpawnerData> biome){
        if(actual.size()!=biome.size())return 0;
        int mask=0;
        for(int i=0;i<biome.size();i++){
            var row=actual.get(i);
            if(row!=biome.get(i))return 0; // never guess an equal-looking override row into a biome source
            mask|=bit(row.type);
        }
        return mask;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void potential(LevelEvent.PotentialSpawns e){
        SOURCE.remove(); // even an unrelated category or unknown source invalidates an old witness
        if(e.getMobCategory()!=MobCategory.MONSTER||!(e.getLevel() instanceof ServerLevel l)||!eligible(l))return;
        try{
            var p=e.getPos();
            if(!loaded(l,p)||!enabled(l))return;
            var biome=l.getBiome(p);
            if(!OrdinaryHostileWeights.targets(biome))return;
            var live=e.getSpawnerDataList();
            int types=exactTypes(live,biome.value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap());
            if(types!=0&&nativePath(MEMBER_PATH))SOURCE.set(new Source(new WeakReference<>(l),p.immutable(),l.getGameTime(),types,live));
        }catch(RuntimeException unknown){SOURCE.remove();}
    }
    private static boolean ordinaryOccupant(Mob m,Vec3 center){
        // Old saves need no new source tag: current nonpersistent occupants of
        // the exact four types count; this never vetoes their non-natural births.
        return m.isAlive()&&!m.isPersistenceRequired()&&!m.requiresCustomPersistence()
                &&OrdinaryHostileWeights.ordinary(m.getType())&&m.distanceToSqr(center)<=RADIUS_SQR;
    }
    private static Stock stock(ServerLevel l,ServerPlayer player,long at){
        var cache=STOCK.get();var existing=cache.get(player);
        if(existing!=null&&existing.current(l,player,at))return existing;
        Vec3 center=player.position();var found=new ArrayList<Mob>(LIMIT);
        // Native loaded entity section index, stops after LIMIT eligible mobs.
        // On-demand only: at most one lookup per 20 ticks per stationary
        // player with real placement requests, no level/tick scan or tickets.
        l.getEntities(EntityTypeTest.forClass(Mob.class),new AABB(center,center).inflate(RADIUS),
                m->ordinaryOccupant(m,center),found,LIMIT);
        // Aggregate saturation can short-circuit with no heightmap work.
        // When all occupants fit the same bounded native query, classify their
        // real current block positions, including shaded ground (not sky).
        var fresh=new Stock(l,center,at,found.size(),found.size()<LIMIT&&standardOverworld(l));
        if(fresh.layersKnown)for(var mob:found){
            switch(layer(l,mob.blockPosition())){
                case SURFACE -> fresh.surface++;
                case UNDERGROUND -> fresh.underground++;
                case UNKNOWN -> fresh.layersKnown=false;
            }
            if(!fresh.layersKnown)break;
        }
        cache.put(player,fresh);return fresh;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void placement(MobSpawnEvent.SpawnPlacementCheck e){
        var source=SOURCE.get();SOURCE.remove(); // consume even on a failed native check or other reason
        int bit=bit(e.getEntityType());
        if(source==null||bit==0||(source.types()&bit)==0||e.getSpawnType()!=MobSpawnType.NATURAL
                ||e.getResult()!=Event.Result.DEFAULT||!e.getDefaultResult()
                ||!(e.getLevel() instanceof ServerLevel l)||source.level().get()!=l||!eligible(l)
                ||source.at()!=l.getGameTime()||!source.pos().equals(e.getPos()))return;
        try{
            if(!nativePath(PLACEMENT_PATH)||!enabled(l)||!loaded(l,e.getPos()))return;
            var p=e.getPos();var biome=l.getBiome(p);
            // The event's unmodifiable list is a LIVE view: a later LOWEST
            // listener can still change its backing rows before native selection.
            // Revalidate actual membership now, not the earlier snapshot alone.
            if(!OrdinaryHostileWeights.targets(biome)||(exactTypes(source.liveRows(),
                    biome.value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap())&bit)==0)return;
            var candidateLayer=standardOverworld(l)?layer(l,p):Layer.UNKNOWN;
            var budgets=new ArrayList<Stock>(2);
            // One native spawning neighborhood per actual nearby non-spectator;
            // overlapping players must all have room before ANY reservation.
            for(var player:l.players()){
                if(player instanceof FakePlayer||player.isSpectator()||!player.isAlive()
                        ||player.distanceToSqr(p.getX()+.5,p.getY(),p.getZ()+.5)>RADIUS_SQR)continue;
                var s=stock(l,player,l.getGameTime());
                if(s.full(candidateLayer)){e.setResult(Event.Result.DENY);return;}
                budgets.add(s);
            }
            // A permitted placement can fail native collision/final addition;
            // any conservative reservation expires with the next 20-tick
            // snapshot. Do not force success or change a native default.
            for(var s:budgets)s.reserve(candidateLayer);
        }catch(RuntimeException unknown){/* Unknown proof/stock never denies a spawn. */}
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p)STOCK.get().remove(p);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e){SOURCE.remove();STOCK.remove();}
}
