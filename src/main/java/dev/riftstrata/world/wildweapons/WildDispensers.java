package dev.riftstrata.world.wildweapons;

import java.util.function.Supplier;
import net.minecraft.core.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.phys.Vec3;

/** Registers only on the vanilla dispenser. Vanilla droppers keep their normal item behavior. */
public final class WildDispensers {
    private WildDispensers() {}
    public static void register() {
        arrow(WildWeapons.SILVERLIGHT, WildArrow.Kind.SILVERLIGHT);
        arrow(WildWeapons.ARMOR_PIERCING, WildArrow.Kind.PIERCING);
        arrow(WildWeapons.RINGING, WildArrow.Kind.RINGING);
        DispenserBlock.registerBehavior(WildWeapons.HOLY_SALT.get(), behavior(false, () -> null));
        DispenserBlock.registerBehavior(WildWeapons.CORROSION.get(), behavior(false, () -> null));
    }
    private static void arrow(Supplier<? extends net.minecraft.world.item.Item> item, WildArrow.Kind kind) {
        DispenserBlock.registerBehavior(item.get(), behavior(true, () -> kind));
    }
    private static DefaultDispenseItemBehavior behavior(boolean arrow, Supplier<WildArrow.Kind> kind) {
        return new DefaultDispenseItemBehavior() {
            @Override protected ItemStack execute(BlockSource source, ItemStack stack) {
                var level = source.getLevel();
                var outlet = DispenserBlock.getDispensePosition(source);
                var direction = source.getBlockState().getValue(DispenserBlock.FACING);
                var at = new Vec3(outlet.x(), outlet.y(), outlet.z());
                var mouth = level.getChunkSource().getChunkNow(net.minecraft.core.SectionPos.blockToSectionCoord(at.x),
                    net.minecraft.core.SectionPos.blockToSectionCoord(at.z));
                if (stack.isEmpty() || mouth == null) return stack;
                Projectile shot = arrow ? WildArrow.dispensed(level, at, kind.get())
                    : WildBottle.dispensed(level, at, stack.copyWithCount(1));
                shot.shoot(direction.getStepX(), direction.getStepY() + .1, direction.getStepZ(), arrow ? 1.1f : .85f, arrow ? 6 : 2);
                // No extra shrink, fake player, item-drop fallback or duplicate shot on spawn cancellation.
                if (level.addFreshEntity(shot)) stack.shrink(1);
                return stack;
            }
        };
    }
}
