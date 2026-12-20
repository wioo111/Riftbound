// Opt-in, external Java 17 recorder for a disposable Forge 47.3.0 client.
// No class transformation. Uses Forge render events and vanilla input bindings.
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.*;
import java.util.function.Consumer;
public class Lab {
    static Class<?> mc,gl;
    static Object client,use;
    static PrintWriter log;
    static long last,shot,check,attack;
    static boolean filming,swing;
    static ByteBuffer buffer;
    static byte[] bytes;
    static int index;
    static Path dir=Path.of("frames");
    static Object call(Object o,String n)throws Exception{
        Method m=o.getClass().getDeclaredMethod(n);
        m.setAccessible(true);
        return m.invoke(o);
    }
    static void frame(Object event) {
        try {
            if(!event.getClass().getField("phase").get(event).toString().equals("END"))return;
            long t=System.nanoTime();
            if(client==null) {
                client=mc.getMethod("m_91087_").invoke(null);
                if(client==null)return;
                Object opts=mc.getField("f_91066_").get(client);
                use=opts.getClass().getField("f_92095_").get(opts);
            }
            if(mc.getField("f_91074_").get(client)==null)return;
            log.println(System.currentTimeMillis()+","+(t-last)/1000000.0+","+index);
            last=t;
            if(t>check) {
                check=t+80000000L;
                Path f=Path.of("input.txt");
                if(Files.exists(f)) {
                    String cmd=Files.readString(f).trim();
                    Files.delete(f);
                    System.out.println("LAB input "+cmd);
                    switch(cmd) {
                        case "hostile_flare","eyebrella","take","close" -> {
                            Object player=mc.getField("f_91074_").get(client);
                            Object menu=player.getClass().getField("f_36096_").get(player);
                            int id=menu.getClass().getField("f_38840_").getInt(menu);
                            Object game=mc.getField("f_91072_").get(client);
                            ClassLoader cl=mc.getClassLoader();
                            System.out.println("LAB menu "+id);
                            if(cmd.equals("close")) player.getClass().getMethod("m_6915_").invoke(player);
                            else if(id>0 && cmd.equals("take")) {
                                Class<?> click=cl.loadClass("net.minecraft.world.inventory.ClickType");
                                game.getClass().getMethod("m_171799_",int.class,int.class,int.class,click,
                                    cl.loadClass("net.minecraft.world.entity.player.Player"))
                                    .invoke(game,id,0,0,click.getField("QUICK_MOVE").get(null),player);
                            } else if(id>0) {
                                Object level=mc.getField("f_91073_").get(client);
                                Object manager=level.getClass().getMethod("m_7465_").invoke(level);
                                Class<?> key=cl.loadClass("net.minecraft.resources.ResourceLocation");
                                Object recipe=((java.util.Optional<?>)manager.getClass().getMethod("m_44043_",key)
                                    .invoke(manager,key.getConstructor(String.class).newInstance("riftstrata:"+cmd))).get();
                                game.getClass().getMethod("m_105217_",int.class,cl.loadClass("net.minecraft.world.item.crafting.Recipe"),boolean.class)
                                    .invoke(game,id,recipe,false);
                            }
                        }
                        case "film" -> filming=true;
                        case "pause" -> filming=false;
                        case "sword","guard" -> {
                            swing=cmd.equals("sword");
                            use.getClass().getMethod("m_7249_",boolean.class).invoke(use,!swing);
                        }
                        case "advance","stand","back","left","right" -> {
                            Object opts=mc.getField("f_91066_").get(client);
                            Object left=opts.getClass().getField("f_92086_").get(opts);
                            Object right=opts.getClass().getField("f_92088_").get(opts);
                            left.getClass().getMethod("m_7249_",boolean.class).invoke(left,cmd.equals("left"));
                            right.getClass().getMethod("m_7249_",boolean.class).invoke(right,cmd.equals("right"));
                            Object up=opts.getClass().getField("f_92085_").get(opts);
                            up.getClass().getMethod("m_7249_",boolean.class).invoke(up,cmd.equals("advance"));
                            Object down=opts.getClass().getField("f_92087_").get(opts);
                            down.getClass().getMethod("m_7249_",boolean.class).invoke(down,cmd.equals("back"));
                        }
                        case "stop" -> swing=false;
                        case "hold","release" -> use.getClass().getMethod("m_7249_",boolean.class).invoke(use,cmd.equals("hold"));
                        case "use" -> call(client,"m_91277_");
                        case "exit" -> call(client,"m_91395_");
                    }
                }
                log.flush();
            }
            if(swing&&t>=attack){call(client,"m_202354_");attack=t+695000000L;}
            if(filming && t>=shot){
                shot=t+90000000L;
                Object target=call(client,"m_91385_");
                int w=target.getClass().getField("f_83915_").getInt(target);
                int h=target.getClass().getField("f_83916_").getInt(target);
                int id=(int)target.getClass().getMethod("m_83975_").invoke(target);
                if(w!=1120||h!=700)return;
                if(buffer==null){
                    buffer=ByteBuffer.allocateDirect(w*h*4);
                    bytes=new byte[buffer.capacity()];
                    System.out.println("LAB resolution "+w+"x"+h);
                }
                gl.getMethod("glGetTextureImage",int.class,int.class,int.class,int.class,ByteBuffer.class)
                    .invoke(null,id,0,6408,5121,buffer);
                buffer.rewind().get(bytes).rewind();
                Files.write(dir.resolve(String.format("%05d.raw",index++)),bytes);
            }
        }catch(Throwable e){if(index>=0)e.printStackTrace();index=-1;filming=false;}
    }
    public static void premain(String arg,Instrumentation inst)throws Exception{
        if(!Files.exists(Path.of("winter.lab")))return;
        Files.createDirectories(dir);
        log=new PrintWriter("times.csv");
        Thread watcher=new Thread(()->{
            try{
                for(;;){
                    Thread.sleep(1000);
                    for(Class<?> c:inst.getAllLoadedClasses()) {
                        if(c.getName().equals("net.minecraft.client.Minecraft"))mc=c;
                        if(c.getName().equals("net.minecraft.client.server.IntegratedServer")&&mc!=null){
                            ClassLoader cl=c.getClassLoader();
                            Thread.currentThread().setContextClassLoader(cl);
                            gl=cl.loadClass("org.lwjgl.opengl.GL45");
                            Class<?> priority=cl.loadClass("net.minecraftforge.eventbus.api.EventPriority");
                            Class<?> tick=cl.loadClass("net.minecraftforge.event.TickEvent$RenderTickEvent");
                            cl.loadClass("net.minecraftforge.eventbus.api.IEventBus")
                                .getMethod("addListener",priority,boolean.class,Class.class,Consumer.class)
                                .invoke(cl.loadClass("net.minecraftforge.common.MinecraftForge").getField("EVENT_BUS").get(null),priority.getField("LOWEST").get(null),
                                    false,tick,(Consumer<Object>)Lab::frame);
                            System.out.println("LAB attached");
                            return;
                        }
                    }
                }
            }catch(Throwable e){e.printStackTrace();}
        });
        watcher.setDaemon(true);
        watcher.start();
    }
}
