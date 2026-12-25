package dev.riftstrata.world.wildlife;

import dev.riftstrata.world.stealth.SoundMemory;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.registries.ForgeRegistries;

/** The same original reach, damage and 3 existing allies. Only actual local
 *  propagation gets dust/audio; no new entities, no world-state or forced chunks. */
final class ShriekerImmersion {
    private final Map<UUID,Long> recent = new HashMap<>(8);
    private boolean inhaling;
    private long nextPulse;
    static int variant(LongNightBeast.Shrieker mob){return Math.floorMod(mob.getUUID().hashCode(),3);}
    private static boolean clear(ServerLevel level, LongNightBeast.Shrieker mob, Vec3 from, Vec3 to) {
        // Exact local vanilla voxel traversal with a loaded preflight on every
        // visited block. A missing block is an occlusion, never a chunk request.
        CollisionContext context=CollisionContext.of(mob);
        boolean empty=BlockGetter.traverseBlocks(from,to,level,(world,at)->{
            if(!world.hasChunkAt(at))return Boolean.FALSE;
            var state=world.getBlockState(at);
            return state.getCollisionShape(world,at,context).clip(from,to,at)!=null?Boolean.FALSE:null;
        },world->Boolean.TRUE);
        if(!empty)return false;
        // Wool's six epsilon rays can enter an adjacent chunk on exact seams.
        int minX=(int)Math.floor(Math.min(from.x,to.x)-.001),maxX=(int)Math.floor(Math.max(from.x,to.x)+.001);
        int minZ=(int)Math.floor(Math.min(from.z,to.z)-.001),maxZ=(int)Math.floor(Math.max(from.z,to.z)+.001);
        for(int x=minX>>4;x<=maxX>>4;x++)for(int z=minZ>>4;z<=maxZ>>4;z++)
            if(!level.hasChunkAt(new BlockPos(x<<4,(int)Math.floor(from.y),z<<4)))return false;
        return !SoundMemory.occludedByWool(level,from,to);
    }
    private static boolean ordinary(Monster mob, LivingEntity victim){
        // A responder has no assigned target yet: test the Mimic against the
        // prospective victim, never bypass its native reveal or village pressure.
        if(mob instanceof LongNightBeast.Mimic mimic && !mimic.wantsAttack(victim))return false;
        if(mob instanceof LongNightBeast.Wraith wraith && (!wraith.wantsAttack() || wraith.recovering()))return false;
        if(mob instanceof LongNightBeast.Coffin coffin && !CoffinPresence.canAnswerShriek(coffin))return false;
        var key=ForgeRegistries.ENTITY_TYPES.getKey(mob.getType());
        return mob instanceof WildMonster || key!=null && "minecraft".equals(key.getNamespace())
            && mob.getType()!=EntityType.WITHER && mob.getType()!=EntityType.ELDER_GUARDIAN;
    }
    /** Anchored packets; no all-world or player-local fake source. Obstacles
     * reduce the audible region to a muffled within-four-block leak only. */
    static void audio(LongNightBeast.Shrieker mob,String cue,float volume){
        if(!(mob.level() instanceof ServerLevel level))return;
        Vec3 from=mob.getEyePosition();
        var sound=mob.creatureSound(cue);
        long seed=mob.getRandom().nextLong();
        for(var player:level.players()){
            double dist=player.getEyePosition().distanceTo(from);
            if(dist>10)continue;
            boolean open=clear(level,mob,from,player.getEyePosition());
            if(!open && dist>4)continue;
            player.connection.send(new ClientboundSoundPacket(Holder.direct(sound),SoundSource.HOSTILE,
                from.x,from.y,from.z,volume*(open?1f:.14f),.96f+mob.getRandom().nextFloat()*.08f,seed));
        }
    }
    void begin(LongNightBeast.Shrieker mob){
        inhaling=true;nextPulse=mob.level().getGameTime()+8;
    }
    void during(LongNightBeast.Shrieker mob){
        long now=mob.level().getGameTime();
        if(now>=nextPulse){
            nextPulse=now+8;
            audio(mob,"inhale",.44f);
        }
    }
    void tick(LongNightBeast.Shrieker mob){
        if(inhaling&&!mob.preparing()){
            // Original release switches to action in the same tick; matching-only
            // cancellation stops the old listen without cancelling the action.
            inhaling=false;mob.stopTriggeredAnimation("body","listen");
        }
    }
    private static void dust(ServerLevel level,LongNightBeast.Shrieker mob,Vec3 from,Vec3 to){
        double length=from.distanceTo(to);
        if(length<.2 || length>10 || !clear(level,mob,from,to))return;
        Vec3 direction=to.subtract(from).normalize();
        for(double d=.75;d<length;d+=1.1){
            Vec3 at=from.add(direction.scale(d));
            // Cosmetic restrained ring fragments along confirmed propagation.
            level.sendParticles(ParticleTypes.POOF,at.x,at.y,at.z,1,.08,.08,.08,.01);
        }
    }
    int recruit(LongNightBeast.Shrieker mob, LivingEntity victim){
        if(!(mob.level() instanceof ServerLevel level)||victim==null||!victim.isAlive())return 0;
        long now=level.getGameTime();
        recent.entrySet().removeIf(e->e.getValue()<=now);
        Vec3 from=mob.getEyePosition();
        // The original primary target sight and 9-block guard remain at caller.
        // No visual propagation is drawn through a wall, or to inferred creatures.
        audio(mob,"action",.78f);
        dust(level,mob,from,victim.getEyePosition());
        int called=0;
        for(var ally:level.getEntitiesOfClass(Monster.class,mob.getBoundingBox().inflate(10),
                m->m!=mob && !(m instanceof LongNightBeast.Shrieker)
                    && m.isAlive() && !m.isNoAi() && m.getTarget()==null
                    && m.hasLineOfSight(victim) && mob.distanceToSqr(m)<100 && ordinary(m,victim))){
            if(recent.containsKey(ally.getUUID()) || !clear(level,mob,from,ally.getEyePosition()))continue;
            ally.setTarget(victim);
            if(ally.getTarget()!=victim)continue;
            recent.put(ally.getUUID(),now+200);
            dust(level,mob,from,ally.getEyePosition());
            if(++called==3)break;
        }
        return called;
    }
}
