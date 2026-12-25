package dev.riftstrata.world.wayfinding;

import java.util.*;
import javax.annotation.Nullable;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** Source locations retained by the pre-adaptation mine, nest and shallow ice structures. An exact start gives an AREA only. */
final class LegacySurveySites {
    private static final String EMPTY="minecraft:empty",PRESERVE="riftstrata:world/corruption/preserve";
    private static final Map<StructureStart,Optional<BlockPos>> CACHE=Collections.synchronizedMap(new WeakHashMap<>());
    private LegacySurveySites(){}
    static boolean handles(String kind){return kind.equals("mine")||kind.equals("crimson")||kind.equals("ice");}
    @Nullable static BlockPos live(ServerLevel l,String kind,StructureStart s){
        if(!handles(kind)||s.getPieces().isEmpty()||s.getPieces().size()>3)return null;
        var previous=CACHE.get(s);if(previous!=null)return previous.orElse(null);
        var list=new ListTag();var ctx=StructurePieceSerializationContext.fromLevel(l);
        for(var p:s.getPieces())list.add(p.createTag(ctx));
        var result=stored(l,kind,s.getChunkPos(),list);CACHE.put(s,Optional.ofNullable(result));return result;
    }
    private record Piece(String asset,String processor,BlockPos pos,Rotation turn,int[] bounds){
        static @Nullable Piece of(CompoundTag t){
            if(!"minecraft:jigsaw".equals(t.getString("id"))||!t.contains("PosX",Tag.TAG_INT)||!t.contains("PosY",Tag.TAG_INT)
                    ||!t.contains("PosZ",Tag.TAG_INT)||!t.contains("BB",Tag.TAG_INT_ARRAY))return null;
            var e=t.getCompound("pool_element");
            if(!"minecraft:single_pool_element".equals(e.getString("element_type"))||!"rigid".equals(e.getString("projection")))return null;
            try{return new Piece(e.getString("location"),e.getString("processors"),new BlockPos(t.getInt("PosX"),t.getInt("PosY"),t.getInt("PosZ")),
                    Rotation.valueOf(t.getString("rotation")),t.getIntArray("BB"));}catch(IllegalArgumentException invalid){return null;}
        }
        BlockPos at(int x,int y,int z){return pos.offset(new BlockPos(x,y,z).rotate(turn));}
        boolean shape(ServerLevel l,int x,int y,int z){
            var end=at(x-1,y-1,z-1);
            return !l.isOutsideBuildHeight(pos)&&!l.isOutsideBuildHeight(end)&&box(bounds,pos,end);
        }
    }
    static boolean box(int[] value,BlockPos a,BlockPos b){
        var bb=BoundingBox.fromCorners(a,b);
        return Arrays.equals(value,new int[]{bb.minX(),bb.minY(),bb.minZ(),bb.maxX(),bb.maxY(),bb.maxZ()});
    }
    private static boolean inOneChunk(BlockPos a,BlockPos b){return a.getX()>>4==b.getX()>>4&&a.getZ()>>4==b.getZ()>>4;}
    @Nullable static BlockPos stored(ServerLevel l,String kind,ChunkPos root,ListTag rows){
        if(!handles(kind)||rows.isEmpty()||rows.size()>3)return null;
        var p=Piece.of(rows.getCompound(0));if(p==null)return null;
        if(kind.equals("ice")){
            var datum=new BlockPos(root.getMinBlockX()-1,p.pos.getY(),root.getMinBlockZ()+2).offset(new BlockPos(6,0,0).rotate(p.turn));
            if(rows.size()!=1||!p.pos.equals(datum)||p.pos.getY()<55||!p.processor.equals(EMPTY)||!p.shape(l,11,6,6))return null;
            if(p.asset.equals("riftstrata:ancient/micro_ice_temple_0"))return p.at(2,6,3);
            if(p.asset.equals("riftstrata:ancient/micro_ice_temple_1"))return p.at(9,6,3);
            return null;
        }
        if(p.pos.getX()!=root.getMinBlockX()||p.pos.getZ()!=root.getMinBlockZ())return null;
        if(kind.equals("mine")){
            int front=p.asset.equals("riftstrata:ancient/expansion_mine_0")?7:p.asset.equals("riftstrata:ancient/expansion_mine_1")?11:0;
            if(front==0||rows.size()<2||!p.processor.equals(EMPTY)||!p.shape(l,19,12,23))return null;
            var apron=rows.getCompound(1);
            if(!"riftstrata:mine_cave_apron".equals(apron.getString("id"))||!apron.contains("Format",Tag.TAG_INT)||apron.getInt("Format")!=1
                ||!apron.contains("Threshold",Tag.TAG_LONG)||!p.turn.rotate(Direction.EAST).getName().equals(apron.getString("Across")))return null;
            var at=BlockPos.of(apron.getLong("Threshold"));if(at.getY() < -29||at.getY() > -11)return null;
            boolean good=false;
            for(int z:new int[]{0,22})for(int x:new int[]{z==0?front:7,z==0?front+1:8}){
                var out=p.turn.rotate(z==0?Direction.NORTH:Direction.SOUTH);
                var far=at.relative(p.turn.rotate(Direction.EAST)).relative(out,3);
                if(at.equals(p.at(x,1,z))&&out.getName().equals(apron.getString("Out"))&&inOneChunk(at,far)
                    &&box(apron.getIntArray("BB"),at.below(),far.above()))good=true;
            }
            if(!good)return null;
            if(rows.size()==3){
                var side=rows.getCompound(2);
                if(front!=7||!side.getString("id").equals("riftstrata:mine_cave_apron")||!side.contains("Format",Tag.TAG_INT)||side.getInt("Format")!=2
                    ||!side.contains("Root",Tag.TAG_LONG)||side.getLong("Root")!=p.pos.asLong()||!side.getString("Template").equals(p.asset)
                    ||!side.getString("Rotation").equals(p.turn.name())||!box(side.getIntArray("BB"),p.at(18,0,14),p.at(18,3,15))
                    ||!inOneChunk(p.at(18,1,14),p.at(21,1,15))||!inOneChunk(p.at(18,1,14),p.at(17,1,15)))return null;
            }
            return at;
        }
        boolean deep=p.asset.equals("riftstrata:world/corruption/nest_deep_0")||p.asset.equals("riftstrata:world/corruption/nest_deep_1");
        if(!p.processor.equals(PRESERVE)||!p.shape(l,31,deep?113:25,31))return null;
        if(!deep){
            if(rows.size()!=1||!Set.of("riftstrata:world/corruption/nest_0","riftstrata:world/corruption/nest_1").contains(p.asset))return null;
            return p.at(14,22,4);
        }
        int previous=-1;
        for(int i=1;i<rows.size();i++){
            var mouth=Piece.of(rows.getCompound(i));if(mouth==null||!PRESERVE.equals(mouth.processor)||mouth.bounds.length!=6)return null;
            int rise=mouth.bounds[4]-mouth.bounds[1]-2;
            if(rise<1||rise>8||!mouth.asset.equals("riftstrata:world/corruption/mouth_"+rise)||!mouth.shape(l,3,rise+3,3)
                    ||!inOneChunk(mouth.pos,mouth.at(2,0,2)))return null;
            int arm=mouth.pos.equals(p.at(13,111,3))&&mouth.turn==p.turn?0:
                mouth.pos.equals(p.at(21,111,26))&&mouth.turn==p.turn.getRotated(Rotation.CLOCKWISE_180)?1:-1;
            if(arm<=previous)return null;previous=arm;
        }
        return p.at(14,110,4);
    }
}
