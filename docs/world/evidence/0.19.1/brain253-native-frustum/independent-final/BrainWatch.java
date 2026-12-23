package privateqa.brain253;
import java.nio.file.Files;
import java.util.UUID;
import dev.riftstrata.brain.CthulhuBrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("privatebrain253")
@Mod.EventBusSubscriber(modid="privatebrain253",value=Dist.CLIENT)
public final class BrainWatch {
    static final UUID FIXTURE=UUID.fromString("25300000-0000-4000-8000-000000000253");
    static boolean armed;
    static UUID last; static int lastPhase=-1,lastMask=-1,lastRoot=-1,lastFinal=-1,lastGeom=-1,lastLoaded=-1,lastBlocked=-1;
    @SuppressWarnings("unchecked")
    @SubscribeEvent public static void after(RenderLevelStageEvent e) {
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || !Boolean.getBoolean("privatebrain253"))return;
        var mc=Minecraft.getInstance(); if(mc.level==null||mc.player==null)return;
        if(!armed) {
            if(!mc.gameDirectory.getParentFile().getName().startsWith("Run-Brain253-")
              || !Files.isRegularFile(mc.gameDirectory.toPath().resolve("private-brain253.sentinel")))return;
            armed=true;
        }
        Vec3 eye=e.getCamera().getPosition();
        for(var brain:mc.level.getEntitiesOfClass(CthulhuBrain.class,mc.player.getBoundingBox().inflate(20),b->FIXTURE.equals(b.getUUID()))){
            boolean root=e.getFrustum().isVisible(brain.getBoundingBoxForCulling().inflate(.5));
            boolean dist=brain.shouldRender(eye.x,eye.y,eye.z);
            int mask=0,geom=0,loaded=0,blocked=0;boolean eligible=false;var toward=new Vec3(brain.echoX(),0,brain.echoZ());
            if(toward.lengthSqr()>=2&&brain.action()==CthulhuBrain.WINDUP&&mc.level.getDifficulty()==Difficulty.HARD){
                eligible=true;
                for(int i=1;i<=3;i++){
                    var delta=toward.add(toward.scale(-1).yRot(i*(float)(Math.PI/2)));
                    var box=brain.getBoundingBox().move(delta);
                    int bit=1<<(i-1);
                    if(e.getFrustum().isVisible(box.inflate(.5)))geom|=bit;
                    if(!mc.level.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ)))continue;
                    loaded|=bit;
                    if(!mc.level.noCollision(brain,box)){blocked|=bit;continue;}
                    if((geom&bit)!=0)mask|=bit;
                }
            }
            var renderer=(EntityRenderer<CthulhuBrain>)(EntityRenderer<?>)mc.getEntityRenderDispatcher().getRenderer(brain);
            boolean draw=renderer.shouldRender(brain,e.getFrustum(),eye.x,eye.y,eye.z);
            if(!brain.getUUID().equals(last)||lastPhase!=brain.action()||mask!=lastMask||geom!=lastGeom||loaded!=lastLoaded||blocked!=lastBlocked||(root?1:0)!=lastRoot||(draw?1:0)!=lastFinal){
                last=brain.getUUID();lastPhase=brain.action();lastMask=mask;lastGeom=geom;lastLoaded=loaded;lastBlocked=blocked;lastRoot=root?1:0;lastFinal=draw?1:0;
                System.out.println("BRAIN253_VIEW wall="+java.time.Instant.now()+" id="+last+" tick="+brain.tickCount+" phase="+lastPhase+" root="+root+" echo_mask="+mask
                    +" geom_mask="+geom+" loaded_mask="+loaded+" blocked_mask="+blocked+" eligible_phase="+eligible+" render="+draw+" dist="+dist+" camera="+eye+" brain="+brain.position()+" echo="+toward
                    +" difficulty="+mc.level.getDifficulty()+" box="+brain.getBoundingBox());
            }
        }
    }
}
