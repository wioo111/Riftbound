package dev.riftstrata.world.abyss;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import java.util.*;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import com.mojang.logging.LogUtils;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.server.level.ServerLevel;

/** Exact fresh City floor-to-original-bed provenance. No persistent state, no
 * additional native tickets, no general terrain eligibility or bed change. */
final class MarineFreshFooting {
    static final int REACH=8;
    private MarineFreshFooting(){}
    record Anchor(BlockPos floor,int contactY,BlockState floorState,BlockState originalBed,BlockState fill){}
    record Edit(BlockPos pos,BlockState old,BlockState fill){}
    enum Protection { CLEAR, CONFLICT, UNKNOWN }
    record Plan(List<Edit> edits,int rootedGravel,int rootedGeode,int count,boolean defer){}
    private static Plan waiting(){return new Plan(List.of(),0,0,0,true);}
    static int packed(BlockPos p){return (p.getX()&15)|((p.getZ()&15)<<4)|((p.getY()+2048)<<8);}
    static BlockPos position(ChunkPos c,int key){return new BlockPos(c.getMinBlockX()+(key&15),(key>>>8)-2048,c.getMinBlockZ()+((key>>>4)&15));}
    static int index(ChunkAccess c,BlockPos p){int y=p.getY()-c.getMinBuildHeight();return y>=0&&y<c.getHeight()&&c.getHeight()<=384&&new ChunkPos(p).equals(c.getPos())?(y<<8)|(p.getX()&15)|((p.getZ()&15)<<4):-1;}
    static long descriptor(Anchor a){int fill=a.fill().equals(Blocks.DARK_PRISMARINE.defaultBlockState())?0:a.fill().equals(Blocks.COBBLED_DEEPSLATE.defaultBlockState())?1:-1;if(fill<0||a.contactY()<-2048||a.contactY()>=2048||a.contactY()>=a.floor().getY())return -1;int id=Block.getId(a.floorState()),bed=Block.getId(a.originalBed());if(id<0||bed<0||bed>0x7ffff||!Block.stateById(id).equals(a.floorState())||!Block.stateById(bed).equals(a.originalBed()))return -1;return ((long)id<<32)|((long)bed<<13)|((a.contactY()+2048)<<1)|fill;}
    static int contact(long v){return (((int)v&0x1fff)>>>1)-2048;}
    static BlockState fill(long v){return (v&1)==0?Blocks.DARK_PRISMARINE.defaultBlockState():Blocks.COBBLED_DEEPSLATE.defaultBlockState();}
    static boolean full(BlockState s,BlockPos p){return !s.isAir()&&s.getFluidState().isEmpty()&&!s.hasBlockEntity()&&s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,p)&&s.isFaceSturdy(EmptyBlockGetter.INSTANCE,p,Direction.UP);}
    private static boolean gap(BlockState s){return s.isAir()||s.is(Blocks.WATER);}
    private static Plan hold(ChunkAccess c,BlockPos floor,BlockPos p,String reason){
        LogUtils.getLogger().warn("RIFTSTRATA_MARINE_FOOTING_HOLD tile={} floor={} pos={} reason={}",c.getPos(),floor,p,reason);return null;
    }
    /** The existing exact-source preflight has already proved each original
     * floor, its fill interval and original native contact owned. A later
     * lower contact is only a candidate until current foreign/BE/source-mask
     * checks and actual bottom-up transaction/readback succeed. */
    static Plan inspect(ServerLevel level,ChunkAccess chunk,Int2LongOpenHashMap contacts,BitSet occupied,
                        Function<BlockPos,BlockState> virtual,Function<BlockPos,Protection> extensionSafe,Set<BlockPos> ownRepair,int cap){
        if(contacts.isEmpty())return new Plan(List.of(),0,0,0,false);
        var edits=new LinkedHashMap<BlockPos,Edit>();int gravel=0,geode=0;
        // Deterministic exact coordinate ordering, independent of hash capacity.
        int[] keys=contacts.keySet().toIntArray();Arrays.sort(keys);
        for(int key:keys){
            var floor=position(chunk.getPos(),key);long v=contacts.get(key);int contact=contact(v);var fill=fill(v);var floorState=Block.stateById((int)(v>>>32));var originalBed=Block.stateById(((int)v)>>>13);
            if(index(chunk,floor)<0||contact<chunk.getMinBuildHeight()||contact>=floor.getY()||!virtual.apply(floor).equals(floorState)||MarineFreshSettlement.hasBE(chunk,floor))return hold(chunk,floor,floor,"original floor state/identity");
            // Preserve the exact originally placed support interval. This is
            // covered by the original source mask during TOP/NEW; final
            // GRAVITY checks the actual retained masonry, not virtual promise.
            for(int y=floor.getY()-1;y>contact;y--){var p=new BlockPos(floor.getX(),y,floor.getZ());if(!virtual.apply(p).equals(fill)||MarineFreshSettlement.hasBE(chunk,p))return hold(chunk,floor,p,"retained exact fill");}
            boolean rooted=false,gravelHere=false,geodeHere=false;
            var bridge=new ArrayList<BlockPos>();
            for(int y=contact;y>=Math.max(chunk.getMinBuildHeight(),contact-REACH);y--){
                var p=new BlockPos(floor.getX(),y,floor.getZ());var actual=chunk.getBlockState(p);int at=index(chunk,p);
                if(at<0||actual.hasBlockEntity()||MarineFreshSettlement.hasBE(chunk,p))return hold(chunk,floor,p,"bounds or BE");
                // Original stable contact can be reused with the canonical
                // initial protection proof and unchanged native identity.
                // Once extending beyond it, include actual terminal bearing
                // in the explicit current ownership recheck.
                if(MarineAdaptivePiece.nativeBed(actual,p)){
                    if(y!=contact||!actual.equals(originalBed)){var verdict=extensionSafe.apply(p);if(verdict==Protection.UNKNOWN)return waiting();if(verdict==Protection.CONFLICT)return hold(chunk,floor,p,"foreign terminal");}
                    rooted=true;break;
                }
                var verdict=extensionSafe.apply(p);if(verdict==Protection.UNKNOWN)return waiting();if(verdict==Protection.CONFLICT)return hold(chunk,floor,p,"foreign extension");
                if(ownRepair.contains(p)&&actual.equals(fill)&&full(actual,p))continue;
                if(gap(actual)){
                    if(occupied.get(at)||y==chunk.getMinBuildHeight())return hold(chunk,floor,p,"occupied source or bottom bound");
                    var old=edits.putIfAbsent(p,new Edit(p,actual,fill));if(old!=null&&!old.fill().equals(fill)||edits.size()>cap)return hold(chunk,floor,p,"conflicting fill or edit cap");
                    continue;
                }
                if(actual.equals(Blocks.GRAVEL.defaultBlockState())&&full(actual,p)){gravelHere=true;bridge.add(p);continue;}
                // Only native stock geode inner full block with exact local
                // shell evidence is eligible as a non-writing bearing bridge.
                if(MarineFreshGeology.inner(actual)&&full(actual,p)&&MarineFreshGeology.bearingGeode(level,chunk,p,actual)){geodeHere=true;continue;}
                return hold(chunk,floor,p,"unproved bearing state "+actual);
            }
            if(!rooted)return hold(chunk,floor,new BlockPos(floor.getX(),contact,floor.getZ()),"bounded contact reach");
            for(var p:bridge){var lower=p.below();var e=edits.get(lower);var state=e==null?chunk.getBlockState(lower):e.fill();if(FallingBlock.isFree(state)||!full(state,lower))return hold(chunk,floor,lower,"unsupported falling bridge");}
            if(gravelHere)gravel++;if(geodeHere)geode++;
        }
        var ordered=new ArrayList<>(edits.values());ordered.sort(Comparator.comparingInt(e->e.pos().getY()));
        return new Plan(List.copyOf(ordered),gravel,geode,contacts.size(),false);
    }
}
