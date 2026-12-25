package dev.riftstrata;

import dev.riftstrata.progression.PlayerProgression;
import dev.riftstrata.progression.ProgressionContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.joml.Vector3f;
import java.util.List;

public final class DestroyerContent {
    private static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Riftstrata.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Riftstrata.ID);
    public static final RegistryObject<EntityType<Destroyer>> TYPE=ENTITIES.register("the_destroyer",
        ()->EntityType.Builder.<Destroyer>of(Destroyer::new,MobCategory.MONSTER).sized(1.55f,1.5f)
            .clientTrackingRange(13).updateInterval(2).build("riftstrata:the_destroyer"));
    public static final RegistryObject<EntityType<Destroyer>> PART=ENTITIES.register("destroyer_segment",
        ()->EntityType.Builder.<Destroyer>of(Destroyer::new,MobCategory.MONSTER).sized(1.39f,1.34f)
            .noSave().clientTrackingRange(9).updateInterval(2).build("riftstrata:destroyer_segment"));
    public static final RegistryObject<EntityType<Destroyer>> PROBE=ENTITIES.register("destroyer_probe",
        ()->EntityType.Builder.<Destroyer>of(Destroyer::new,MobCategory.MISC).sized(.71f,.64f)
            .noSave().clientTrackingRange(9).updateInterval(2).build("riftstrata:destroyer_probe"));
    public static final RegistryObject<Item> EGG=ITEMS.register("the_destroyer_spawn_egg",
        ()->new ForgeSpawnEggItem(TYPE,0x434855,0xff3d55,new Item.Properties()));
    public static final RegistryObject<Item> WORM=ITEMS.register("mechanical_worm",MechanicalWorm::new);
    public static final RegistryObject<Item> PRISM=ITEMS.register("destroyer_prism",
        ()->new HintedItem(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> LANCE=ITEMS.register("prism_lance",PrismLance::new);
    /** Use the actual type so enchantment categories need not resolve a deferred registry early. */
    public static boolean isPrismLance(Item item) { return item instanceof PrismLance; }
    private DestroyerContent() {}
    static void register(IEventBus bus) {
        ENTITIES.register(bus); ITEMS.register(bus);
        bus.addListener(DestroyerContent::attributes);
        bus.addListener(DestroyerContent::creative);
    }
    private static void attributes(EntityAttributeCreationEvent e) {
        e.put(TYPE.get(),Destroyer.attributes(330).add(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR,4).build());
        e.put(PART.get(),Destroyer.attributes(2).build());
        e.put(PROBE.get(),Destroyer.attributes(16).build());
    }
    private static void creative(BuildCreativeModeTabContentsEvent e) {
        if(e.getTabKey()==CreativeModeTabs.SPAWN_EGGS) e.accept(EGG.get());
        if(e.getTabKey()==CreativeModeTabs.INGREDIENTS) e.accept(PRISM.get());
        if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(WORM.get());
        if(e.getTabKey()==CreativeModeTabs.COMBAT) e.accept(LANCE.get());
    }

    private static final class MechanicalWorm extends dev.riftstrata.world.ResonantItem {
        MechanicalWorm() { super(new Properties().rarity(Rarity.UNCOMMON).stacksTo(16),
            "ancient_waystation",net.minecraft.world.level.block.Blocks.REDSTONE_LAMP,
            net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED,40); }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
            var stack=player.getItemInHand(hand);
            if(level.isClientSide) return InteractionResultHolder.success(stack);
            if (level.dimension()!=Level.OVERWORLD) return fail(player,stack,"riftstrata.ritual.overworld");
            if (!Destroyer.night(level)) return fail(player,stack,"riftstrata.destroyer.wait_night");
            if (level.getDifficulty()==Difficulty.PEACEFUL) return fail(player,stack,"riftstrata.ritual.non_peaceful");
            if (!player.onGround()) return fail(player,stack,"riftstrata.ritual.stand");
            if (!level.getEntities(TYPE.get(),player.getBoundingBox().inflate(72),Destroyer::isAlive).isEmpty())
                return fail(player,stack,"riftstrata.destroyer.near");
            var lamp=player.blockPosition().below();
            if (!level.canSeeSky(lamp.above())) return fail(player,stack,"riftstrata.destroyer.open_sky");
            if (!level.getBlockState(lamp).is(net.minecraft.world.level.block.Blocks.REDSTONE_LAMP))
                return fail(player,stack,"riftstrata.destroyer.stand_lamp");
            if (!level.hasNeighborSignal(lamp)) return fail(player,stack,"riftstrata.destroyer.power_lamp");
            var look=player.getLookAngle().multiply(1,0,1).normalize();
            var at=player.position().add(look.scale(7)).add(0,-2.1,0);
            var origin = BlockPos.containing(at);
            if (!level.hasChunkAt(origin)) return fail(player,stack,"riftstrata.ritual.wait_for_chunks");
            if (!level.getWorldBorder().isWithinBounds(origin))
                return fail(player,stack,"riftstrata.destroyer.face_inward");
            if (at.y<level.getMinBuildHeight()+2)
                return fail(player,stack,"riftstrata.destroyer.above_bottom");
            var boss=TYPE.get().create(level);
            if(boss==null) return fail(player,stack,"riftstrata.destroyer.retry");
            boss.moveTo(at.x,at.y,at.z,player.getYRot(),0);
            if(!level.addFreshEntity(boss)) return fail(player,stack,"riftstrata.destroyer.retry");
            commit(player,stack);
            boss.beginArrival();
            boss.playSound(SoundEvents.WARDEN_ROAR,1.1f,1.4f);
            player.displayClientMessage(Component.translatable("riftstrata.destroyer.arrived"),true);
            return InteractionResultHolder.consume(stack);
        }
        private static InteractionResultHolder<ItemStack> fail(Player player,ItemStack stack,String message) {
            player.displayClientMessage(Component.translatable(message),true);
            return InteractionResultHolder.fail(stack);
        }
    }
    private static final class PrismLance extends Item {
        private static final int COST=14, COOLDOWN=27;
        private static final DustParticleOptions TRACE=new DustParticleOptions(new Vector3f(1f,.33f,.08f),1.1f);
        PrismLance() { super(new Properties().rarity(Rarity.RARE).durability(420)); }
        @Override public int getEnchantmentValue() { return 17; }
        @Override public boolean isEnchantable(ItemStack stack) { return stack.getCount()==1; }
        @Override public void appendHoverText(ItemStack item,Level level,List<Component> lines,TooltipFlag flag) {
            lines.add(Component.translatable("item.riftstrata.prism_lance.hint"));
            lines.add(Component.translatable("riftstrata.progression.spell_cost",
                PlayerProgression.castCost(item, COST), Double.toString(COOLDOWN / 20.0))
                .withStyle(net.minecraft.ChatFormatting.AQUA));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
            ItemStack stack=player.getItemInHand(hand);
            if(player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
            if(player instanceof ServerPlayer caster) {
                var server=caster.serverLevel();
                Vec3 start=caster.getEyePosition(), end=start.add(caster.getLookAngle().scale(24));
                var cast = PrismCastGate.attempt(Destroyer.loadedRay(server, start, end),
                    () -> PlayerProgression.cast(caster, stack, COST, COOLDOWN));
                if (cast == PrismCastGate.Outcome.WAIT_FOR_TERRAIN)
                    caster.displayClientMessage(Component.translatableWithFallback("riftstrata.prism.wait_for_terrain",
                        "Terrain ahead is still loading. Move closer and try again."), true);
                if (cast != PrismCastGate.Outcome.FIRED) return InteractionResultHolder.fail(stack);
                end=server.clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,caster)).getLocation();
                var target=ProjectileUtil.getEntityHitResult(server,caster,start,end,new AABB(start,end).inflate(.55),
                    e->e instanceof LivingEntity living && living.isAlive() && e instanceof Enemy && e.isPickable());
                if(target!=null && target.getEntity() instanceof LivingEntity living) {
                    float health = living.getHealth(), absorption = living.getAbsorptionAmount();
                    boolean accepted = living.hurt(caster.damageSources().indirectMagic(caster,caster),
                        ProgressionContent.spellDamage(caster,stack,11.5f));
                    end=target.getLocation();
                    if (accepted && (living.getHealth() < health || living.getAbsorptionAmount() < absorption))
                        server.sendParticles(ParticleTypes.CRIT, end.x, end.y, end.z, 5, .15, .15, .15, .05);
                }
                for(int i=1;i<=18;i++) {
                    var at=start.lerp(end,i/18d);
                    server.sendParticles(TRACE,at.x,at.y,at.z,1,0,0,0,0);
                }
                server.playSound(null,caster.blockPosition(),SoundEvents.FIREWORK_ROCKET_BLAST,caster.getSoundSource(),.55f,1.75f);
                stack.hurtAndBreak(1,caster,e->e.broadcastBreakEvent(hand));
            }
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
    }
}
