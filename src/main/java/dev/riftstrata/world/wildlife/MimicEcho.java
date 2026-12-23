package dev.riftstrata.world.wildlife;

import java.util.ArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Consumes only emitted, allowlisted vanilla sound; never emits a GameEvent or keeps a global recording. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class MimicEcho {
    enum Voice {
        SHEEP("echo_sheep"), VILLAGER("echo_villager"), HURT_ANIMAL("echo_animal_hurt"),
        DOOR("echo_door"), STEP("echo_step");
        final String key;
        Voice(String key) { this.key=key; }
    }

    private static final int RADIUS=12, LISTENERS=6;
    private static final EntityTypeTest<Entity,LongNightBeast.Mimic> MIMICS =
        EntityTypeTest.forClass(LongNightBeast.Mimic.class);
    private static final EntityTypeTest<Entity,Animal> ANIMALS = EntityTypeTest.forClass(Animal.class);
    private static final EntityTypeTest<Entity,Villager> VILLAGERS = EntityTypeTest.forClass(Villager.class);
    private MimicEcho() {}

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void atEntity(PlayLevelSoundEvent.AtEntity event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        Voice sample=sample(event);
        if (sample==null || sample==Voice.DOOR || !matching(sample,event.getEntity())) return;
        store(level,event.getEntity().position(),sample,event.getEntity().getId());
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void atPosition(PlayLevelSoundEvent.AtPosition event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        Voice sample=sample(event);
        if (sample==null) return;
        Vec3 at=event.getPosition();
        if (sample==Voice.DOOR) {
            BlockPos p=BlockPos.containing(at);
            var chunk=level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
            if (chunk!=null && chunk.getBlockState(p).getBlock() instanceof DoorBlock)
                store(level,at,sample,p.hashCode());
            return;
        }
        // Entity.playSound is a positional overload in vanilla; require a real matching entity at the sound's origin.
        AABB origin=new AABB(at,at).inflate(.85);
        if (sample==Voice.VILLAGER) {
            var sources=new ArrayList<Villager>(2);
            level.getEntities(VILLAGERS,origin,v->matching(sample,v),sources,2);
            if (!sources.isEmpty()) store(level,at,sample,sources.get(0).getId());
        } else {
            var sources=new ArrayList<Animal>(2);
            level.getEntities(ANIMALS,origin,v->matching(sample,v),sources,2);
            if (!sources.isEmpty()) store(level,at,sample,sources.get(0).getId());
        }
    }

    private static boolean matching(Voice voice,Entity entity) {
        return entity.isAlive() && switch(voice) {
            case SHEEP -> entity instanceof Sheep;
            case VILLAGER -> entity instanceof Villager;
            case HURT_ANIMAL -> entity instanceof Animal;
            default -> false;
        };
    }

    private static Voice sample(PlayLevelSoundEvent event) {
        if (event.getSound()==null || event.getNewVolume()<=0) return null;
        ResourceLocation key=ForgeRegistries.SOUND_EVENTS.getKey(event.getSound().value());
        if (key==null || !key.getNamespace().equals("minecraft")) return null;
        String name=key.getPath();
        if (name.equals("entity.sheep.ambient")) return Voice.SHEEP;
        if (name.equals("entity.villager.ambient") || name.equals("entity.villager.no")) return Voice.VILLAGER;
        if (name.equals("entity.sheep.hurt") || name.equals("entity.cow.hurt")
                || name.equals("entity.pig.hurt") || name.equals("entity.chicken.hurt")
                || name.equals("entity.rabbit.hurt")) return Voice.HURT_ANIMAL;
        if (name.startsWith("block.") && name.contains("door.")
                && (name.endsWith(".open") || name.endsWith(".close"))) return Voice.DOOR;
        return null;
    }

    static boolean isWitnessBusy(ServerLevel level,LongNightBeast.Mimic self,java.util.UUID witness) {
        var other=new ArrayList<LongNightBeast.Mimic>(1);
        level.getEntities(MIMICS,self.getBoundingBox().inflate(RADIUS),
            m->m!=self&&m.isAlive()&&m.hasMimicWitness(witness),other,1);
        return !other.isEmpty();
    }

    private static void store(ServerLevel level,Vec3 origin,Voice voice,int source) {
        var nearby=new ArrayList<LongNightBeast.Mimic>(LISTENERS);
        level.getEntities(MIMICS,new AABB(origin,origin).inflate(RADIUS),
            m->m.isAlive() && m.distanceToSqr(origin)<=RADIUS*RADIUS,nearby,LISTENERS);
        nearby.sort(java.util.Comparator.comparingDouble((LongNightBeast.Mimic m)->m.distanceToSqr(origin))
            .thenComparingInt(Entity::getId));
        for(var mimic:nearby) if(mimic.hearMimicSource(voice,source,origin)) break;
    }
}
