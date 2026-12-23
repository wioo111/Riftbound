package privateqa.collections;

import java.util.List;
import java.util.Objects;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.RecordItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("riftcraftscollectionsqa")
public final class CollectionsObserver {
    private static final String[] MOTIFS={"crown","gaze","winter_horn","ring_serpent","veins","gear","deep_tide","moonwheel"};
    private static final String[] SONGS={"record_snowline","record_last_bell","record_purple_earth","record_sunken_ship","record_stars_fall"};
    private static final int[] TICKS={1440,1400,1360,1520,1600};
    private static final int[] SIGNAL={3,5,7,9,11};
    private static int count;
    private record Playback(ServerLevel world,BlockPos pos,long begun,RecordItem disc) {}
    private static Playback playback;
    public CollectionsObserver(){MinecraftForge.EVENT_BUS.register(CollectionsObserver.class);}
    private static void check(boolean ok,String label){
        if(!ok)throw new AssertionError(label);
        System.out.println("CRAFTS9_NATIVE_ASSERT "+(++count)+" "+label);
    }
    private static ItemStack item(String path) {
        return new ItemStack(Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata",path))));
    }
    private static void loom(ServerLevel world,Player player,BlockPos pos){
        world.setBlockAndUpdate(pos,Blocks.LOOM.defaultBlockState());
        var location=ContainerLevelAccess.create(world,pos);
        ItemStack selected=ItemStack.EMPTY;
        for(String motif:MOTIFS) {
            var menu=new LoomMenu(1,player.getInventory(),location);
            var template=item("pattern_"+motif);
            menu.getBannerSlot().set(new ItemStack(Items.GREEN_BANNER));
            menu.getDyeSlot().set(new ItemStack(Items.YELLOW_DYE));
            menu.getPatternSlot().set(template);
            var matching=menu.getSelectablePatterns();
            check(matching.size()==1&&matching.get(0).unwrapKey().orElseThrow().location().equals(new ResourceLocation("riftstrata","crafts_"+motif)),
                  "native tagged loom selector "+motif);
            check(menu.clickMenuButton(player,0),"native click accepted "+motif);
            var result=menu.getResultSlot().remove(1);
            check(!result.isEmpty()&&BannerBlockEntity.getPatternCount(result)==1,"native banner contains motif "+motif);
            var data=BlockItem.getBlockEntityData(result);
            var rendering=BannerBlockEntity.createPatterns(DyeColor.GREEN,data.getList("Patterns",10));
            check(rendering.size()==2&&rendering.get(1).getFirst().equals(matching.get(0))&&rendering.get(1).getSecond()==DyeColor.YELLOW,
                  "native saved pattern hash round trip "+motif);
            menu.getResultSlot().onTake(player,result);
            check(menu.getPatternSlot().getItem()==template&&menu.getDyeSlot().getItem().isEmpty()&&menu.getBannerSlot().getItem().isEmpty(),
                  "native loom takes 1 flag/dye and retains pattern "+motif);
            selected=result;
        }
        // Real six-layer cap and world block placement path for each motif.
        for(String motif:MOTIFS){
          ItemStack flag=new ItemStack(Items.GREEN_BANNER);
          for(int j=0;j<6;j++){
            var layer=new LoomMenu(3,player.getInventory(),location);
            layer.getBannerSlot().set(flag);layer.getDyeSlot().set(new ItemStack(Items.YELLOW_DYE));layer.getPatternSlot().set(item("pattern_"+motif));layer.clickMenuButton(player,0);
            flag=layer.getResultSlot().getItem().copy();
            check(BannerBlockEntity.getPatternCount(flag)==j+1,"native banner layer count "+motif+" "+(j+1));
          }
          var seventh=new LoomMenu(4,player.getInventory(),location);seventh.getBannerSlot().set(flag);seventh.getDyeSlot().set(new ItemStack(Items.RED_DYE));seventh.getPatternSlot().set(item("pattern_"+motif));
          check(seventh.getResultSlot().getItem().isEmpty()&&seventh.getSelectedBannerPatternIndex()==-1,"native seventh layer rejected "+motif);
          var at=pos.offset(0,0,4+java.util.Arrays.asList(MOTIFS).indexOf(motif)*2);
          world.setBlockAndUpdate(at.below(),Blocks.STONE.defaultBlockState());player.setItemInHand(InteractionHand.MAIN_HAND,flag);
          var use=flag.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(at.below()),Direction.UP,at.below(),false)));
          check(use.consumesAction()&&world.getBlockEntity(at) instanceof BannerBlockEntity,"actual native world placement "+motif);
          var box=(BannerBlockEntity)world.getBlockEntity(at);
          check(BannerBlockEntity.getPatternCount(box.getItem())==6,"saved world banner six layers "+motif);
        }
        var normal=new LoomMenu(2,player.getInventory(),location);
        normal.getBannerSlot().set(new ItemStack(Items.GREEN_BANNER));
        normal.getDyeSlot().set(new ItemStack(Items.RED_DYE));
        normal.getPatternSlot().set(new ItemStack(Items.FLOWER_BANNER_PATTERN));
        check(!normal.getSelectablePatterns().isEmpty()&&normal.clickMenuButton(player,0)&&normal.getResultSlot().hasItem(),"existing flower template usable");
        var grid=new TransientCraftingContainer(new AbstractContainerMenu(null,0){
            public ItemStack quickMoveStack(Player p,int ix){return ItemStack.EMPTY;}
            public boolean stillValid(Player p){return true;}
        },3,3);
        grid.setItem(0,selected.copy());
        grid.setItem(1,new ItemStack(Items.GREEN_BANNER));
        var dup=world.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,grid,world).orElseThrow();
        check(BannerBlockEntity.getPatternCount(dup.assemble(grid,world.registryAccess()))==1&&dup.getRemainingItems(grid).get(0).is(Items.GREEN_BANNER),"native banner copy retains original");
        grid.setItem(1,new ItemStack(Items.SHIELD));
        var shield=world.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,grid,world).orElseThrow().assemble(grid,world.registryAccess());
        check(shield.is(Items.SHIELD)&&BannerBlockEntity.getPatternCount(shield)==1,"native shield receives same pattern");
    }
    private static void record(ServerLevel world,Player player,BlockPos p,int i) {
        world.setBlockAndUpdate(p,Blocks.JUKEBOX.defaultBlockState());
        var stack=item(SONGS[i]);
        var disc=(RecordItem)stack.getItem();
        var target=new BlockHitResult(Vec3.atCenterOf(p),Direction.UP,p,false);
        player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var result=disc.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,target));
        var box=(JukeboxBlockEntity)world.getBlockEntity(p);
        var state=world.getBlockState(p);
        check(result.consumesAction()&&stack.isEmpty()&&box.getItem(0).is(disc)&&box.isRecordPlaying(),"native disc consumed exactly once and plays "+SONGS[i]);
        check(state.getAnalogOutputSignal(world,p)==SIGNAL[i]&&disc.getLengthInTicks()==TICKS[i]&&disc.getSound().getLocation().equals(new ResourceLocation("riftstrata",SONGS[i])),
              "native jukebox comparator/duration/sound "+SONGS[i]);
        var hopper=new net.minecraft.world.level.block.entity.HopperBlockEntity(p.below(),Blocks.HOPPER.defaultBlockState());
        check(box.canTakeItem(hopper,0,box.getItem(0)),"native empty hopper accepts this record "+SONGS[i]);
        for(int slot=0;slot<hopper.getContainerSize();slot++)hopper.setItem(slot,new ItemStack(Items.COBBLESTONE,64));
        check(!box.canTakeItem(hopper,0,box.getItem(0)),"native full hopper rejects this record "+SONGS[i]);
        if(i==0) {
            // Advance actual box ticker on an isolated lab jukebox; not elapsed wall time.
            for(int t=0;t<TICKS[i]+25;t++)JukeboxBlockEntity.playRecordTick(world,p,state,box);
            check(!box.isRecordPlaying()&&box.getItem(0).is(disc),"native duration stops without destroying disc");
        }
        state.use(world,player,InteractionHand.MAIN_HAND,target);
        var drops=world.getEntitiesOfClass(ItemEntity.class,new AABB(p).inflate(2),e->e.getItem().is(disc));
        check(box.getItem(0).isEmpty()&&!box.isRecordPlaying()&&drops.size()==1&&drops.get(0).getItem().getCount()==1,
              "native eject stops and returns same disc once "+SONGS[i]);
        drops.forEach(ItemEntity::discard);
    }
    @SubscribeEvent public static void playing(TickEvent.LevelTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || playback==null || e.level!=playback.world())return;
        var job=playback;
        var world=job.world();
        long elapsed=world.getGameTime()-job.begun();
        try {
            var box=(JukeboxBlockEntity)world.getBlockEntity(job.pos());
            if(box==null||!box.getItem(0).is(job.disc()))throw new AssertionError("premature disappearance");
            if (elapsed==20)System.out.println("CRAFTS9_DURATION_PLAYING elapsed="+elapsed);
            if (!box.isRecordPlaying()){
                int length=job.disc().getLengthInTicks();
                if (elapsed<length || elapsed>length+24)throw new AssertionError("stop time "+elapsed+" vs "+length);
                System.out.println("CRAFTS9_DURATION_PASS ticks="+elapsed+" record_still_present=true");
                playback=null;
            } else if(elapsed>job.disc().getLengthInTicks()+40)throw new AssertionError("record failed to stop");
        } catch(Throwable error){
            System.out.println("CRAFTS9_DURATION_FAIL "+error);
            playback=null;
        }
    }

    private static final java.util.Map<Integer,Playback> jobs=new java.util.HashMap<>();
    @SubscribeEvent public static void allPlaying(TickEvent.LevelTickEvent e){
      if(e.phase!=TickEvent.Phase.END||jobs.isEmpty())return;
      var it=jobs.entrySet().iterator();
      while(it.hasNext()){
        var n=it.next();var job=n.getValue();if(e.level!=job.world())continue;
        try{
          var world=job.world();var elapsed=world.getGameTime()-job.begun();
          var be=(JukeboxBlockEntity)world.getBlockEntity(job.pos());
          if(be==null||!be.getItem(0).is(job.disc()))throw new AssertionError("native disc disappeared");
          if(!be.isRecordPlaying()){
            int ticks=job.disc().getLengthInTicks();
            if(elapsed<ticks||elapsed>ticks+24)throw new AssertionError("duration mismatch "+elapsed+" vs "+ticks);
            System.out.println("COLL289_DURATION_PASS "+SONGS[n.getKey()]+" elapsed="+elapsed+" expected="+ticks+" record_still_present=true");it.remove();
          }else if(elapsed>job.disc().getLengthInTicks()+40)throw new AssertionError("native playback failed to stop "+SONGS[n.getKey()]);
        }catch(Throwable x){System.out.println("COLL289_DURATION_FAIL "+x);jobs.clear();return;}
      }
      if(jobs.isEmpty())System.out.println("COLL289_ALL_DURATIONS_PASS");
    }
    private static void startAll(ServerLevel world,BlockPos p){
      var player=FakePlayerFactory.getMinecraft(world);
      jobs.clear();
      for(int i=0;i<5;i++){
        var q=p.offset(i*3,0,0);world.setBlockAndUpdate(q,Blocks.JUKEBOX.defaultBlockState());
        var stack=item(SONGS[i]);var disc=(RecordItem)stack.getItem();player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var use=disc.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(q),Direction.UP,q,false)));
        var be=(JukeboxBlockEntity)world.getBlockEntity(q);
        check(use.consumesAction()&&be.isRecordPlaying()&&be.getItem(0).is(disc),"actual start native timer "+SONGS[i]);
        jobs.put(i,new Playback(world,q,world.getGameTime(),disc));
      }
    }
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        if(!Boolean.getBoolean("riftstrata.crafts9.qa"))return;
        event.getDispatcher().register(Commands.literal("collections289alltime").requires(c->c.hasPermission(4)).executes(c->{startAll(c.getSource().getLevel(),BlockPos.containing(c.getSource().getPosition()));return 1;}));
        event.getDispatcher().register(Commands.literal("riftcrafts9probe").requires(c->c.hasPermission(4)).executes(ctx->{
            var world=ctx.getSource().getLevel();
            if(!world.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().contains("Synthetic"))throw new IllegalStateException("explicit private Synthetic world only");
            var p=BlockPos.containing(ctx.getSource().getPosition());
            if(p.getY()<250||p.getY()>315)throw new IllegalArgumentException("only isolated sky pads");
            count=0;
            try{
                var player=FakePlayerFactory.getMinecraft(world);
                loom(world,player,p);
                for(int i=0;i<5;i++)record(world,player,p.offset(i*4+4,0,0),i);
                System.out.println("CRAFTS9_NATIVE_PASS "+count);
            }catch(Throwable fail){
                fail.printStackTrace();
                System.out.println("CRAFTS9_NATIVE_FAIL "+fail);
                return 0;
            }
            return 1;
        }));
        event.getDispatcher().register(Commands.literal("riftcrafts9duration").requires(c->c.hasPermission(4)).executes(ctx->{
            var world=ctx.getSource().getLevel();
            if(!world.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().contains("Synthetic"))throw new IllegalStateException("explicit private Synthetic world only");
            var p=BlockPos.containing(ctx.getSource().getPosition());
            if(p.getY()<250||p.getY()>315||playback!=null)throw new IllegalArgumentException("only isolated sky pads");
            world.setBlockAndUpdate(p,Blocks.JUKEBOX.defaultBlockState());
            var player=FakePlayerFactory.getMinecraft(world);
            var stack=item(SONGS[2]); // 68 second track; allow its native world ticks to run.
            var disc=(RecordItem)stack.getItem();
            player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var result=disc.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(p),Direction.UP,p,false)));
            var box=(JukeboxBlockEntity)world.getBlockEntity(p);
            if(!result.consumesAction()||!stack.isEmpty()||!box.getItem(0).is(disc)||!box.isRecordPlaying()){
                System.out.println("CRAFTS9_DURATION_FAIL did not start");
                return 0;
            }
            playback=new Playback(world,p,world.getGameTime(),disc);
            System.out.println("CRAFTS9_DURATION_START "+world.getGameTime());
            return 1;
        }));
    }
}
