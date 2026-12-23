package dev.riftstrata.world.wildlife;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.level.entity.EntityTypeTest;
import java.util.ArrayList;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Only passive animal ambient calls: no entity silence flags, no persisted or global state. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class RedGhostQuiet {
    private RedGhostQuiet(){}
    private static boolean ordinaryCall(SoundEvent s) {
        return s==SoundEvents.SHEEP_AMBIENT || s==SoundEvents.COW_AMBIENT
                || s==SoundEvents.CHICKEN_AMBIENT || s==SoundEvents.PIG_AMBIENT;
    }
    private static boolean sourceMatches(SoundEvent sound,Entity source) {
        return source.isAlive() && (sound==SoundEvents.SHEEP_AMBIENT && source instanceof Sheep
            || sound==SoundEvents.COW_AMBIENT && source instanceof Cow
            || sound==SoundEvents.PIG_AMBIENT && source instanceof Pig
            || sound==SoundEvents.CHICKEN_AMBIENT && source instanceof Chicken);
    }
    @SubscribeEvent
    public static void quiet(PlayLevelSoundEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || event.getSound()==null || !ordinaryCall(event.getSound().value())) return;
        SoundEvent sound=event.getSound().value();
        Vec3 p;
        if (event instanceof PlayLevelSoundEvent.AtEntity at) {
            if(!sourceMatches(sound,at.getEntity()))return;
            p=at.getEntity().position();
        } else if (event instanceof PlayLevelSoundEvent.AtPosition at) {
            p=at.getPosition();
            // Vanilla Entity.playSound is often the positional overload.
            // Never mute a similarly named effect without an actual matched animal.
            var source=new ArrayList<Animal>(1);
            level.getEntities(EntityTypeTest.forClass(Animal.class),new AABB(p,p).inflate(.85),
                a->sourceMatches(sound,a),source,1);
            if(source.isEmpty())return;
        } else return;
        // Sound-driven query, not a tick hook; animals and threat sounds are untouched.
        for (RedCladGhost ghost:level.getEntitiesOfClass(RedCladGhost.class,new AABB(p,p).inflate(7),
                RedCladGhost::quietNearby)) {
            if (ghost.distanceToSqr(p)<49) {event.setCanceled(true);return;}
        }
    }
}
