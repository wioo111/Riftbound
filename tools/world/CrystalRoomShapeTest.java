package dev.riftstrata.world.landforms;

public final class CrystalRoomShapeTest {
    private static int checks;

    private static void assertThat(boolean yes, String why) {
        checks++;
        if (!yes) throw new AssertionError(why);
    }

    public static void main(String[] args) {
        int legacy = 0, vaulted = 0, fan = 0, distinct = 0;
        for(int x=2;x<=13;x++) for(int z=2;z<=10;z++) {
            int old=CrystalRoomShape.originalCrown(x,z);
            int gallery=CrystalRoomShape.crown(true,x,z), split=CrystalRoomShape.crown(false,x,z);
            assertThat(gallery>=3 && gallery<=old && split>=3 && split<=old,"mask subset or headroom");
            legacy+=old; vaulted+=gallery; fan+=split;
            if(gallery!=split) distinct++;
            if(x>=7 && x<=8) assertThat(gallery>=3 && split>=3,"paired dry corridor open");
        }
        assertThat(legacy==464 && vaulted==428 && fan==440 && distinct>=15,"population and geometry distinct");
        for(boolean gallery : new boolean[]{false,true}) {
            for(int z : new int[]{4,9}) {
                int wall=CrystalRoomShape.lightWall(gallery,z);
                assertThat((wall==2 || wall==13) && CrystalRoomShape.crown(gallery,wall,z)>=3,
                    "two fixed sidewall lights within old cut, never block return throat");
            }
            for(int x : new int[]{3,12}) for(int z : new int[]{3,6,9}) {
                int height=CrystalRoomShape.crystalBaseHeight(gallery,x,z);
                assertThat(height>=1 && height+1<=CrystalRoomShape.crown(gallery,x,z),"crystal support inside both rooms");
            }
        }
        for(int x=-4;x<=4;x++) for(int z=-4;z<=4;z++) for(int y=-45;y<=17;y++)
            assertThat(CrystalRoomShape.gallery(x,z,y)!=CrystalRoomShape.gallery(x,z,y+1),"negative/positive heights deterministic");
        System.out.printf("PASS: %d checks; original=%d, vault=%d, fan=%d, distinct columns=%d%n",checks,legacy,vaulted,fan,distinct);
    }
}
