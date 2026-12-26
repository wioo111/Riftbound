package dev.riftstrata.world.abyss;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import static dev.riftstrata.world.abyss.MarineAdaptivePiece.Role.*;

/** The authored network: five body courts, four paired return shafts per court, eight galleries, four turns and twenty-four beacons. */
public final class OceanDistrictLayout {
    private OceanDistrictLayout(){}
    private static final int[][] C={{0,27},{40,67},{80,27},{40,-13},{80,-53}};
    private static final int[][] K={{40,27},{80,67},{80,-13},{40,-53}};
    private static final int[][] FULL_C={{0,27},{48,78},{88,0},{8,-78},{-88,-30}};
    private static final int[][] FULL_K={{48,27},{88,78},{88,-78},{-88,-78}};
    private static final int[][] PORTS={{5,5},{19,5},{5,19},{19,19}};
    private static final String[] BODY_NAMES={"archive","market","foundry","ossuary","relay"};
    public record Spec(MarineAdaptivePiece.Role role,ResourceLocation asset,BlockPos pos,Rotation rotation,int upper){}
    private static Spec at(MarineAdaptivePiece.Role r,String id,BlockPos c,int x,int y,int z,Rotation rot,int upper){return new Spec(r,new ResourceLocation("riftstrata",id),c.offset(x,y,z),rot,upper);}
    private static String face(int[] p,int[] k){return p[0]<k[0]?"w":p[0]>k[0]?"e":p[1]<k[1]?"n":"s";}
    static List<Spec> legacySpecs(BlockPos center,String root,int sign,int upper){
        if(sign!=1&&sign!=-1)throw new IllegalArgumentException("marine sign");
        var out=new ArrayList<Spec>(62);out.add(at(ROOT,root,center,-15,0,-14,Rotation.NONE,upper));
        for(int i=0;i<5;i++){
            int x=C[i][0]*sign,z=C[i][1];
            out.add(at(BODY,"abyss/district/body_"+BODY_NAMES[i],center,x-12,12,z-12,Rotation.NONE,0));
            for(var p:PORTS)out.add(at(SHAFT,"abyss/district/shaft_"+(p[0]==5?"up":"down"),center,x-12+p[0]-2,23,z-12+p[1]-2,Rotation.NONE,0));
        }
        for(int i=0;i<4;i++){
            int[] a={C[i][0]*sign,C[i][1]},b={C[i+1][0]*sign,C[i+1][1]},k={K[i][0]*sign,K[i][1]};
            out.add(at(TURN,"abyss/district/turn_"+face(a,k)+face(b,k),center,k[0]-2,13,k[1]-2,Rotation.NONE,0));
            for(var p:new int[][]{a,b}){
                if(p[0]==k[0]){
                    int lo=Math.min(p[1]+(p[1]<k[1]?13:-13),k[1]+(p[1]<k[1]?-3:3)),x=p[0];
                    out.add(at(GALLERY,"abyss/district/gallery",center,x-2,13,lo,Rotation.NONE,0));
                    for(int d:new int[]{5,12,19})out.add(at(MARKER,"abyss/district/marker",center,x+4,13,lo+d,Rotation.NONE,0));
                }else{
                    if(p[1]!=k[1])throw new IllegalStateException("nonorthogonal gallery");
                    int lo=Math.min(p[0]+(p[0]<k[0]?13:-13),k[0]+(p[0]<k[0]?-3:3)),z=p[1];
                    out.add(at(GALLERY,"abyss/district/gallery",center,lo,13,z+2,Rotation.COUNTERCLOCKWISE_90,0));
                    for(int d:new int[]{5,12,19})out.add(at(MARKER,"abyss/district/marker",center,lo+d,13,z+4,Rotation.NONE,0));
                }
            }
        }
        if(out.size()!=62)throw new IllegalStateException("marine roster");return List.copyOf(out);
    }
    public static List<Spec> specs(BlockPos center,String root,int sign,int upper){
        if(sign!=1&&sign!=-1)throw new IllegalArgumentException("marine sign");
        var out=new ArrayList<Spec>(62);out.add(at(ROOT,root,center,-15,0,-14,Rotation.NONE,upper));
        for(int i=0;i<5;i++){
            int x=FULL_C[i][0]*sign,z=FULL_C[i][1];
            out.add(at(BODY,"abyss/district/body_"+BODY_NAMES[i]+"_full",center,x-12,12,z-12,Rotation.NONE,0));
            for(var p:PORTS)out.add(at(SHAFT,"abyss/district/shaft_"+(p[0]==5?"up":"down"),center,x-12+p[0]-2,23,z-12+p[1]-2,Rotation.NONE,0));
        }
        for(int i=0;i<4;i++){
            int[] a={FULL_C[i][0]*sign,FULL_C[i][1]},b={FULL_C[i+1][0]*sign,FULL_C[i+1][1]},k={FULL_K[i][0]*sign,FULL_K[i][1]};
            out.add(at(TURN,"abyss/district/turn_"+face(a,k)+face(b,k)+"_full",center,k[0]-3,13,k[1]-3,Rotation.NONE,0));
            for(var p:new int[][]{a,b}){
                boolean vertical=p[0]==k[0];if(!vertical&&p[1]!=k[1])throw new IllegalStateException("nonorthogonal gallery");
                int q=vertical?p[1]:p[0],corner=vertical?k[1]:k[0];int lo=q<corner?q+19:corner+4,hi=q<corner?corner-4:q-13,len=hi-lo+1;
                out.add(at(GALLERY,"abyss/district/gallery_"+len,center,vertical?p[0]-3:lo,13,vertical?lo:p[1]+3,vertical?Rotation.NONE:Rotation.COUNTERCLOCKWISE_90,0));
                for(int d:new int[]{len/4,len/2,3*len/4})out.add(at(MARKER,"abyss/district/marker_full",center,vertical?p[0]+5:lo+d,13,vertical?lo+d:p[1]+5,Rotation.NONE,0));
            }
        }
        if(out.size()!=62)throw new IllegalStateException("marine full roster");return List.copyOf(out);
    }
    /** Rigid co-transform of the entire native 62-piece network about its
     * immutable root midpoint. No local arrangement, individual art asset,
     * door, return port, source actor or marker is omitted/repositioned. */
    public static List<Spec> specs(BlockPos center,String root,int sign,int upper,Rotation quarter){
        var original=specs(center,root,sign,upper);if(quarter==Rotation.NONE)return original;
        return original.stream().map(s->new Spec(s.role(),s.asset(),center.offset(rotate(s.pos().subtract(center),quarter)),s.rotation().getRotated(quarter),s.upper())).toList();
    }
    static BlockPos rotate(BlockPos offset,Rotation turn){return StructureTemplate.transform(offset,Mirror.NONE,turn,BlockPos.ZERO);}
    static BlockPos centerOf(BlockPos rootPos,Rotation quarter){return rootPos.offset(rotate(new BlockPos(15,0,14),quarter));}
    static Optional<List<MarineAdaptivePiece>> build(Structure.GenerationContext c,BlockPos center,String root,int sign,int upper){
        return build(c,center,root,sign,upper,Rotation.NONE);
    }
    static Optional<List<MarineAdaptivePiece>> build(Structure.GenerationContext c,BlockPos center,String root,int sign,int upper,Rotation quarter){
        var pieces=new ArrayList<MarineAdaptivePiece>(62);
        for(var s:specs(center,root,sign,upper,quarter)){
            var p=MarineAdaptivePiece.create(c,s.role(),s.asset(),s.pos(),s.rotation(),s.upper());if(p.isEmpty())return Optional.empty();pieces.add(p.get());
        }
        return Optional.of(List.copyOf(pieces));
    }
    public static boolean complete(StructureStart start){
        if(start==null||!start.isValid()||start.getStructure().getClass()!=AbyssTrench.class||start.getPieces().size()!=62||!(start.getPieces().get(0) instanceof MarineAdaptivePiece first)||!first.validMarine()||first.role()!=ROOT||first.rootKey()!=start.getChunkPos().toLong())return false;
        ChunkPos root=start.getChunkPos();var quarter=first.getRotation();BlockPos center=centerOf(first.getPosition(),quarter);
        if(center.getX()!=root.getMiddleBlockX()||center.getZ()!=root.getMiddleBlockZ())return false;
        for(int sign:new int[]{-1,1})for(boolean full:new boolean[]{true,false}){
            if(!full&&quarter!=Rotation.NONE)continue;var expected=full?specs(center,first.asset().getPath(),sign,first.upperTop(),quarter):legacySpecs(center,first.asset().getPath(),sign,first.upperTop());boolean ok=true;
            for(int i=0;i<62;i++){
                var s=expected.get(i);
                if(!(start.getPieces().get(i) instanceof MarineAdaptivePiece p)||!p.validMarine()||p.rootKey()!=root.toLong()||p.role()!=s.role()||!p.asset().equals(s.asset())||!p.getPosition().equals(s.pos())||p.getRotation()!=s.rotation()||(i==0&&p.upperTop()!=s.upper())){ok=false;break;}
            }
            if(ok)return true;
        }
        return false;
    }
    public static boolean completeStored(ChunkPos root,net.minecraft.nbt.CompoundTag start){
        if(!"riftstrata:abyss_trench".equals(start.getString("id"))||!start.contains("ChunkX",net.minecraft.nbt.Tag.TAG_INT)||!start.contains("ChunkZ",net.minecraft.nbt.Tag.TAG_INT)||start.getInt("ChunkX")!=root.x||start.getInt("ChunkZ")!=root.z)return false;
        var children=start.getList("Children",net.minecraft.nbt.Tag.TAG_COMPOUND);if(children.size()!=62)return false;
        var decoded=new ArrayList<MarineAdaptivePiece.Stored>(62);
        for(int i=0;i<62;i++){var d=MarineAdaptivePiece.decodeStored(root,children.getCompound(i));if(d.isEmpty())return false;decoded.add(d.get());}
        var first=decoded.get(0);if(first.role()!=ROOT)return false;var quarter=first.rotation();
        var center=centerOf(first.pos(),quarter);if(center.getX()!=root.getMiddleBlockX()||center.getZ()!=root.getMiddleBlockZ())return false;
        for(int sign:new int[]{-1,1})for(boolean full:new boolean[]{true,false}){if(!full&&quarter!=Rotation.NONE)continue;var expected=full?specs(center,first.asset().getPath(),sign,first.upper(),quarter):legacySpecs(center,first.asset().getPath(),sign,first.upper());boolean ok=true;
            for(int i=0;i<62;i++){var a=decoded.get(i);var b=expected.get(i);if(a.role()!=b.role()||!a.asset().equals(b.asset())||!a.pos().equals(b.pos())||a.rotation()!=b.rotation()||(i==0&&a.upper()!=b.upper())){ok=false;break;}}
            if(ok)return true;
        }
        return false;
    }

}
