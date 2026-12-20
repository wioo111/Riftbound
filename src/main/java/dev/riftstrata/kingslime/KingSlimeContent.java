package dev.riftstrata.kingslime;

import dev.riftstrata.Riftstrata;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;

public final class KingSlimeContent {
    private static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Riftstrata.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Riftstrata.ID);
    public static final RegistryObject<EntityType<KingSlime>> KING=ENTITIES.register("king_slime",
        () -> EntityType.Builder.of(KingSlime::new,MobCategory.MONSTER).sized(4.2f,2.688f)
            .clientTrackingRange(10).updateInterval(1).build("riftstrata:king_slime"));
    public static final RegistryObject<EntityType<CrownSlime>> MINION=ENTITIES.register("crown_slime",
        () -> EntityType.Builder.of(CrownSlime::new,MobCategory.MONSTER).sized(.52f,.52f)
            .clientTrackingRange(5).updateInterval(3).build("riftstrata:crown_slime"));
    public static final RegistryObject<Item> CROWN=ITEMS.register("slime_crown",Crown::new);
    public static final RegistryObject<Item> HOPPER=ITEMS.register("gel_hopper",GelHopper::new);
    public static final RegistryObject<Item> EGG=ITEMS.register("king_slime_spawn_egg",
        () -> new ForgeSpawnEggItem(KING,0x358ac8,0xe6c358,new Item.Properties()));

    private KingSlimeContent() {}

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener(KingSlimeContent::attributes);
        bus.addListener(KingSlimeContent::creative);
    }

    private static void attributes(EntityAttributeCreationEvent e) {
        e.put(KING.get(),KingSlime.attributes().build());
        // Vanilla Slime.setSize writes its attack attribute as well as health and speed.
        e.put(MINION.get(),Monster.createMonsterAttributes().build());
    }

    private static void creative(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey()==CreativeModeTabs.SPAWN_EGGS) e.accept(EGG.get());
        if (e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES) {
            e.accept(CROWN.get());
            e.accept(HOPPER.get());
        }
    }

    private static void hint(java.util.List<Component> tips,String key) {
        tips.add(Component.translatable("riftstrata.king_slime."+key).withStyle(net.minecraft.ChatFormatting.AQUA));
    }

    private static final class Crown extends Item {
        Crown() { super(new Properties().rarity(Rarity.UNCOMMON).stacksTo(16)); }
        @Override public void appendHoverText(ItemStack stack,Level level,java.util.List<Component> tips,TooltipFlag flag) {
            hint(tips,"crown_hint");
        }
        @Override public InteractionResult useOn(UseOnContext context) {
            var player=context.getPlayer();
            var level=context.getLevel();
            if (player==null) return InteractionResult.PASS;
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            var world=(ServerLevel)level;
            if (world.getDifficulty()==Difficulty.PEACEFUL) return refuse(context,"non_peaceful");
            if (context.getClickedFace()!=Direction.UP) return refuse(context,"top_face");
            long time=Math.floorMod(world.getDayTime(),24000L);
            if (world.dimension()!=net.minecraft.world.level.Level.OVERWORLD) return refuse(context,"overworld");
            if (time<13000 || time>=23000) return refuse(context,"wait_night");
            if (!dev.riftstrata.WildEncounters.swamp(world,context.getClickedPos().above())) return refuse(context,"swamp");
            KingSlime boss=KING.get().create(world);
            if (boss==null) return refuse(context,"unavailable");
            Vec3 pos=Vec3.atBottomCenterOf(context.getClickedPos().above());
            boss.moveTo(pos.x,pos.y,pos.z,player.getYRot()+180,0);
            if (!KingSlime.placement(world,boss,pos)) return refuse(context,"ground");
            if (!world.getEntitiesOfClass(KingSlime.class,boss.getBoundingBox().inflate(32),KingSlime::isAlive).isEmpty())
                return refuse(context,"nearby");
            if (!world.addFreshEntity(boss)) return refuse(context,"unavailable");
            if (!player.getAbilities().instabuild) context.getItemInHand().shrink(1);
            boss.beginArrival();
            boss.playSound(SoundEvents.SLIME_JUMP,1.4f,.5f);
            return InteractionResult.CONSUME;
        }
        private InteractionResult refuse(UseOnContext context,String reason) {
            context.getPlayer().displayClientMessage(Component.translatable("riftstrata.king_slime."+reason),true);
            return InteractionResult.FAIL;
        }
    }

    private static final class GelHopper extends Item {
        private static final String LANDING="RiftstrataGelLanding";
        GelHopper() { super(new Properties().rarity(Rarity.UNCOMMON).durability(120)); }

        @Override public void appendHoverText(ItemStack stack,Level level,java.util.List<Component> tips,TooltipFlag flag) {
            hint(tips,"hopper_hint");
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level,net.minecraft.world.entity.player.Player player,InteractionHand hand) {
            ItemStack stack=player.getItemInHand(hand);
            if (!player.onGround() || player.isInWater() || player.isInLava() || player.isPassenger()
                    || player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide()) {
                Vec3 heading=Vec3.directionFromRotation(0,player.getYRot());
                player.setDeltaMovement(heading.x*.54,.80,heading.z*.54);
                player.hurtMarked=true;
                player.getPersistentData().putLong(LANDING,level.getGameTime()+42);
                player.getPersistentData().putString(LANDING+"Dimension",level.dimension().location().toString());
                player.getCooldowns().addCooldown(this,65);
                if (!player.getAbilities().instabuild) stack.hurtAndBreak(1,player,p -> p.broadcastBreakEvent(hand));
                player.playSound(SoundEvents.SLIME_JUMP,1,.82f);
            }
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide());
        }
    }

    @Mod.EventBusSubscriber(modid=Riftstrata.ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
    public static final class GelLanding {
        @SubscribeEvent public static void fall(LivingFallEvent event) {
            if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)) return;
            var tag=player.getPersistentData();
            if (!tag.contains(GelHopper.LANDING)) return;
            long until=tag.getLong(GelHopper.LANDING);
            String dimension=tag.getString(GelHopper.LANDING+"Dimension");
            tag.remove(GelHopper.LANDING);
            tag.remove(GelHopper.LANDING+"Dimension");
            if (dimension.equals(player.level().dimension().location().toString())
                    && until>player.level().getGameTime() && until-player.level().getGameTime()<=42)
                event.setDamageMultiplier(event.getDamageMultiplier()*.40f);
        }
    }
}
