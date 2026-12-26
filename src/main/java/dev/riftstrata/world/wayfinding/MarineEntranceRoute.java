package dev.riftstrata.world.wayfinding;

import dev.riftstrata.world.abyss.*;
import java.util.*;
import javax.annotation.Nullable;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** A visible buoy is not an open entrance. Verify surface access, distinct down/up lanes, and the first breathable chamber.
 * Every test reads fully resident blocks in native completed clips, without requesting a neighbor. */
final class MarineEntranceRoute {
    private final ServerLevel level;private final StructureStart st;private final MarineAdaptivePiece p;
    private final Map<Long,LevelChunk> checked=new HashMap<>();
    private MarineEntranceRoute(ServerLevel level,StructureStart st,MarineAdaptivePiece p){this.level=level;this.st=st;this.p=p;}
    @Nullable static BlockPos open(ServerLevel level,StructureStart st,MarineAdaptivePiece p,BlockPos origin){
        return new MarineEntranceRoute(level,st,p).open(origin);
    }
    @Nullable private BlockPos open(BlockPos origin){
        if(p.role()!=MarineAdaptivePiece.Role.ROOT||!MarineAdaptivePiece.completeAbyss(st))return null;
        var r=this;int top=p.upperTop()-p.getPosition().getY();
        if(top<48||top>383)return null; // same hard bound as the native ROOT layout; never search above its own surface
        var mark=r.at(4,top,8);if(Wayfinding.horizontalDistance(mark,origin)>80L*80L)return null;
        if(!r.is(4,48,15,Blocks.STRIPPED_SPRUCE_LOG)||!r.is(2,52,14,Blocks.SEA_LANTERN)||!r.is(6,49,14,Blocks.RED_WOOL))return null;
        if(!r.air(4,top+1,8)||!r.air(4,top+2,8)||!r.swim(4,top,8))return null;
        // Ordinary ocean water must meet the shaft laterally; reject an isolated water-filled pinhole in stone.
        if(r.approach(top)==null||!r.is(4,36,8,Blocks.SOUL_SAND))return null;
        for(int y=37;y<=47;y++){var bubble=r.get(4,y,8);
            if(bubble==null||!bubble.is(Blocks.BUBBLE_COLUMN)||bubble.getValue(BubbleColumnBlock.DRAG_DOWN)||!r.down(4,y,9))return null;
        }
        // At the normal sea level y48, a swimmer crosses diagonally through signed open headroom into the adjacent down lane.
        // For extended shafts validate both lanes all the way from their new actual sea-surface mouth.
        for(int y=48;y<=top;y++){if(!r.swim(4,y,8))return null;
            // In a long shaft the descending swimmer can move one cell sideways to breathe at every depth.
            // Ordinary world water cannot be assumed to have already propagated an upward current.
            if(top>68&&y<top&&!r.rising(4,y,8))return null;
            if(!r.down(4,y,9)&&!(y==top&&r.air(4,y,9)))return null;}
        for(int z=9;z<=13;z++)if(!r.swim(4,37,z))return null;
        if(!r.swim(4,38,13)||!r.swim(4,39,13)||!r.air(4,40,13)||!r.air(4,41,13))return null;
        return mark; // same tested route reverses through the neighboring upward current
    }
    /** A marker at the surface can be more than 72 blocks above the actual shaft bottom. A distant
     * player qualifies only in this bounded vertical column and still needs the actual native route. */
    static boolean readingRange(String target,BlockPos door,BlockPos actor){
        if(actor.distSqr(door)<=72*72)return true;
        long drop=(long)door.getY()-actor.getY();
        return target.equals("deep_sea_trench")&&drop>0&&drop<=347&&Wayfinding.horizontalDistance(actor,door)<=36;
    }
    /** Explicit re-reading at the genuine surface, descent, air bell or returning current. The global
     * chart keeps its original surface marker throughout; these are short, reversible local instructions. */
    @Nullable static WayfindingTargets.FieldInteraction cue(ServerLevel level,StructureStart st,MarineAdaptivePiece p,BlockPos door,net.minecraft.server.level.ServerPlayer viewer){
        var actor=viewer.blockPosition();var r=new MarineEntranceRoute(level,st,p);
        var mark=r.open(actor);if(mark==null||!mark.equals(door))return null;
        int top=p.upperTop()-p.getPosition().getY();
        var a=r.local(actor);int x=a.getX(),y=a.getY(),z=a.getZ();
        var eye=r.local(BlockPos.containing(viewer.getEyePosition()));
        // Feet often remain in water at y39 before the eyes reach the y40 air pocket.
        if(x==4&&z==13&&y>=39&&y<=41&&eye.getX()==4&&eye.getZ()==13
                &&eye.getY()>=40&&r.air(eye.getX(),eye.getY(),eye.getZ())){
            if(viewer.getAirSupply()<viewer.getMaxAirSupply())
                return new WayfindingTargets.FieldInteraction("sea.breathe",r.at(4,40,13));
            return new WayfindingTargets.FieldInteraction("sea.return_current",r.at(4,37,8));
        }
        if(x==4&&y>=36&&y<=39&&z>=9&&z<=13)
            return new WayfindingTargets.FieldInteraction("sea.first_air",r.at(4,40,13));
        if(x==4&&z==8&&y>=37&&y<top-1)
            return new WayfindingTargets.FieldInteraction(r.rising(4,y,8)?"sea.rise":"sea.surface_swim",mark);
        if(y>=top-2&&y<=top+1&&Math.abs(x-4)<=3&&Math.abs(z-8)<=3){
            var approach=r.approach(top);
            // Returning through the current and approaching from the shore mean opposite directions.
            // A dry-footed reader should not be pointed back to the bank they are already standing on.
            if(approach!=null&&approach.dry()&&x==4&&z==8&&r.rising(4,y,8))
                return new WayfindingTargets.FieldInteraction("sea.bank",approach.outside());
            if((Math.abs(x-4)<=1&&z>=8&&z<=10)||(approach!=null&&approach.outside().equals(actor))){
                var down=r.down(4,top,9)?r.at(4,top,9):r.at(4,top-1,9);
                return new WayfindingTargets.FieldInteraction("sea.descent",down);
            }
        }
        if(x==4&&z==9&&y>39&&y<top)
            return new WayfindingTargets.FieldInteraction("sea.bottom_turn",r.at(4,37,13));
        // The extended shaft has a 3×3 footprint; swimmers can naturally descend in a side cell.
        // Direct them to the actual adjacent down lane when the two-cell lateral path is swimmable.
        if(y>=48&&y<top-1&&Math.abs(x-4)<=1&&Math.abs(z-8)<=1&&r.swim(x,y,z)
                &&r.swim(x,y,8)&&r.swim(4,y,8)&&r.down(4,y,9))
            return new WayfindingTargets.FieldInteraction("sea.descent",r.at(4,y,9));
        return new WayfindingTargets.FieldInteraction(top<=49?"sea.buoy":"sea.high_surface",mark);
    }
    record Access(boolean dry,BlockPos outside){}
    @Nullable private Access approach(int top){
        Access dry=null;
        for(var d:Direction.Plane.HORIZONTAL){
            int dx=d.getStepX(),dz=d.getStepZ();
            for(int y=top;y>=Math.max(47,top-1);y--){
                for(int n=1;n<=3;n++){
                    int x=4+n*dx,z=8+n*dz;
                    if(!swim(x,y,z)){
                        // n=2 or 3 is outside the generated 3×3 shaft. Accept an actual bank only after
                        // a swimmer can surface in the cell next to it; a high rim is not an exit.
                        if(n>=2&&air(x-dx,y+1,z-dz)&&air(x-dx,y+2,z-dz))
                            for(int h=y;h<=y+1;h++)if(standing(x,h,z))dry=new Access(true,at(x,h,z));
                        break;
                    }
                    if(n==3&&(air(x,y+1,z)||swim(x,y+1,z)&&air(x,y+2,z)))return new Access(false,at(x,y,z));
                }
            }
        }
        return dry;
    }
    private boolean standing(int x,int y,int z){
        var q=at(x,y-1,z);var floor=get(x,y-1,z);
        return floor!=null&&floor.getFluidState().isEmpty()&&!floor.is(Blocks.MAGMA_BLOCK)&&!floor.is(Blocks.CACTUS)
                &&!floor.is(Blocks.CAMPFIRE)&&!floor.is(Blocks.SOUL_CAMPFIRE)
                &&floor.isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,q)
                &&air(x,y,z)&&air(x,y+1,z);
    }
    private BlockPos at(int x,int y,int z){return p.getPosition().offset(StructureTemplate.transform(new BlockPos(x,y,z),Mirror.NONE,p.getRotation(),BlockPos.ZERO));}
    private BlockPos local(BlockPos world){
        var inverse=switch(p.getRotation()){case NONE->Rotation.NONE;case CLOCKWISE_90->Rotation.COUNTERCLOCKWISE_90;case CLOCKWISE_180->Rotation.CLOCKWISE_180;case COUNTERCLOCKWISE_90->Rotation.CLOCKWISE_90;};
        return StructureTemplate.transform(world.subtract(p.getPosition()),Mirror.NONE,inverse,BlockPos.ZERO);
    }
    @Nullable private BlockState get(int x,int y,int z){
        var a=at(x,y,z);if(level.isOutsideBuildHeight(a)||!level.getWorldBorder().isWithinBounds(a))return null;
        int cx=a.getX()>>4,cz=a.getZ()>>4;long k=net.minecraft.world.level.ChunkPos.asLong(cx,cz);
        var c=checked.get(k);if(c==null){
            c=level.getChunkSource().getChunkNow(cx,cz);if(c==null||!MarinePlacementWitness.proves(level,c,st,p))return null;
            checked.put(k,c);}
        return c.getBlockState(a);
    }
    private boolean air(int x,int y,int z){
        var at=at(x,y,z);int top=level.getMaxBuildHeight();
        // Native Level.getBlockState returns VOID_AIR above the placement ceiling. Require the same local
        // column's actual, witnessed last block as well: arbitrary out-of-world coordinates certify nothing.
        if(at.getY()>=top&&at.getY()<=top+1)
            return get(x,top-1-p.getPosition().getY(),z)!=null&&level.getBlockState(at).is(Blocks.VOID_AIR);
        var s=get(x,y,z);return s!=null&&s.isAir();
    }
    private boolean rising(int x,int y,int z){
        var s=get(x,y,z);return s!=null&&s.is(Blocks.BUBBLE_COLUMN)&&!s.getValue(BubbleColumnBlock.DRAG_DOWN);
    }
    private boolean is(int x,int y,int z,Block b){var s=get(x,y,z);return s!=null&&s.is(b);}
    private boolean down(int x,int y,int z){var s=get(x,y,z);return s!=null&&swim(x,y,z)
        &&(!s.is(Blocks.BUBBLE_COLUMN)||s.getValue(BubbleColumnBlock.DRAG_DOWN));}
    private boolean swim(int x,int y,int z){var s=get(x,y,z);return s!=null&&s.getFluidState().is(FluidTags.WATER)&&s.getFluidState().isSource()
        &&(s.is(Blocks.WATER)||s.is(Blocks.BUBBLE_COLUMN)||s.is(Blocks.SEAGRASS)||s.is(Blocks.TALL_SEAGRASS)||s.is(Blocks.KELP)||s.is(Blocks.KELP_PLANT));}
}
