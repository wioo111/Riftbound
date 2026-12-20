package dev.riftstrata.world;

import dev.riftstrata.HintedItem;
import dev.riftstrata.Riftstrata;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** A portable blessing from a real structure. No polling or changes to generated blocks. */
public abstract class ResonantItem extends HintedItem {
    private static final String KEY="RiftstrataAttuned";
    private final ResourceLocation structure;
    private final Block focus;
    private final MobEffect effect;
    private final int duration;

    protected ResonantItem(Properties properties,String structure,Block focus,MobEffect effect,int seconds) {
        super(properties);
        this.structure=new ResourceLocation(Riftstrata.ID,structure);
        this.focus=focus;
        this.effect=effect;
        this.duration=seconds*20;
    }

    private boolean attuned(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean(KEY);
    }
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flags) {
        super.appendHoverText(stack,level,lines,flags);
        lines.add(Component.translatable(attuned(stack)?"riftstrata.attuned":getDescriptionId()+".attune",
            effect.getDisplayName(),duration/20).withStyle(ChatFormatting.AQUA));
    }

    private boolean inside(ServerLevel world,BlockPos pos) {
        if(world.dimension()!=Level.OVERWORLD) return false;
        var type=world.registryAccess().registryOrThrow(Registries.STRUCTURE).get(structure);
        var chunks=world.getChunkSource();
        var chunk=chunks.getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(type==null || chunk==null) return false;
        // Avoid StructureManager fetching an unloaded start chunk.
        var refs=chunk.getReferencesForStructure(type);
        if(refs.size()>8) return false;
        for(var it=refs.iterator();it.hasNext();) {
            long id=it.nextLong();
            var origin=chunks.getChunkNow(ChunkPos.getX(id),ChunkPos.getZ(id));
            if(origin==null) continue;
            var start=origin.getStartForStructure(type);
            if(start==null || !start.isValid()) continue;
            for(var piece:start.getPieces()) if(piece.getBoundingBox().isInside(pos)) return true;
        }
        return false;
    }

    @Override public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext context) {
        var p=context.getPlayer();
        if(p==null || !p.isShiftKeyDown()) return InteractionResult.PASS;
        if(!(context.getLevel() instanceof ServerLevel world)) return InteractionResult.SUCCESS;
        var pos=context.getClickedPos();
        if(!attuned(stack)) {
            if(!world.getBlockState(pos).is(focus) || !inside(world,pos)) {
                p.displayClientMessage(Component.translatable(getDescriptionId()+".attune",
                    effect.getDisplayName(),duration/20),true);
                return InteractionResult.FAIL;
            }
            // The whole stack visits the site. Each unit still pays the full summon cost.
            stack.getOrCreateTag().putBoolean(KEY,true);
            world.sendParticles(ParticleTypes.ENCHANT,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,28,.6,.4,.6,.3);
            world.playSound(null,pos,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,1.5f,.82f);
        }
        p.displayClientMessage(Component.translatable("riftstrata.attuned",effect.getDisplayName(),duration/20),true);
        return InteractionResult.CONSUME;
    }

    protected void commit(Player player,ItemStack stack) {
        if(attuned(stack)) player.addEffect(new MobEffectInstance(effect,duration));
        if(!player.getAbilities().instabuild) stack.shrink(1);
    }
}
