package dev.riftstrata.encounter;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.storm.StormItems;
import dev.riftstrata.world.wayfinding.DirectionCue;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.EntityStruckByLightningEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Called only by WorldEvents; passive tools never create events, chunks or tickets. */
@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class LocalStorm {
    private static final String KEY = "riftstrata_local_storm_";
    private static final String MARK = "RiftstrataLastFrameCharge";
    private static final String FLASH = "RiftstrataLastLightning";
    private static final ResourceLocation GUIDE = new ResourceLocation(Riftstrata.ID, "crafts/storm_frame");
    private static final int MAX_EVENTS=4, OMEN=400, ACTIVE=2400, INTERVAL=600, WARNING=100, COOLDOWN=3600;
    private static final int RADIUS=24, MIN_GAP=128, PERIOD=100;
    private static final List<BlockPos> SURVEY = survey();
    private static final Map<ServerLevel, List<BlockPos>> RODS = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<BlockPos,Long>> RECENT = new WeakHashMap<>();

    private LocalStorm() {}

    public record Target(UUID id, BlockPos center) {}
    private static boolean overworld(ServerLevel level) { return Level.OVERWORLD.equals(level.dimension()); }
    private static EncounterSavedData slot(ServerLevel level,int i) { return EncounterSavedData.get(level,KEY+i); }
    private static boolean hasStorm(ServerLevel level) { return overworld(level) && level.isThundering(); }
    private static boolean playerOK(ServerPlayer p) {
        return !(p instanceof FakePlayer) && p.isAlive() && !p.isSpectator() && !p.isCreative() && !p.isSleeping();
    }

    private static boolean valid(ServerLevel level, EncounterSavedData data) {
        long now=level.getGameTime();
        if (data.active==null || data.site==null || now>=data.expires || !hasStorm(level)) return false;
        if (!level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) return true;
        long expected=(now-data.due)+OMEN;
        long observed=level.getDayTime()-data.worldEventDayTime;
        return Math.abs(expected-observed)<=200;
    }

    public static Target target(ServerLevel level, BlockPos origin, UUID pinned) {
        if (!hasStorm(level)) return null;
        Target best=null; double dist=Double.MAX_VALUE; long now=level.getGameTime();
        for (int i=0;i<MAX_EVENTS;i++) {
            var d=slot(level,i);
            if (!valid(level,d) || now<d.due || !level.getWorldBorder().isWithinBounds(d.site)) continue;
            if (d.active.equals(pinned)) return new Target(d.active,d.site);
            double s=d.site.distSqr(origin);
            if (s<dist) { best=new Target(d.active,d.site); dist=s; }
        }
        return best;
    }

    static void tick(ServerLevel level) {
        if (!overworld(level)) return;
        long now=level.getGameTime();
        var recent=RECENT.get(level);
        if (recent != null) recent.values().removeIf(t -> t+50<now);
        boolean thunder=hasStorm(level);
        int open=-1;
        for (int i=0;i<MAX_EVENTS;i++) {
            var d=slot(level,i);
            if (d.active==null) {
                if (now>=d.next && open<0) open=i;
                continue;
            }
            if (!valid(level,d)) {
                d.active=null; d.owner=null; d.manual=false; d.next=now+COOLDOWN;
                d.setDirty(); continue;
            }
            if (now % 20 == 0) service(level,d,now);
        }
        if (!thunder || open<0 || now%PERIOD!=0) return;
        var candidate=EncounterScheduler.naturalCandidate(level,now,PERIOD);
        if (!(candidate instanceof ServerPlayer p) || !playerOK(p)) return;
        guide(p);
        BlockPos center=site(level,p);
        if (center==null) return;
        var d=slot(level,open);
        d.active=UUID.randomUUID(); d.owner=p.getUUID(); d.site=center;
        d.due=now+OMEN; d.next=d.due+INTERVAL; d.expires=d.due+ACTIVE+1;
        d.worldEventDayTime=level.getDayTime(); d.manual=false;
        d.setDirty();
        report(level,center,"omen");
    }

    private static void service(ServerLevel level,EncounterSavedData d,long now) {
        boolean loaded=state(level,d.site)!=null;
        if (loaded && now>=d.due) {
            if(now==d.due)report(level,d.site,"active");
            surveyRods(level,d.site,now);
        }
        if (loaded && now%80==0) {
            arc(level,d.site,now<d.due?7:4);
            level.playSound(null,d.site,SoundEvents.LIGHTNING_BOLT_THUNDER,SoundSource.WEATHER,.32F,.7F);
        }
        if (now>=d.next-WARNING && now<d.next && !d.manual) {
            d.manual=true; d.setDirty();
            if (loaded) report(level,d.site,"pulse");
        }
        if (now>=d.next) {
            boolean punctual=now-d.next<20;
            d.next+=((now-d.next)/INTERVAL+1)*INTERVAL;
            d.manual=false; d.setDirty(); // reserve before world changes; missed pulses are never replayed
            if (!loaded || !punctual) return;
            var rods=nearRods(level,d.site);
            BlockPos at=rods.isEmpty()?d.site:rods.get(0);
            // Prefer a fitted rod without granting more than one conversion for this pulse.
            for (int i=0;i<Math.min(4,rods.size());i++) {
                BlockPos probe=rods.get(i);
                if(settle(level,probe,null,null)){at=probe;break;}
            }
            arc(level,at,12);
            level.playSound(null,at,SoundEvents.LIGHTNING_BOLT_IMPACT,SoundSource.WEATHER,.65F,1.2F);
        }
    }

    private static boolean outsideActivePoints(ServerLevel level,BlockPos at) {
        for(int i=0;i<MAX_EVENTS;i++){
            var d=slot(level,i);
            if(d.site!=null && (d.active!=null || level.getGameTime()<d.next)
                    && horizontal(at,d.site)<MIN_GAP*MIN_GAP) return false;
        }
        return true;
    }
    private static long horizontal(BlockPos a,BlockPos b) {
        long x=(long)a.getX()-b.getX(), z=(long)a.getZ()-b.getZ();
        return x*x+z*z;
    }
    private static BlockPos site(ServerLevel level,ServerPlayer p) {
        BlockPos o=p.blockPosition();
        BlockPos best=null;
        int y=Integer.MIN_VALUE;
        for (BlockPos rod : List.copyOf(RODS.getOrDefault(level,List.of()))) {
            long range=horizontal(o,rod);
            if(range>=32*32&&range<=96*96&&rod(level,rod)&&eligible(level,p,rod.above())) return rod.immutable();
        }
        for(int r:new int[]{88,64,40,16}) {
            for(int q=0;q<8;q++){
                int k=(q+(int)(level.getGameTime()/PERIOD))&7;
                double angle=k*Math.PI/4;
                int x=o.getX()+(int)Math.round(r*Math.cos(angle)), z=o.getZ()+(int)Math.round(r*Math.sin(angle));
                BlockPos at=surface(level,x,z);
                if(at==null || !eligible(level,p,at)) continue;
                if (rod(level,at.below())) return at;
                if (at.getY()>y) {y=at.getY(); best=at;}
            }
            if(r==40 && best!=null)return best;
        }
        return best;
    }
    private static boolean eligible(ServerLevel level,ServerPlayer p,BlockPos at) {
        var chunk=level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
        if(chunk==null || !level.mayInteract(p,at) || level.isVillage(at) || !outsideActivePoints(level,at))return false;
        if (!chunk.getAllReferences().isEmpty() || !chunk.getAllStarts().isEmpty()) return false;
        var floor=state(level,at.below());
        return rainSky(level,at) && floor!=null && floor.getFluidState().isEmpty()
            && (floor.isFaceSturdy(level,at.below(),Direction.UP) || rod(level,at.below()));
    }
    private static BlockPos surface(ServerLevel level,int x,int z) {
        var c=level.getChunkSource().getChunkNow(x>>4,z>>4);
        if(c==null)return null;
        return new BlockPos(x,c.getHeight(Heightmap.Types.MOTION_BLOCKING,x&15,z&15)+1,z);
    }
    private static BlockState state(ServerLevel level,BlockPos p) {
        if (level.isOutsideBuildHeight(p)||!level.getWorldBorder().isWithinBounds(p))return null;
        var c=level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
        return c==null?null:c.getBlockState(p);
    }
    private static boolean rainSky(ServerLevel level,BlockPos p) {
        return state(level,p)!=null && level.canSeeSky(p)
            && level.getBiome(p).value().getPrecipitationAt(p)==Biome.Precipitation.RAIN;
    }
    private static boolean rod(ServerLevel level,BlockPos p) {
        var s=state(level,p);
        return s!=null && s.is(Blocks.LIGHTNING_ROD)
            && s.getValue(LightningRodBlock.FACING)==Direction.UP && rainSky(level,p.above());
    }
    private static List<BlockPos> survey() {
        var points=new ArrayList<BlockPos>();
        for(int x=-RADIUS;x<=RADIUS;x++)for(int z=-RADIUS;z<=RADIUS;z++)
            if(x*x+z*z<=RADIUS*RADIUS)points.add(new BlockPos(x,0,z));
        return List.copyOf(points);
    }
    private static void surveyRods(ServerLevel level,BlockPos center,long now) {
        // 64 local columns per second per storm. One full survey fits in one pulse interval,
        // discovering previously placed rods even after reconnect without tickets or POI IO.
        int offset=(int)Math.floorMod((now/20)*64,SURVEY.size());
        for(int i=0;i<64;i++){
            BlockPos p=SURVEY.get((offset+i)%SURVEY.size());
            BlockPos surface=surface(level,center.getX()+p.getX(),center.getZ()+p.getZ());
            if(surface!=null && Math.abs(surface.getY()-center.getY())<=24 && rod(level,surface.below()))rememberRod(level,surface.below());
        }
    }
    private static void rememberRod(ServerLevel level,BlockPos at){
        var list=RODS.computeIfAbsent(level, ignored->new ArrayList<>());
        if(list.contains(at))return;
        if(list.size()>=48)list.remove(0);
        list.add(at.immutable());
    }
    private static List<BlockPos> nearRods(ServerLevel level,BlockPos center) {
        var rs=new ArrayList<BlockPos>();
        for(BlockPos p:RODS.getOrDefault(level,List.of()))
            if(horizontal(p,center)<=RADIUS*RADIUS && Math.abs(p.getY()-center.getY())<=24 && rod(level,p))rs.add(p);
        for(int dx=-24;dx<=24;dx+=8)for(int dz=-24;dz<=24;dz+=8){
            if(dx*dx+dz*dz>RADIUS*RADIUS)continue;
            var at=surface(level,center.getX()+dx,center.getZ()+dz);
            if(at!=null && rod(level,at.below()) && !rs.contains(at.below()))rs.add(at.below());
        }
        rs.sort(Comparator.comparingDouble((BlockPos p)->p.distSqr(center)).thenComparingLong(BlockPos::asLong));
        return rs;
    }
    private static void report(ServerLevel level,BlockPos at,String key) {
        for(var p:level.players()){
            if(playerOK(p) && horizontal(p.blockPosition(),at)<=112*112)
                DirectionCue.point(p,at,Component.translatable("riftstrata.storm."+key),
                    ParticleTypes.ELECTRIC_SPARK,SoundEvents.AMETHYST_BLOCK_CHIME);
        }
    }
    private static void arc(ServerLevel level,BlockPos at,int height) {
        // A jagged particle discharge, never a lightning entity: no fire, power update, copper clean or spawn trigger.
        for(int i=0;i<height;i++){
            double x=at.getX()+.5+Math.sin(i*2+level.getGameTime())*.44;
            double z=at.getZ()+.5+Math.cos(i*2)*.33;
            level.sendParticles(i%3==0?ParticleTypes.END_ROD:ParticleTypes.ELECTRIC_SPARK,
                x,at.getY()+1+i*.69,z,2,.06,.04,.06,.015);
        }
    }

    private static void guide(ServerPlayer p) {
        var a=p.server.getAdvancements().getAdvancement(GUIDE);
        if(a!=null && p.getAdvancements().award(a,"discover"))
            p.displayClientMessage(Component.translatable("riftstrata.storm.guide"),true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void placed(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof ServerLevel l) || !overworld(l) || !e.getPlacedBlock().is(Blocks.LIGHTNING_ROD))return;
        rememberRod(l,e.getPos());
        if(e.getEntity() instanceof ServerPlayer p && hasStorm(l))guide(p);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void broken(BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p && playerOK(p) && e.getState().is(BlockTags.COPPER_ORES))guide(p);
        if(e.getLevel() instanceof ServerLevel l && e.getState().is(Blocks.LIGHTNING_ROD)){
            var rs=RODS.get(l); if(rs!=null)rs.remove(e.getPos());
        }
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e) {
        if(e.getLevel() instanceof ServerLevel l){RODS.remove(l);RECENT.remove(l);}
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void natural(EntityStruckByLightningEvent e) {
        // Forge fires this from the non-visual native lightning branch, before thunderHit.
        if(!(e.getEntity() instanceof ItemFrame frame) || !(frame.level() instanceof ServerLevel level) || !overworld(level))return;
        var bolt=e.getLightning();
        if(!level.isThundering() && bolt.getCause()==null)return;
        BlockPos strike=BlockPos.containing(bolt.position().add(0,-1e-6,0));
        if(!rod(level,strike))return;
        if(settle(level,strike,frame,bolt.getUUID())) e.setCanceled(true);
    }

    private static boolean settle(ServerLevel level,BlockPos at,ItemFrame current,UUID lightning) {
        if(!rod(level,at))return false;
        long now=level.getGameTime();
        var seen=RECENT.computeIfAbsent(level, ignored->new java.util.LinkedHashMap<>());
        if(seen.getOrDefault(at,Long.MIN_VALUE+50)+30>=now)return false;
        var p=level.getNearestPlayer(at.getX()+.5,at.getY(),at.getZ()+.5,96,
            e -> e instanceof ServerPlayer candidate && playerOK(candidate) && level.mayInteract(candidate,at));
        if(!(p instanceof ServerPlayer player))return false;
        var candidates=level.getEntitiesOfClass(ItemFrame.class,new AABB(at).inflate(2), f->frameOK(level,player,at,f,now,lightning));
        candidates.sort(Comparator.comparingDouble((ItemFrame f)->f.position().distanceToSqr(Vec3.atCenterOf(at)))
            .thenComparing(ItemFrame::getUUID));
        if(candidates.isEmpty())return false;
        var first=candidates.get(0);
        if(current!=null && current!=first)return false; // the selected frame's real Forge cancellation still decides
        ItemStack input=first.getItem();
        var output=input.is(Items.AMETHYST_SHARD)?StormItems.CHARGED.get():StormItems.COMPASS.get();
        if(seen.size()>=64)seen.remove(seen.keySet().iterator().next());
        seen.put(at.immutable(),now);
        first.getPersistentData().putLong(MARK,now);
        if(lightning!=null)first.getPersistentData().putUUID(FLASH,lightning);
        first.setItem(new ItemStack(output));
        report(level,at,input.is(Items.AMETHYST_SHARD)?"charged":"compass");
        return true;
    }
    private static boolean frameOK(ServerLevel level,ServerPlayer p,BlockPos rod,ItemFrame f,long now,UUID flash) {
        var data=f.getPersistentData();
        if(!f.isAlive() || f.isInvulnerable() || f.getDirection().getAxis()==Direction.Axis.Y
                || f.position().distanceToSqr(Vec3.atCenterOf(rod))>4
                || !level.mayInteract(p,f.getPos()) || f.saveWithoutId(new CompoundTag()).getBoolean("Fixed")
                || data.contains(MARK) && now-data.getLong(MARK)<30
                || flash!=null && data.hasUUID(FLASH)&&flash.equals(data.getUUID(FLASH)))return false;
        var framed=BlockPos.containing(f.position());
        BlockPos backingPos=f.getPos().relative(f.getDirection().getOpposite());
        var backing=state(level,backingPos);
        var roof=state(level,framed.above());
        if(backing==null || !backing.isFaceSturdy(level,backingPos,f.getDirection())
                || roof==null || !roof.isFaceSturdy(level,framed.above(),Direction.DOWN))return false;
        var stack=f.getItem();
        return stack.getCount()==1 && (stack.is(Items.AMETHYST_SHARD)
            || stack.is(Items.COMPASS) && !net.minecraft.world.item.CompassItem.isLodestoneCompass(stack));
    }
}
