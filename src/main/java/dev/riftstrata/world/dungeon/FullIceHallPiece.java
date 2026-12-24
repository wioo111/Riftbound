package dev.riftstrata.world.dungeon;

import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Native pool piece plus one persistent, once-only whole-hall admission.
 * Its decision belongs to the actual root chunk, not a global worldgen cache.
 * Every independent clip reads the same root piece; normal save/reload keeps the decision.
 */
final class FullIceHallPiece extends PoolElementStructurePiece {
    private static final int FORMAT=1, PENDING=0, APPROVED=1, REJECTED=-1;
    private static final DeferredRegister<StructurePieceType> TYPES=DeferredRegister.create(Registries.STRUCTURE_PIECE,"riftstrata");
    private static final RegistryObject<StructurePieceType> TYPE=TYPES.register("full_ice_hall",()->FullIceHallPiece::new);
    private int admission=PENDING;

    static void register(IEventBus bus){TYPES.register(bus);}
    FullIceHallPiece(StructureTemplateManager manager,StructurePoolElement element,BlockPos origin,int ground,Rotation rotation,BoundingBox bounds){
        super(manager,element,origin,ground,rotation,bounds);
    }
    private FullIceHallPiece(StructurePieceSerializationContext context,CompoundTag tag){
        super(context,tag);
        // Unknown/invalid/old tags never enable placement.
        if(!tag.contains("FullIceFormat",Tag.TAG_INT)||tag.getInt("FullIceFormat")!=FORMAT||!tag.contains("FullIceAdmission",Tag.TAG_INT))admission=REJECTED;
        else {
            int saved=tag.getInt("FullIceAdmission");
            admission=saved==APPROVED||saved==PENDING?saved:REJECTED;
        }
    }
    // In Forge 1.20.1 StructurePiece.createTag() calls virtual getType(), then virtual
    // addAdditionalSaveData(); the original pool-element NBT is retained unchanged.
    @Override public StructurePieceType getType(){return TYPE.get();}
    @Override protected synchronized void addAdditionalSaveData(StructurePieceSerializationContext context,CompoundTag tag){
        super.addAdditionalSaveData(context,tag);
        tag.putInt("FullIceFormat",FORMAT);
        tag.putInt("FullIceAdmission",admission);
    }

    /** Called only with the native canonical root piece obtained from its supplied chunk.
     * First caller tests the full four-chunk actual geometry before any hall block write.
     * Later callers MUST NOT repeat the mutable terrain check; vanilla ore/decoration
     * runs between independently clipped FEATURES tasks.
     */
    synchronized boolean admit(ChunkAccess root,BooleanSupplier fullPreflight){
        if(admission==PENDING){
            boolean accepted=false;
            try{accepted=fullPreflight.getAsBoolean();}catch(RuntimeException unexpected){accepted=false;}
            admission=accepted?APPROVED:REJECTED;
            root.setUnsaved(true);
        }
        return admission==APPROVED;
    }
    synchronized boolean approved(){return admission==APPROVED;}
}
