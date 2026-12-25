package dev.riftstrata.world.lostvillage;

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

/** Lossless authored source tiles; no world or per-root data retained. */
final class LostVillageProductionSource {
    static final int SIZE=144,HEIGHT=64,PARTS=81;
    static final String ROOT="/data/riftstrata/lost_village_production/";
    record Cache(BlockPos local,ResourceLocation table){}
    record Archaeology(BlockPos local,ResourceLocation table){}
    record Resident(String key,ResourceLocation type,BlockPos local){}
    static InputStream open(String f)throws IOException{
        var in=LostVillageProductionSource.class.getResourceAsStream(ROOT+f);
        if(in==null)throw new IOException("missing source "+f);return in;
    }
    static String text(String f)throws IOException{try(var in=open(f)){return new String(in.readAllBytes(),StandardCharsets.UTF_8);}}
    static BlockPos pos(JsonElement e){
        var a=e.getAsJsonArray();if(a.size()!=3)throw new IllegalArgumentException("source position");
        var p=new BlockPos(a.get(0).getAsInt(),a.get(1).getAsInt(),a.get(2).getAsInt());
        if(!inSource(p))throw new IllegalArgumentException("source position bound");return p;
    }
    static boolean inSource(BlockPos p){return p.getX()>=0&&p.getX()<SIZE&&p.getZ()>=0&&p.getZ()<SIZE&&p.getY()>=0&&p.getY()<HEIGHT;}
    static final class Metadata {
        final byte[] mask;final String[] palette;final Map<BlockPos,Cache> caches;
        final Map<BlockPos,Archaeology> archaeology;
        final Map<String,BlockPos> markers;final List<Resident> residents;
        Metadata()throws IOException {
            try(var gz=new GZIPInputStream(open("column-mask.bin.gz"))){mask=gz.readNBytes(SIZE*SIZE*2+1);}
            if(mask.length!=SIZE*SIZE*2)throw new IOException("source mask");
            palette=text("palette.txt").split("\\R");
            if(palette.length>65535||!palette[0].equals("air"))throw new IOException("palette");
            var j=JsonParser.parseString(text("integration.json")).getAsJsonObject();
            if(j.get("version").getAsInt()!=1||j.getAsJsonArray("parts").size()!=PARTS)throw new IOException("source roster");
            int order=0;for(var e:j.getAsJsonArray("parts")){
                var part=e.getAsJsonObject();var p=pos(part.get("origin"));var d=part.getAsJsonArray("size");
                if(part.get("order").getAsInt()!=order||p.getX()!=order/9*16||p.getZ()!=order%9*16||p.getY()!=0
                    ||d.get(0).getAsInt()!=16||d.get(1).getAsInt()!=HEIGHT||d.get(2).getAsInt()!=16)throw new IOException("source part");
                order++;
            }
            var c=new HashMap<BlockPos,Cache>();
            for(var e:j.getAsJsonArray("containers")){
                var o=e.getAsJsonObject();var p=pos(o.get("block"));
                var id=new ResourceLocation(o.get("table").getAsString());
                if(c.put(p,new Cache(p,id))!=null)throw new IOException("duplicate source cache");
            }
            if(c.size()!=16)throw new IOException("cache count");caches=Map.copyOf(c);
            // Preserve the two historical village brushable rewards as their
            // own native sites. Never treat them as refillable containers.
            var deposits=new HashMap<BlockPos,Archaeology>();
            var expectedDeposits=Set.of(new BlockPos(70,32,17),new BlockPos(98,32,11));
            var villageTable=new ResourceLocation("riftstrata","archaeology/village");
            for(var e:j.getAsJsonArray("archaeology")){
                var o=e.getAsJsonObject();var p=pos(o.get("block"));
                var table=new ResourceLocation(o.get("table").getAsString());
                if(!expectedDeposits.contains(p)||!table.equals(villageTable)||c.containsKey(p)
                    ||deposits.put(p,new Archaeology(p,table))!=null)throw new IOException("source archaeology identity");
            }
            if(!deposits.keySet().equals(expectedDeposits))throw new IOException("source archaeology roster");
            archaeology=Map.copyOf(deposits);

            var m=new HashMap<String,BlockPos>();for(var e:j.getAsJsonObject("markers").entrySet())m.put(e.getKey(),pos(e.getValue()));
            if(!m.keySet().containsAll(List.of("entry","sign","lectern","frame","cartographer_cache","grave_gate","forge_cage","forge_anvil","forge_room_min","forge_room_max","bell","return_side")))throw new IOException("source markers");
            markers=Map.copyOf(m);
            var r=new ArrayList<Resident>();var keys=new HashSet<String>();
            for(var e:j.getAsJsonArray("encounters")){
                var o=e.getAsJsonObject();String key=o.get("key").getAsString();
                if(!keys.add(key))throw new IOException("duplicate source encounter");
                r.add(new Resident(key,new ResourceLocation(o.get("type").getAsString()),pos(o.get("block"))));
            }
            if(r.size()!=12)throw new IOException("encounter count");residents=List.copyOf(r);
        }
        int lower(int x,int z){return mask[(x*SIZE+z)*2]&255;}
        int upper(int x,int z){return mask[(x*SIZE+z)*2+1]&255;}
    }
    private static final class Holder {static final Metadata DATA=load();static Metadata load(){try{return new Metadata();}catch(Exception e){throw new IllegalStateException("lost village source",e);}}}
    static Metadata metadata(){return Holder.DATA;}
    static final class Tile {
        final short[] raw=new short[16*16*HEIGHT];
        int state(int x,int y,int z){return raw[((x&15)*16+(z&15))*HEIGHT+y]&65535;}
    }
    static Tile tile(int lx,int lz)throws IOException{
        if(lx<0||lz<0||lx>=SIZE||lz>=SIZE||(lx&15)!=0||(lz&15)!=0)throw new IOException("tile index");
        int n=lx/16*9+lz/16;byte[] raw;
        try(var gz=new GZIPInputStream(open(String.format(Locale.ROOT,"parts/%03d.bin.gz",n)))){raw=gz.readNBytes(16*16*HEIGHT*2+1);}
        var t=new Tile();if(raw.length!=t.raw.length*2)throw new IOException("tile length");
        for(int k=0;k<t.raw.length;k++){
            int id=(raw[k*2]&255)|((raw[k*2+1]&255)<<8);
            if(id>=metadata().palette.length)throw new IOException("source palette index");t.raw[k]=(short)id;
        }
        return t;
    }
    private static final EnumMap<Rotation,BlockState[]> STATES=new EnumMap<>(Rotation.class);
    static synchronized BlockState[] states(Rotation rotation)throws Exception{
        var ready=STATES.get(rotation);if(ready!=null)return ready;
        String[] pal=metadata().palette;var out=new BlockState[pal.length];
        for(int n=0;n<pal.length;n++){
            var a=pal[n].split(":",2);
            String spec="minecraft:"+a[0]+(a.length==1?"":"["+a[1]+"]");
            out[n]=BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(),spec,false).blockState().rotate(rotation);
        }
        STATES.put(rotation,out);return out;
    }
}
