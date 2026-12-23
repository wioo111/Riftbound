package privateqa.salt287;

import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import dev.riftstrata.world.wildweapons.WildBottle;

@Mod(SaltWatch.MOD)
@Mod.EventBusSubscriber(modid=SaltWatch.MOD)
public final class SaltWatch {
    static final String MOD="salt287privateqa";
    private static final boolean ON=Boolean.getBoolean("privateqa.salt287");
    private static final String WORLD=System.getProperty("privateqa.salt287.world","Salt280Synthetic");
    private static final UUID PLAYER=uuid(System.getProperty("privateqa.salt287.player",""));
    private static final BlockPos P=new BlockPos(50,200,53);
    private static final ResourceLocation SALT=new ResourceLocation("riftstrata","holy_salt_bottle");
    private static final ResourceLocation GLASS=new ResourceLocation("minecraft","glass_bottle");
    private static final ResourceLocation CORROSION=new ResourceLocation("riftstrata","corrosion_bottle");
    private static final String ROOT="riftstrata_soul_rites";
    private static String last;
    private static ServerLevel lastLevel;
    private static UUID uuid(String s){try{return UUID.fromString(s);}catch(IllegalArgumentException ex){return null;}}
    private static boolean scoped(ServerLevel l){
        return ON&&PLAYER!=null&&l.dimension().equals(Level.OVERWORLD)&&l.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals(WORLD);
    }
    private static boolean actor(ServerPlayer p,ServerLevel l){
        return PLAYER!=null&&PLAYER.equals(p.getUUID())&&p.serverLevel()==l&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.distanceToSqr(Vec3.atCenterOf(P))<=16*16;
    }
    private static ResourceLocation id(ItemStack s){return ForgeRegistries.ITEMS.getKey(s.getItem());}
    private static String item(ItemStack s){return s.isEmpty()?"-":id(s)+"*"+s.getCount();}
    private static int amount(ServerPlayer p,ResourceLocation key){
        var inv=p.getInventory();int n=0;
        for(int i=0;i<inv.getContainerSize();i++){var s=inv.getItem(i);if(!s.isEmpty()&&key.equals(id(s)))n+=s.getCount();}
        return n;
    }
    private static void line(ServerLevel l,String label,String value){
        System.out.println("SALT287_NATIVE "+label+" tick="+l.getGameTime()+" "+value);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
    public static void block(PlayerInteractEvent.RightClickBlock e){
        if(e.getLevel() instanceof ServerLevel l&&scoped(l)&&e.getEntity() instanceof ServerPlayer p&&actor(p,l))
            line(l,"BLOCK","pos="+e.getPos()+" hand="+e.getHand()+" item="+item(e.getItemStack())+" canceled="+e.isCanceled()+" result="+e.getCancellationResult());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
    public static void generic(PlayerInteractEvent.RightClickItem e){
        if(e.getLevel() instanceof ServerLevel l&&scoped(l)&&e.getEntity() instanceof ServerPlayer p&&actor(p,l))
            line(l,"ITEM","hand="+e.getHand()+" item="+item(e.getItemStack())+" canceled="+e.isCanceled());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void join(EntityJoinLevelEvent e){
        if(e.isCanceled()||e.loadedFromDisk()||!(e.getLevel() instanceof ServerLevel l)||!scoped(l)
            ||!(e.getEntity() instanceof WildBottle b)||!(b.getOwner() instanceof ServerPlayer p)||!actor(p,l))return;
        line(l,"PROJECTILE_JOIN","uuid="+b.getUUID()+" owner="+p.getUUID()+" item="+item(b.getItem())+" pos="+b.position());
    }
    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel l)||!scoped(l))return;
        if(lastLevel!=l){lastLevel=l;last=null;}
        var p=l.getServer().getPlayerList().getPlayer(PLAYER);
        if(p==null||!actor(p,l)){last=null;return;}
        var chunk=l.getChunkSource().getChunkNow(P.getX()>>4,P.getZ()>>4);
        String fire="absent";
        if(chunk!=null){
            var state=chunk.getBlockState(P);
            if(state.is(Blocks.SOUL_CAMPFIRE)&&chunk.getBlockEntity(P,LevelChunk.EntityCreationType.CHECK) instanceof CampfireBlockEntity be){
                var t=be.getPersistentData().getCompound(ROOT);
                var slots=IntStream.range(0,4).mapToObj(i->item(be.getItems().get(i))+":"+t.getCompound("s"+i).getString("rite")).toList();
                fire="lit="+state.getValue(CampfireBlock.LIT)+" slots="+slots+" pair_mask="+t.getInt("pair_mask")+" pair_left="+t.getInt("pair_left");
            }
        }
        String payload="actor="+p.getUUID()+" salt="+amount(p,SALT)+" glass="+amount(p,GLASS)+" corrosion="+amount(p,CORROSION)+" main="+item(p.getMainHandItem())+" off="+item(p.getOffhandItem())+" "+fire;
        if(!payload.equals(last)){last=payload;line(l,"STATE",payload);}
    }
}
