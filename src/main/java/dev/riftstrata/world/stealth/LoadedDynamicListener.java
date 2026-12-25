package dev.riftstrata.world.stealth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.GameEventListenerRegistry;

/**
 * Native entity listener lifecycle with nonblocking FULL chunk readback.
 * Native tracking can begin during proto-to-FULL promotion: never ask the
 * normal blocking getChunk path to register or unregister a listener there.
 * Each actual tracked owner retries during its own ordinary entity tick.
 */
public final class LoadedDynamicListener<T extends GameEventListener> extends DynamicGameEventListener<T> {
    private final T listener;
    private boolean tracking;
    private SectionPos section;
    private LevelChunk registeredChunk;
    private GameEventListenerRegistry registry;

    public LoadedDynamicListener(T listener) {
        super(listener);
        this.listener=listener;
    }

    @Override public void add(ServerLevel level) {
        tracking=true;
        refresh(level);
    }

    @Override public void move(ServerLevel level) {
        refresh(level);
    }

    @Override public void remove(ServerLevel level) {
        tracking=false;
        detach();
    }

    /** Retry only on the owner entity's own normal server tick. */
    public void refresh(ServerLevel level) {
        if(!tracking)return;
        var at=listener.getListenerSource().getPosition(level);
        if(at.isEmpty()){detach();return;}
        var next=SectionPos.of(BlockPos.containing(at.get()));
        // Check actual loaded Chunk identity even if the owner has not
        // moved: a previous section's dispatcher may have been discarded.
        var actual=level.getChunkSource().getChunkNow(next.x(),next.z());
        if(actual==null){detach();return;}
        if(actual==registeredChunk&&next.equals(section)&&registry!=null)return;
        detach();
        var current=actual.getListenerRegistry(next.y());
        current.register(listener);
        section=next;
        registeredChunk=actual;
        registry=current;
    }

    private void detach() {
        var previous=registry;
        registry=null;
        registeredChunk=null;
        section=null;
        // The actual old registry is already in hand. Never resolve the old
        // section by a world chunk query during removal or movement.
        if(previous!=null)previous.unregister(listener);
    }
}
