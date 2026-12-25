package dev.riftstrata.world.badlands;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPInputStream;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/** Exact authored grid transport. Only one 16x16 tile is decoded per writer, plus its four possible source sections. */
final class BadlandsProductionSource {
    static final String PREFIX="/data/riftstrata/badlands_production/";
    static final int SIZE=224,HEIGHT=112;
    record Part(int order,int x,int y,int z,int dx,int dy,int dz){}
    record Chest(BlockPos local,String table){}
    private static InputStream open(String file)throws IOException{
        var in=BadlandsProductionSource.class.getResourceAsStream(PREFIX+file);
        if(in==null)throw new IOException("missing badlands source "+file);
        return in;
    }
    private static String text(String file)throws IOException{
        try(var in=open(file)){return new String(in.readAllBytes(),StandardCharsets.UTF_8);}
    }
    static final class Metadata {
        final List<Part> parts;
        final String[] palette;
        final Map<BlockPos,Chest> chests;
        final Map<Integer,List<Part>> horizontal;
        final byte[] columnMask;
        int lower(int x,int z){return columnMask[(x*224+z)*2]&255;}
        int upper(int x,int z){return columnMask[(x*224+z)*2+1]&255;}
        Metadata()throws IOException{
            var rows=new ArrayList<Part>();var groups=new HashMap<Integer,List<Part>>();
            for(String row:text("parts.tsv").split("\\R")){
                if(row.startsWith("#")||row.isBlank())continue;
                var s=row.split("\\s+");if(s.length!=7)throw new IOException("part row");
                int[] a=Arrays.stream(s).mapToInt(Integer::parseInt).toArray();
                var p=new Part(a[0],a[1],a[2],a[3],a[4],a[5],a[6]);
                if(p.order()!=rows.size()||p.x()%32!=0||p.y()%32!=0||p.z()%32!=0
                    ||p.x()<0||p.y()<0||p.z()<0||p.x()+p.dx()>SIZE||p.z()+p.dz()>SIZE
                    ||p.y()+p.dy()>HEIGHT||p.dx()!=32||p.dz()!=32||p.dy()!=Math.min(32,HEIGHT-p.y()))
                    throw new IOException("part identity");
                rows.add(p);groups.computeIfAbsent((p.x()/32)*7+p.z()/32,k->new ArrayList<>()).add(p);
            }
            if(rows.size()!=127||groups.size()!=49)throw new IOException("source roster");
            parts=List.copyOf(rows);var immutable=new HashMap<Integer,List<Part>>();
            groups.forEach((k,v)->immutable.put(k,List.copyOf(v)));horizontal=Map.copyOf(immutable);
            palette=text("palette.txt").split("\\R");if(!palette[0].equals("air"))throw new IOException("source palette");
            try(var gz=new GZIPInputStream(open("column-mask.bin.gz"))){columnMask=gz.readNBytes(SIZE*SIZE*2+1);}
            if(columnMask.length!=SIZE*SIZE*2)throw new IOException("source column mask");
            var containers=JsonParser.parseString(text("integration.json")).getAsJsonObject().getAsJsonArray("containers");
            var c=new HashMap<BlockPos,Chest>();int i=0;
            for(var e:containers){
                var o=e.getAsJsonObject();var xyz=o.getAsJsonArray("block");
                var pos=new BlockPos(xyz.get(0).getAsInt(),xyz.get(1).getAsInt(),xyz.get(2).getAsInt());
                String loot=o.get("table").isJsonNull()?"riftstrata:chests/production/badlands/cache_"+i:o.get("table").getAsString();
                if(pos.equals(new BlockPos(110,10,8)))loot="riftstrata:chests/production/badlands/deep_hall";
                if(c.put(pos,new Chest(pos,loot))!=null)throw new IOException("duplicate chest");i++;
            }
            if(c.size()!=26)throw new IOException("source chest count");chests=Map.copyOf(c);
        }
    }
    private static class Holder {
        static final Metadata DATA=load();
        static Metadata load(){try{return new Metadata();}catch(Exception e){throw new IllegalStateException("Badlands authored source unavailable",e);}}
    }
    static Metadata metadata(){return Holder.DATA;}
    static final class Tile {
        private final short[] raw=new short[16*16*HEIGHT];
        int state(int x,int y,int z){return raw[((x&15)*16+(z&15))*HEIGHT+y]&65535;}
    }
    static Tile tile(int lx,int lz)throws IOException{
        if(lx<0||lz<0||lx>=SIZE||lz>=SIZE||(lx&15)!=0||(lz&15)!=0)throw new IOException("tile origin");
        var m=metadata();var t=new Tile();var list=m.horizontal.get((lx/32)*7+lz/32);
        if(list==null)throw new IOException("source group missing");
        for(var p:list){
            byte[] raw;
            try(var gz=new GZIPInputStream(open(String.format(Locale.ROOT,"parts/%03d.bin.gz",p.order())))){
                int expected=p.dx()*p.dy()*p.dz()*2;raw=gz.readNBytes(expected+1);
                if(raw.length!=expected)throw new IOException("source part length "+p.order());
            }
            for(int x=lx;x<lx+16;x++)for(int z=lz;z<lz+16;z++)for(int y=p.y();y<p.y()+p.dy();y++){
                int i=(((x-p.x())*p.dz()+(z-p.z()))*p.dy()+(y-p.y()))*2;
                int id=(raw[i]&255)|((raw[i+1]&255)<<8);
                if(id>=m.palette.length)throw new IOException("source palette index");
                t.raw[((x&15)*16+(z&15))*HEIGHT+y]=(short)id;
            }
        }
        return t;
    }
    // Four immutable vanilla BlockState reference palettes only. Never cache a world,
    // chunk, template manager, source tile, or per-root terrain column here.
    private static final EnumMap<Rotation,BlockState[]> PALETTES=new EnumMap<>(Rotation.class);
    static synchronized BlockState[] states(Rotation r)throws Exception{
        var ready=PALETTES.get(r);if(ready!=null)return ready;
        var pal=metadata().palette;var out=new BlockState[pal.length];
        for(int i=0;i<pal.length;i++){
            var s=pal[i].split(":",2);var name=s[0];
            if(name.equals("wither_skeleton_skull"))name="skeleton_skull"; // same silhouette, no artificial wither progression bypass
            String spec="minecraft:"+name+(s.length==1?"":"["+s[1]+"]");
            out[i]=BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(),spec,false).blockState().rotate(r);
        }
        PALETTES.put(r,out);return out;
    }
    static Optional<ResourceLocation> productionLoot(BlockPos local){
        var c=metadata().chests.get(local);return c==null?Optional.empty():Optional.of(new ResourceLocation(c.table()));
    }
}
