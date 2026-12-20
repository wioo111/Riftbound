package dev.riftstrata;

import dev.riftstrata.combat.RayFlight;
import dev.riftstrata.encounter.EncounterScheduler;
import dev.riftstrata.kingslime.KingSlime;
import dev.riftstrata.kingslime.KingSlimeContent;
import dev.riftstrata.progression.PlayerProgression;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Wild encounters use the existing persistent warning slots. No item is spent or refunded. */
@Mod.EventBusSubscriber(modid=Riftstrata.ID)
public final class WildEncounters {
    static final class Eye extends Wild {
        Eye() { super("eye",160); }
        boolean habitat(ServerLevel w,Player p,long time) {
            return time>=14000 && time<22000 && PlayerProgression.getLifeCrystalCount(p)>=5;
        }
        Mob create(ServerLevel w) { return Riftstrata.EYE.get().create(w); }
    }

    static final class Ray extends Wild {
        Ray() { super("ray",60); }
        boolean habitat(ServerLevel w,Player p,long time) {
            return time>=11000 && time<14000 && p.getY()>=100;
        }
        Mob create(ServerLevel w) { return Riftstrata.RAY.get().create(w); }
    }

    static final class Slime extends Wild {
        Slime() { super("slime",50); }
        boolean habitat(ServerLevel w,Player p,long time) {
            return time>=13000 && time<23000 && w.getMoonPhase()==0 && swamp(w,p.blockPosition());
        }
        Mob create(ServerLevel w) { return KingSlimeContent.KING.get().create(w); }
        boolean valid(ServerLevel w,Mob mob,BlockPos site) {
            return swamp(w,site) && KingSlime.placement(w,(KingSlime)mob,mob.position());
        }
        BlockPos site(ServerLevel w,BlockPos base) { return base; }
    }

    public static boolean swamp(ServerLevel w,BlockPos at) {
        var biome=w.getBiome(at);
        return biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP);
    }

    private static final Wild[] EVENTS={new Eye(),new Ray(),new Slime()};

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase==TickEvent.Phase.END && event.level instanceof ServerLevel w && w.dimension()==Level.OVERWORLD)
            for (Wild wild:EVENTS) wild.scheduler.tick(w);
    }

    @SubscribeEvent public static void removed(EntityLeaveLevelEvent event) {
        var entity=event.getEntity();
        if (!(entity instanceof CthulhuEye || entity instanceof KingSlime || entity instanceof RiftRay)
                || !(event.getLevel() instanceof ServerLevel w) || w.dimension()!=Level.OVERWORLD) return;
        var reason=entity.getRemovalReason();
        if (reason!=null && reason.shouldDestroy())
            for (Wild wild:EVENTS) wild.scheduler.finish(w,entity.getUUID());
    }

    abstract static class Wild implements EncounterScheduler.Rules {
        final EncounterScheduler scheduler;
        final String warning;
        final int odds;

        Wild(String name,int odds) {
            scheduler=new EncounterScheduler("riftstrata_wild_"+name,this,48000);
            warning="riftstrata.wild."+name;
            this.odds=odds;
        }
        abstract boolean habitat(ServerLevel w,Player p,long time);
        abstract Mob create(ServerLevel w);
        BlockPos site(ServerLevel w,BlockPos base) { return base.above(8); }
        boolean valid(ServerLevel w,Mob mob,BlockPos site) {
            var box=mob.getBoundingBox().inflate(1);
            return RayFlight.clear(mob,Vec3.ZERO) && w.noCollision(mob,box) && !w.containsAnyLiquid(box);
        }
        public boolean canStart(ServerLevel w,Player p,boolean manual) {
            if (manual || w.dimension()!=Level.OVERWORLD || w.getDifficulty()==Difficulty.PEACEFUL
                    || !w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING) || !p.isAlive()
                    || p.isSpectator() || p.isCreative() || !p.onGround() || !w.canSeeSky(p.blockPosition())
                    || !habitat(w,p,Math.floorMod(w.getDayTime(),24000L))) return false;
            return w.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(80),
                mob -> mob.isAlive() && (mob instanceof CthulhuEye || mob instanceof RiftRay ||
                    mob instanceof KingSlime || mob instanceof Deerclops)).isEmpty();
        }
        public BlockPos findSite(ServerLevel w,Player p) {
            if (w.random.nextInt(odds)!=0) return null;
            for (int i=0;i<6;i++) {
                var offset=Vec3.directionFromRotation(0,p.getYRot()+60*i).scale(22);
                var column=BlockPos.containing(p.position().add(offset));
                if (!w.hasChunksAt(column.offset(-5,0,-5),column.offset(5,0,5))) continue;
                var base=w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,column);
                if (Math.abs(base.getY()-p.getY())>7) continue;
                var loc=site(w,base);
                if (spawn(w,p,loc)!=null) return loc;
            }
            return null;
        }
        public Mob spawn(ServerLevel w,Player p,BlockPos loc) {
            if (loc==null || !loc.closerToCenterThan(p.position(),36) || loc.closerToCenterThan(p.position(),10)
                    || !w.hasChunksAt(loc.offset(-5,0,-5),loc.offset(5,0,5)) || !w.canSeeSky(loc)) return null;
            var mob=create(w);
            if (mob==null) return null;
            mob.moveTo(loc.getX()+.5,loc.getY(),loc.getZ()+.5,p.getYRot()+180,0);
            return valid(w,mob,loc) && mob.hasLineOfSight(p) ? mob : null;
        }
        public void warn(ServerLevel w,Player p,BlockPos loc) {
            p.displayClientMessage(Component.translatable(warning),false);
            w.playSound(null,loc,net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
                net.minecraft.sounds.SoundSource.HOSTILE,2,.55f);
        }
        public void refund(Player p) {}
        public boolean needsOfflineRefund() { return false; }
    }
}
