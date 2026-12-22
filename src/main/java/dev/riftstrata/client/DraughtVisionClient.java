package dev.riftstrata.client;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.crafts.rites.DraughtVisionNetwork;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Temporarily enables the native renderer's outline for this local frame only.
 * No entity metadata is sent to the server, no shared glowing effect is applied.
 */
@Mod.EventBusSubscriber(modid=Riftstrata.ID,value=Dist.CLIENT)
public final class DraughtVisionClient {
    // Entity's first vanilla synchronized byte contains flags, incl. native outline bit 6.
    private static final EntityDataAccessor<Byte> FLAGS=new EntityDataAccessor<>(0,EntityDataSerializers.BYTE);
    private static final Map<Entity,Byte> ORIGINALS=new HashMap<>();
    private record Marks(List<DraughtVisionNetwork.Target> targets,long expiration){}
    private static ClientLevel level;
    private static Marks spirit, hunter;
    private DraughtVisionClient(){}
    public static void accept(DraughtVisionNetwork.View v){
        var current=Minecraft.getInstance().level;
        if(current==null)return;
        if(current!=level){restore();level=current;spirit=hunter=null;}
        var m=new Marks(v.targets(),level.getGameTime()+(v.spirit()?24:36));
        if(v.spirit())spirit=m;else hunter=m;
    }
    private static void restore(){
        ORIGINALS.forEach((e,b)->e.getEntityData().set(FLAGS,b));
        ORIGINALS.clear();
    }
    private static void apply(Marks m){
        if(m==null||level.getGameTime()>m.expiration())return;
        for(var t:m.targets()){
            var e=level.getEntity(t.id());
            if(e==null||!e.isAlive()||!e.getUUID().equals(t.uuid()))continue;
            byte original=e.getEntityData().get(FLAGS);
            if((original&64)!=0)continue;
            ORIGINALS.putIfAbsent(e,original);
            e.getEntityData().set(FLAGS,(byte)(original|64));
        }
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS){
            restore();
            if(level==null||Minecraft.getInstance().level!=level){level=null;spirit=hunter=null;return;}
            apply(spirit);apply(hunter);
        }else if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_ENTITIES)restore();
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
        if(e.phase==TickEvent.Phase.START)restore();
        if(level!=Minecraft.getInstance().level){level=null;spirit=hunter=null;}
    }
}
