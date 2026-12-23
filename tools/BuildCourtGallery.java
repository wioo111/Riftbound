import java.io.File;
import net.minecraft.nbt.*;

/** Derive the currently shipped Palace Gallery from the verified passage/loot template. */
class BuildCourtGallery {
    public static void main(String[] args)throws Exception{
        var source=new File(args[0]);
        var output=new File(args[1]);
        if(output.exists()||source.getCanonicalFile().equals(output.getCanonicalFile()))throw new IllegalArgumentException("new output only");
        var root=NbtIo.readCompressed(source);
        var size=root.getList("size",Tag.TAG_INT);
        if(size.size()!=3||size.getInt(0)!=17||size.getInt(1)!=14||size.getInt(2)!=19||root.contains("palettes")
           ||!root.getList("entities",Tag.TAG_COMPOUND).isEmpty())throw new IllegalArgumentException("wrong palace shape");
        var rows=root.getList("blocks",Tag.TAG_COMPOUND);
        var palette=root.getList("palette",Tag.TAG_COMPOUND);
        var names=new java.util.HashMap<String,Integer>();
        for(int i=0;i<palette.size();i++)names.put(palette.getCompound(i).getString("Name"),i);
        Integer pillar=names.get("minecraft:cracked_polished_blackstone_bricks");
        if(pillar==null)throw new IllegalArgumentException("missing original stone palette");
        for(int x:new int[]{6,7,9,10}){
            int found=0;
            for(Tag tag:rows){
                var row=(CompoundTag)tag;var p=row.getList("pos",Tag.TAG_INT);
                if(p.getInt(0)!=x||p.getInt(2)!=6)continue;
                int y=p.getInt(1);
                if(y==2)throw new IllegalArgumentException("existing pillar");
                if(y==3&&palette.getCompound(row.getInt("state")).getString("Name").equals("minecraft:chiseled_polished_blackstone"))found|=1;
                if(y==1&&java.util.Set.of("minecraft:tuff","minecraft:polished_blackstone_wall").contains(
                    palette.getCompound(row.getInt("state")).getString("Name")))found|=2;
            }
            if(found!=3)throw new IllegalArgumentException("pillar would move the historical north wall");
            var node=new CompoundTag();var pos=new ListTag();
            for(int n:new int[]{x,2,6})pos.add(IntTag.valueOf(n));
            node.put("pos",pos);node.putInt("state",pillar);rows.add(node);
        }
        NbtIo.writeCompressed(root,output);
    }
}
