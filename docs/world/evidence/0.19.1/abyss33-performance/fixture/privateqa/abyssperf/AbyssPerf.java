package privateqa.abyssperf;
import java.util.Arrays;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.fml.common.Mod;

/** One naturally generated matched window, followed by same-window idle ticks. */
@Mod("abyssperf33qa")
public final class AbyssPerf {
    private static final int X=55,Z=-115,WARM=80,SAMPLE=200,GENLIMIT=1200;
    private ServerLevel level;
    private long start,frame,generated;
    private int age,clock,measure,num;
    private final long[] gen=new long[GENLIMIT];
    private final long[] samples=new long[SAMPLE];
    private boolean running,tickets;
    public AbyssPerf(){
        if(Boolean.getBoolean("abyssperf33qa")){
            var bus=MinecraftForge.EVENT_BUS;
            bus.addListener(this::command);
            bus.addListener(this::tick);
            bus.addListener(this::stop);
        }
    }
    private void command(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("abyssperf33").requires(c->c.hasPermission(4)).executes(c->{
            var server=c.getSource().getServer();
            if(level!=null||!server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("AbyssPerf33Synthetic"))
                throw new IllegalStateException("one disposable test only");
            level=server.overworld();
            if(level.getSeed()!=-50119||!level.players().isEmpty()||!level.getForcedChunks().isEmpty()||loaded()!=0)
                throw new IllegalStateException("matched mother not isolated");
            running=true;tickets=true;start=System.nanoTime();
            for(int x=X-1;x<=X+1;x++)for(int z=Z-1;z<=Z+1;z++)level.setChunkForced(x,z,true);
            log("START seed=-50119 full_before=0 no_players=true requested=9");
            return 1;
        }));
    }
    private static void log(String s){System.out.println("ABYSS_PERF33 "+s);}
    private int loaded(){
        int count=0;
        for(int x=X-1;x<=X+1;x++)for(int z=Z-1;z<=Z+1;z++)
            if(level.getChunkSource().getChunkNow(x,z)!=null)count++;
        return count;
    }
    private void release(){
        if(!tickets)return;
        for(int x=X-1;x<=X+1;x++)for(int z=Z-1;z<=Z+1;z++)level.setChunkForced(x,z,false);
        tickets=false;
    }
    private void stop(ServerStoppingEvent e){release();running=false;}
    private void tick(TickEvent.ServerTickEvent e){
        if(!running)return;
        long now=System.nanoTime();
        if(e.phase==TickEvent.Phase.START){frame=now;return;}
        if(frame==0)return; // Console command may begin in the middle of a tick.
        long elapsed=now-frame;frame=0;
        if(!level.players().isEmpty()){release();running=false;log("HOLD unexpected_player");return;}
        if(generated==0){
            gen[num++]=elapsed;
            if(loaded()==9){
                generated=now;
                log("FULL wall_ns="+(generated-start)+" ticking_samples="+num+" full=9");
            }else if(num>=GENLIMIT){release();running=false;log("HOLD incomplete_window");}
            return;
        }
        if(++age<=WARM)return;
        if(loaded()!=9){release();running=false;log("HOLD residency_changed");return;}
        samples[measure++]=elapsed;
        if(measure==SAMPLE){
            release();running=false;
            log("GENERATING_RAW_NS "+csv(gen,num));
            log("STEADY_RAW_NS "+csv(samples,measure));
            log("DONE forced="+level.getForcedChunks().size()+" steady_ticks="+measure+" warm_discard="+WARM);
        }
    }
    private static String csv(long[] values,int count){
        return String.join(",",Arrays.stream(values,0,count).mapToObj(Long::toString).toList());
    }
}
