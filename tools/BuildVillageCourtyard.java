import java.io.File;
import net.minecraft.nbt.*;
class BuildVillageCourtyard {
    public static void main(String[] args)throws Exception{
        var source=new File(args[0]);var output=new File(args[1]);
        if(output.exists()||source.getCanonicalFile().equals(output.getCanonicalFile()))throw new IllegalArgumentException("new output only");
        var root=NbtIo.readCompressed(source);
        var size=root.getList("size",Tag.TAG_INT);
        if(size.size()!=3||size.getInt(0)!=17||size.getInt(1)!=14||size.getInt(2)!=19||root.contains("palettes")
           ||!root.getList("entities",Tag.TAG_COMPOUND).isEmpty())throw new IllegalArgumentException("wrong deck");
        var palette=root.getList("palette",Tag.TAG_COMPOUND);
        var rows=root.getList("blocks",Tag.TAG_COMPOUND);
        if(rows.size()!=318)throw new IllegalArgumentException("wrong deck footprint");
        int removed=0;
        for(int i=rows.size()-1;i>=0;i--){
            var row=rows.getCompound(i);var pos=row.getList("pos",Tag.TAG_INT);
            int x=pos.getInt(0),y=pos.getInt(1),z=pos.getInt(2);
            if(z<2||z>6||!(y==6&&x==4||y==5&&(x==3||x==5||(x==2||x==6)&&(z==2||z==6))))continue;
            String name=palette.getCompound(row.getInt("state")).getString("Name");
            if(row.contains("nbt")||!name.equals("minecraft:spruce_planks")&&!name.equals("minecraft:stripped_spruce_log"))
                throw new IllegalArgumentException("not a stock west roof");
            rows.remove(i);removed++;
        }
        if(removed!=19)throw new IllegalArgumentException("not precisely the west roof");
        NbtIo.writeCompressed(root,output);
    }
}
