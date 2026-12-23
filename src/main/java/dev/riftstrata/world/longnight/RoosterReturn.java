package dev.riftstrata.world.longnight;

import dev.riftstrata.Riftstrata;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.*;

/** Bed registry populated by actual server sleep; every return is a one-shot server transaction. */
public final class RoosterReturn {
    private static final String ROOT="riftstrataSleepBeds", READY="riftstrataRoosterReady";
    private static final int MAX_BEDS=6, MAX_PENDING=4, CHOOSING=220, LOADING=75;
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Riftstrata.ID);
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Riftstrata.ID);
    public static final RegistryObject<Item> HEAD=ITEMS.register("rooster_head",()->new Item(new Item.Properties().rarity(Rarity.UNCOMMON).stacksTo(8)));
    public static final RegistryObject<SoundEvent> CROW=SOUNDS.register("rooster_return",()->SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,"rooster_return")));
    private static final TicketType<UUID> BED_TICKET=TicketType.<UUID>create("riftstrata_rooster_return",Comparator.naturalOrder(),LOADING+3);
    private static final Map<UUID,Menu> MENUS=new HashMap<>();
    private static final Map<UUID,Pending> PENDING=new HashMap<>();
    private static final Map<UUID,BlockPos> LAST_SLEEP=new HashMap<>();
    private static final Map<UUID,Long> COMBAT=new HashMap<>();
    private static Predicate<Mob> eventSpawn=ignored->false;
    private RoosterReturn() {}
    public static void setBloodSpawnCheck(Predicate<Mob> predicate) { eventSpawn=Objects.requireNonNull(predicate); }
    public static void register(IEventBus bus) {
        ITEMS.register(bus);SOUNDS.register(bus);
        MinecraftForge.EVENT_BUS.register(RoosterReturn.class);
        bus.addListener((BuildCreativeModeTabContentsEvent event)->{
            if(event.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES) event.accept(HEAD.get());
        });
    }
    private record Bed(BlockPos pos,Direction facing,String color,String biome,String sign) {}
    private record Menu(UUID token, ServerLevel level, Bed origin, List<Bed> destinations,
                        InteractionHand hand, ItemStack stack,int slot,long expires) {}
    private static final class Pending {
        final Menu menu; final Bed target; final List<ChunkPos> required; final long expires;
        final List<ChunkPos> tickets=new ArrayList<>(4);
        final List<CompletableFuture<Optional<CompoundTag>>> reads;
        boolean ticket;
        Pending(Menu menu,Bed target,List<ChunkPos> required,long expires,List<CompletableFuture<Optional<CompoundTag>>> reads) {
            this.menu=menu;this.target=target;this.required=required;this.expires=expires;this.reads=reads;
        }
    }
    private static long clock(ServerPlayer p){return p.server.overworld().getGameTime();}
    private static void msg(ServerPlayer p,String key,Object... args) {
        p.sendSystemMessage(Component.translatable("riftstrata.rooster."+key,args));
    }
    private static CompoundTag save(Player p){return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);}
    private static void save(Player p,CompoundTag data){p.getPersistentData().put(Player.PERSISTED_NBT_TAG,data);}
    private static boolean loaded(ServerLevel l,BlockPos p){
        return l.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null;
    }
    private static Bed bed(ServerLevel l,BlockPos pos,boolean metadata){
        if(!loaded(l,pos))return null;
        var state=l.getBlockState(pos);
        if(!(state.getBlock() instanceof BedBlock bed))return null;
        var direction=state.getValue(BedBlock.FACING);
        BlockPos head=state.getValue(BedBlock.PART)==BedPart.HEAD?pos:pos.relative(direction);
        BlockPos foot=head.relative(direction.getOpposite());
        if(!loaded(l,head)||!loaded(l,foot))return null;
        var a=l.getBlockState(head);var b=l.getBlockState(foot);
        if(!a.is(bed)||!b.is(bed)||a.getValue(BedBlock.PART)!=BedPart.HEAD||b.getValue(BedBlock.PART)!=BedPart.FOOT
            ||a.getValue(BedBlock.FACING)!=direction||b.getValue(BedBlock.FACING)!=direction) return null;
        String biome=metadata?l.getBiome(head).unwrapKey().map(k->"biome."+k.location().getNamespace()+"."+k.location().getPath().replace('/','.')).orElse(""):"";
        String sign="";
        if(metadata) search: for(int dy=0;dy<=1;dy++)for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
            var q=head.offset(dx,dy,dz);
            if(!loaded(l,q)||!(l.getBlockEntity(q) instanceof SignBlockEntity s))continue;
            String name=s.getFrontText().getMessage(0,true).getString().strip();
            if(!name.isBlank()){
                sign=name.replaceAll("[\\p{Cc}\\p{Cf}]","");
                sign=sign.substring(0,sign.offsetByCodePoints(0,Math.min(32,sign.codePointCount(0,sign.length()))));
                if(!sign.isBlank())break search;
            }
        }
        return new Bed(head.immutable(),direction,bed.getColor().getName(),biome,sign);
    }
    private static List<Bed> beds(Player p){
        var tags=save(p).getList(ROOT,Tag.TAG_COMPOUND);
        var out=new ArrayList<Bed>();
        for(int i=0;i<Math.min(MAX_BEDS,tags.size());i++){
            var b=tags.getCompound(i);
            if(b.contains("pos",Tag.TAG_LONG))out.add(new Bed(BlockPos.of(b.getLong("pos")),Direction.from2DDataValue(b.getInt("dir")),b.getString("color"),b.getString("biome"),b.getString("sign")));
        }
        return out;
    }
    private static void remember(ServerPlayer p){
        if(!p.isSleeping()||p.level().dimension()!=Level.OVERWORLD){
            LAST_SLEEP.remove(p.getUUID());return;
        }
        var pos=p.getSleepingPos().orElse(null);
        if(pos==null||pos.equals(LAST_SLEEP.get(p.getUUID())))return;
        var record=bed(p.serverLevel(),pos,true);
        if(record==null)return;
        LAST_SLEEP.put(p.getUUID(),pos.immutable());
        var list=beds(p);
        list.removeIf(b->b.pos().equals(record.pos()));
        list.add(0,record);
        var tags=new ListTag();
        for(Bed b:list.subList(0,Math.min(MAX_BEDS,list.size()))){
            var t=new CompoundTag();t.putLong("pos",b.pos().asLong());t.putString("color",b.color());t.putInt("dir",b.facing().get2DDataValue());
            t.putString("biome",b.biome());t.putString("sign",b.sign());tags.add(t);
        }
        var data=save(p);data.put(ROOT,tags);save(p,data);
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("riftstrata_rooster")
            .then(Commands.argument("token",StringArgumentType.word())
            .then(Commands.argument("choice",IntegerArgumentType.integer(-1,MAX_BEDS-1)).executes(ctx->{
                var p=ctx.getSource().getPlayerOrException();
                select(p,StringArgumentType.getString(ctx,"token"),IntegerArgumentType.getInteger(ctx,"choice"));
                return 1;
            }))));
    }

    @SubscribeEvent(priority=EventPriority.HIGH) public static void clicked(PlayerInteractEvent.RightClickBlock e){
        // On the client leave packet creation and the normal bed interaction alone.
        if(!(e.getEntity() instanceof ServerPlayer p)||!p.isShiftKeyDown()||!e.getItemStack().is(HEAD.get())
            ||!(e.getLevel().getBlockState(e.getPos()).getBlock() instanceof BedBlock))return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if(p.level().dimension()!=Level.OVERWORLD){msg(p,"overworld");return;}
        if(!available(p)||PENDING.containsKey(p.getUUID())){msg(p,"busy");return;}
        var origin=bed(p.serverLevel(),e.getPos(),false);
        if(origin==null){msg(p,"unsafe");return;}
        // Holding Use can deliver the same bed interaction more than once. Keep the already
        // published links and their original expiry while their source and bound stack are valid.
        var existing=MENUS.get(p.getUUID());
        if(existing!=null && existing.origin().equals(origin)
            && clock(p)<=existing.expires() && stillThere(p,existing))return;
        var destinations=beds(p).stream().filter(b->!b.pos().equals(origin.pos())).toList();
        if(destinations.isEmpty()){msg(p,"no_bed");return;}
        var menu=new Menu(UUID.randomUUID(),p.serverLevel(),origin,destinations,e.getHand(),e.getItemStack(),p.getInventory().selected,clock(p)+CHOOSING);
        MENUS.put(p.getUUID(),menu);
        msg(p,"choose");
        for(int i=0;i<destinations.size();i++){
            var b=destinations.get(i);
            long distance=Math.round(Math.hypot((double)b.pos().getX()-origin.pos().getX(),(double)b.pos().getZ()-origin.pos().getZ())/25)*25;
            var line=Component.translatable("riftstrata.rooster.row",Component.translatable("block.minecraft."+b.color()+"_bed"),
                Component.translatable(b.biome()),distance,Component.literal(b.sign()));
            int n=i;line.withStyle(s->s.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/riftstrata_rooster "+menu.token()+" "+n)));
            p.sendSystemMessage(line);
        }
        p.sendSystemMessage(Component.translatable("riftstrata.rooster.cancel").withStyle(s->s.withClickEvent(
            new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/riftstrata_rooster "+menu.token()+" -1"))));
    }

    private static boolean available(ServerPlayer p){
        return p.connection!=null&&!p.hasDisconnected()&&p.isAlive()&&!p.isSpectator()&&!p.isSleeping()&&!p.isPassenger()
          && p.level().dimension()==Level.OVERWORLD&&clock(p)>=COMBAT.getOrDefault(p.getUUID(),0L)&&clock(p)>=save(p).getLong(READY);
    }
    private static boolean stillThere(ServerPlayer p,Menu m){
        if(!available(p)||m.level()!=p.serverLevel()
            ||p.getItemInHand(m.hand())!=m.stack()||!m.stack().is(HEAD.get())
            ||m.hand()==InteractionHand.MAIN_HAND&&m.slot()!=p.getInventory().selected
            ||p.distanceToSqr(m.origin().pos().getX()+.5,m.origin().pos().getY()+.5,m.origin().pos().getZ()+.5)>30.25)return false;
        var source=bed(m.level(),m.origin().pos(),false);
        return source!=null&&source.facing()==m.origin().facing()&&source.color().equals(m.origin().color());
    }

    private static void select(ServerPlayer p,String token,int choice){
        var m=MENUS.get(p.getUUID());
        if(m==null||!m.token().toString().equals(token)){msg(p,"stale");return;}
        MENUS.remove(p.getUUID());
        if(choice==-1)return;
        if(clock(p)>m.expires()||choice>=m.destinations().size()||!stillThere(p,m)||PENDING.size()>=MAX_PENDING){
            msg(p,"stale");return;
        }
        var destination=m.destinations().get(choice);
        if(!m.level().getWorldBorder().isWithinBounds(destination.pos())){msg(p,"unsafe");return;}
        var required=requiredChunks(destination);
        var chunks=m.level().getChunkSource();
        if(allLoaded(m.level(),required)){complete(p,m,destination);return;}
        var footprint=new LinkedHashSet<ChunkPos>();
        // Radius-zero FULL tickets only for occupied geometry. Consult each ticket's immediate
        // neighborhood on disk first: originals must be already fully generated.
        for(var c:required)for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
            footprint.add(new ChunkPos(c.x+dx,c.z+dz));
        var list=new ArrayList<CompletableFuture<Optional<CompoundTag>>>(16);
        for(var n:footprint)
            if(chunks.getChunkNow(n.x,n.z)==null)list.add(chunks.chunkMap.read(n));
        PENDING.put(p.getUUID(),new Pending(m,destination,required,clock(p)+LOADING,List.copyOf(list)));
        msg(p,"loading");
    }

    private static List<ChunkPos> requiredChunks(Bed b){
        var out=new LinkedHashSet<ChunkPos>();
        var foot=b.pos().relative(b.facing().getOpposite());
        for(var end:List.of(b.pos(),foot)){
            out.add(new ChunkPos(end));
            for(var dir:Direction.Plane.HORIZONTAL)out.add(new ChunkPos(end.relative(dir)));
        }
        return List.copyOf(out);
    }
    private static boolean allLoaded(ServerLevel l,List<ChunkPos> needed){
        for(var c:needed)if(l.getChunkSource().getChunkNow(c.x,c.z)==null)return false;
        return true;
    }
    private static boolean boxLoaded(ServerLevel l,AABB box){
        int x0=Mth.floor(box.minX)>>4,z0=Mth.floor(box.minZ)>>4;
        int x1=Mth.floor(Math.nextDown(box.maxX))>>4,z1=Mth.floor(Math.nextDown(box.maxZ))>>4;
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)
            if(l.getChunkSource().getChunkNow(x,z)==null)return false;
        return true;
    }

    private static void release(UUID id){
        var q=PENDING.remove(id);
        if(q!=null)for(var c:q.tickets)
            q.menu.level().getChunkSource().removeRegionTicket(BED_TICKET,c,0,q.menu.token());
    }
    private static void pending(ServerPlayer p){
        var q=PENDING.get(p.getUUID());
        if(q==null)return;
        if(clock(p)>q.expires||!stillThere(p,q.menu)){
            release(p.getUUID());msg(p,"unsafe");return;
        }
        var chunks=q.menu.level().getChunkSource();
        if(!q.ticket){
            if(q.reads.stream().anyMatch(f->!f.isDone()))return;
            try{
                for(var f:q.reads){
                    var data=f.getNow(Optional.empty());
                    if(data.isEmpty()||!generated(data.get().getString("Status"))){
                        release(p.getUUID());msg(p,"not_generated");return;
                    }
                }
            }catch(RuntimeException ex){release(p.getUUID());msg(p,"not_generated");return;}
            for(var c:q.required)if(chunks.getChunkNow(c.x,c.z)==null){
                chunks.addRegionTicket(BED_TICKET,c,0,q.menu.token());
                q.tickets.add(c);
            }
            q.ticket=true;
        }
        if(allLoaded(q.menu.level(),q.required)){
            try{complete(p,q.menu,q.target);}finally{release(p.getUUID());}
        }
    }
    static boolean generated(String status){return status.equals("full")||status.equals("minecraft:full");}

    private static boolean dangerous(net.minecraft.world.level.block.state.BlockState s){
        return s.is(Blocks.FIRE)||s.is(Blocks.SOUL_FIRE)||s.is(Blocks.CACTUS)||s.is(Blocks.MAGMA_BLOCK)
              ||s.is(Blocks.CAMPFIRE)||s.is(Blocks.SOUL_CAMPFIRE)||s.is(Blocks.POWDER_SNOW)
              ||s.is(Blocks.SWEET_BERRY_BUSH)||s.is(Blocks.WITHER_ROSE)||s.is(Blocks.POINTED_DRIPSTONE)
              ||s.is(Blocks.NETHER_PORTAL)||s.is(Blocks.END_PORTAL)||s.is(Blocks.END_GATEWAY);
    }
    private static boolean safe(ServerLevel l, BlockPos p){
        var floor=p.below();var top=p.above();
        if(l.isOutsideBuildHeight(floor)||l.isOutsideBuildHeight(top)||!loaded(l,p)||!l.getWorldBorder().isWithinBounds(p))return false;
        var f=l.getBlockState(floor);var a=l.getBlockState(p);var b=l.getBlockState(top);
        return !dangerous(f)&&!dangerous(a)&&!dangerous(b)&&f.getFluidState().isEmpty()
            &&a.getFluidState().isEmpty()&&b.getFluidState().isEmpty()&&f.isFaceSturdy(l,floor,Direction.UP)
            &&a.getCollisionShape(l,p).isEmpty()&&b.getCollisionShape(l,top).isEmpty();
    }
    private static void complete(ServerPlayer p,Menu m,Bed target){
        var current=bed(m.level(),target.pos(),false);
        if(!stillThere(p,m)||current==null||current.facing()!=target.facing()||!current.color().equals(target.color())
            ||!p.serverLevel().getWorldBorder().isWithinBounds(target.pos())){msg(p,"unsafe");return;}
        BlockPos spot=null;
        var direction=m.level().getBlockState(target.pos()).getValue(BedBlock.FACING);
        var foot=target.pos().relative(direction.getOpposite());
        // Stay next to a real half: radius jumps cannot land beyond a sealed wall.
        search:for(int dy:new int[]{0,1,-1})for(var end:List.of(target.pos(),foot))for(var face:Direction.Plane.HORIZONTAL){
            var s=end.relative(face).above(dy);
            if(!safe(m.level(),s))continue;
            var box=p.getBoundingBox().move(s.getX()+.5-p.getX(),s.getY()-p.getY(),s.getZ()+.5-p.getZ());
            if(!boxLoaded(m.level(),box)||!m.level().noCollision(p,box))continue;
            spot=s;break search;
        }
        if(spot==null){msg(p,"unsafe");return;}
        if(!p.teleportTo(m.level(),spot.getX()+.5,spot.getY(),spot.getZ()+.5,Set.of(),p.getYRot(),p.getXRot())){
            msg(p,"unsafe");return;
        }
        m.stack().shrink(1);
        p.fallDistance=0;
        var data=save(p);data.putLong(READY,clock(p)+200);save(p,data);
        m.level().playSound(null,spot,CROW.get(),SoundSource.PLAYERS,.55f,1f);
        msg(p,"arrived");
    }

    @SubscribeEvent public static void onTick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        var m=MENUS.get(p.getUUID());if(m!=null&&clock(p)>m.expires())MENUS.remove(p.getUUID());
        remember(p);pending(p);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void hit(LivingHurtEvent e){
        if(e.getAmount()<=0)return;
        if(e.getEntity() instanceof ServerPlayer p)COMBAT.put(p.getUUID(),clock(p)+180);
        if(e.getSource().getEntity() instanceof ServerPlayer p)COMBAT.put(p.getUUID(),clock(p)+180);
    }
    @SubscribeEvent public static void bloodDrop(LivingDropsEvent e){
        if(!(e.getEntity() instanceof Mob m)||!(e.getSource().getEntity() instanceof ServerPlayer p)
            ||p.serverLevel()!=m.level()||!eventSpawn.test(m)||m.getPersistentData().getBoolean("riftstrataRoosterDropped"))return;
        m.getPersistentData().putBoolean("riftstrataRoosterDropped",true);
        if(m.getRandom().nextInt(40)==0)e.getDrops().add(new ItemEntity(m.level(),m.getX(),m.getY(),m.getZ(),new ItemStack(HEAD.get())));
    }
    private static void cleanup(Player p){var id=p.getUUID();MENUS.remove(id);release(id);LAST_SLEEP.remove(id);COMBAT.remove(id);}
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){cleanup(e.getEntity());}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){cleanup(e.getEntity());}
    @SubscribeEvent public static void death(LivingDeathEvent e){
        if(e.getEntity() instanceof ServerPlayer p)cleanup(p);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e){
        if(!(e.getLevel() instanceof ServerLevel l))return;
        for(var id:List.copyOf(PENDING.keySet())) if(PENDING.get(id).menu.level()==l)release(id);
        MENUS.entrySet().removeIf(x->x.getValue().level()==l);
    }
}
