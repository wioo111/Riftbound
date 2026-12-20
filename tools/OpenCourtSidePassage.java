import java.io.File;
import net.minecraft.nbt.*;
class OpenCourtSidePassage {
    private static boolean route(int x,int z) {
        return x==11&&z>=6&&z<=12
            || z==12&&x>=8&&x<=10;
    }
    public static void main(String[] a) throws Exception {
        var src=new File(a[0]); var out=new File(a[1]);
        if(out.exists()||src.getCanonicalFile().equals(out.getCanonicalFile()))throw new IllegalArgumentException("new output only");
        var root=NbtIo.readCompressed(src);
        var pal=root.getList("palette",Tag.TAG_COMPOUND);
        var list=root.getList("blocks",Tag.TAG_COMPOUND);
        if(root.contains("palettes")||!root.getList("entities",Tag.TAG_COMPOUND).isEmpty())throw new IllegalArgumentException("unexpected palette/entities");
        int walls=0,floors=0,routeFloors=0; boolean barrel=false;
        for(int i=list.size()-1;i>=0;i--){
            var b=list.getCompound(i);var p=b.getList("pos",Tag.TAG_INT); 
            int x=p.getInt(0),y=p.getInt(1),z=p.getInt(2);
            if(x<5||x>11||z<6||z>12)throw new IllegalArgumentException("not the original 49-cell authored court");
            String value=pal.getCompound(b.getInt("state")).getString("Name");
            if(y==0){if(!value.equals("minecraft:smooth_basalt"))throw new IllegalArgumentException("unexpected floor");floors++;if(route(x,z))routeFloors++;}
            if((x==11||x==5)&&y==1&&z==12&&value.equals("minecraft:barrel")){
                if(barrel||!b.getCompound("nbt").getString("LootTable").equals("minecraft:chests/stronghold_corridor"))
                    throw new IllegalArgumentException("unexpected loot");
                barrel=true;
                if(x==11){p.set(0,IntTag.valueOf(5));continue;}
            }
            if(y>0&&route(x,z)){
                if(x!=11||(y!=1&&y!=2)||z!=6||!value.equals("minecraft:cracked_polished_blackstone_bricks")||b.contains("nbt"))
                    throw new IllegalArgumentException("unexpected route obstruction "+p+" "+value);
                list.remove(i);walls++;
            }
        }
        if((walls!=0&&walls!=2)||floors!=49||routeFloors!=10||!barrel)throw new IllegalArgumentException("wrong court");
        NbtIo.writeCompressed(root,out);
        System.out.printf("authored route=%d floors=%d opened=%d original loot=%s%n",routeFloors,floors,walls,barrel);
    }
}

