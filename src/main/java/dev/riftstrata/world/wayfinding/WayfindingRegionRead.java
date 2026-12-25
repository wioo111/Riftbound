package dev.riftstrata.world.wayfinding;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import net.minecraft.nbt.StreamTagVisitor.ValueResult;
import net.minecraft.nbt.TagType;
import net.minecraft.nbt.visitors.CollectToTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;

/** Marker and no-create operation for this mod's own async survey, never general chunk reads. */
public final class WayfindingRegionRead {
    private WayfindingRegionRead(){}
    public interface Installed {}
    public static final class Absence extends CollectToTag {
        final ChunkPos expected; final Path path;
        boolean seen,absent;
        public Absence(ChunkPos expected,Path path){this.expected=expected;this.path=path.toAbsolutePath().normalize();}
        public boolean provenAbsent(){return !seen&&absent;}
        @Override public ValueResult visitRootEntry(TagType<?> t){seen=true;return ValueResult.HALT;}
        @Override public ValueResult visitEnd(){seen=true;return ValueResult.HALT;}
    }
    /** Entered from the native serialized I/O worker only if no PendingStore exists.
     * A pending removal yields no callback at all; that is UNKNOWN, not a virgin slot.
     * No vanilla region is opened here. Header reads never use WRITE or CREATE. */
    public static void examine(Absence p,ChunkPos actual,Path folder,Long2ObjectLinkedOpenHashMap<RegionFile> cache){
        if(!actual.equals(p.expected))return;
        int rx=Math.floorDiv(actual.x,32),rz=Math.floorDiv(actual.z,32);
        Path file=folder.resolve("r."+rx+"."+rz+".mca").toAbsolutePath().normalize();
        if(!file.equals(p.path))return;
        RegionFile open=cache.get(ChunkPos.asLong(rx,rz));
        try{
            var dir=Files.readAttributes(folder,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
            if(!dir.isDirectory())return;
            // An external payload without a regional pointer is inconsistent, not virgin terrain.
            if(!Files.notExists(folder.resolve("c."+actual.x+"."+actual.z+".mcc"),LinkOption.NOFOLLOW_LINKS))return;
            BasicFileAttributes a;
            try{a=Files.readAttributes(file,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);}
            catch(NoSuchFileException missing){
                if(open==null)p.absent=true;
                return;
            }
            if(!a.isRegularFile()||a.size()<8192||open!=null&&open.hasChunk(actual))return;
            try(var channel=FileChannel.open(file,StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS)){
                long off=4L*(Math.floorMod(actual.x,32)+32*Math.floorMod(actual.z,32));
                var slot=ByteBuffer.allocate(4);
                while(slot.hasRemaining())if(channel.read(slot,off+slot.position())<=0)return;
                slot.flip();p.absent=slot.getInt()==0;
            }
        }catch(IOException|SecurityException unavailable){/* UNKNOWN */}
    }
}
