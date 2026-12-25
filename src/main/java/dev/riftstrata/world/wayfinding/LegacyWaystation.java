package dev.riftstrata.world.wayfinding;
import dev.riftstrata.world.reshape.WaystationChild;
import java.util.*;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** The original railway had five mandatory native Jigsaw neighbors and an optional terrain-chosen service yard.
 * Accept only actual parent coordinates, canonical rotation/processor and each distinct socket. Never reconstruct the old world. */
final class LegacyWaystation {
    private record Part(String asset,BlockPos at,Rotation turn,int[] box){
        static @Nullable Part read(CompoundTag row){
            if(!"minecraft:jigsaw".equals(row.getString("id"))||!row.contains("PosX",Tag.TAG_INT)||!row.contains("PosY",Tag.TAG_INT)||!row.contains("PosZ",Tag.TAG_INT)||!row.contains("BB",Tag.TAG_INT_ARRAY))return null;
            var e=row.getCompound("pool_element");if(!"minecraft:single_pool_element".equals(e.getString("element_type"))||!"minecraft:empty".equals(e.getString("processors"))||!"rigid".equals(e.getString("projection")))return null;
            try{return new Part(e.getString("location"),new BlockPos(row.getInt("PosX"),row.getInt("PosY"),row.getInt("PosZ")),Rotation.valueOf(row.getString("rotation")),row.getIntArray("BB"));}catch(IllegalArgumentException invalid){return null;}
        }
        boolean size(ServerLevel l,int x,int y,int z){var end=at.offset(new BlockPos(x-1,y-1,z-1).rotate(turn));var bounds=BoundingBox.fromCorners(at,end);
            return !l.isOutsideBuildHeight(at)&&!l.isOutsideBuildHeight(end)&&Arrays.equals(box,new int[]{bounds.minX(),bounds.minY(),bounds.minZ(),bounds.maxX(),bounds.maxY(),bounds.maxZ()});}
    }
    private static final Map<StructureStart,Optional<BlockPos>> cache=Collections.synchronizedMap(new WeakHashMap<>());
    @Nullable static BlockPos live(ServerLevel l,StructureStart st){
        if(st.getPieces().size()<6||st.getPieces().size()>7)return null;var prior=cache.get(st);if(prior!=null)return prior.orElse(null);
        var rows=new ListTag();var c=StructurePieceSerializationContext.fromLevel(l);for(var p:st.getPieces()){if(p.getClass()!=PoolElementStructurePiece.class)return null;rows.add(p.createTag(c));}
        var found=stored(l,st.getChunkPos(),rows);cache.put(st,Optional.ofNullable(found));return found;
    }
    @Nullable static BlockPos stored(ServerLevel l,ChunkPos chunk,ListTag rows){
        if(rows.size()<6||rows.size()>7)return null;var root=Part.read(rows.getCompound(0));
        if(root==null||!root.asset().equals("riftstrata:ancient/waystation_living_railway")||root.at().getX()!=chunk.getMinBlockX()||root.at().getZ()!=chunk.getMinBlockZ()||!root.size(l,25,35,15))return null;
        var slots=new HashSet<BlockPos>();boolean yard=false;
        for(int i=1;i<rows.size();i++){var p=Part.read(rows.getCompound(i));if(p==null||p.turn()!=root.turn())return null;
            var child=WaystationChild.of(p.asset()).orElse(null);if(child==null||!p.size(l,child.size().getX(),child.size().getY(),child.size().getZ()))return null;
            if(p.asset().equals("riftstrata:ancient/mechanical_yard")){if(yard||i!=6)return null;
                for(int z:new int[]{17,-7})for(int x:new int[]{9,8,10})for(int dy:new int[]{0,1,-1}){
                    int y=(z==17?27:32)+dy-2;if(root.at().offset(new BlockPos(x,y,z).rotate(root.turn())).equals(p.at()))yard=true;
                }
                if(!yard)return null;
            }else if(!root.at().offset(child.offset().rotate(root.turn())).equals(p.at())||!slots.add(child.offset()))return null;
        }
        if(slots.size()!=5||yard!=(rows.size()==7))return null;
        var center=root.at().offset(new BlockPos(12,17,7).rotate(root.turn()));return l.getWorldBorder().isWithinBounds(center)?center:null;
    }
}
