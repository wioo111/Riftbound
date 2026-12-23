package dev.riftstrata.encounter;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** A single encounter slot in the owning dimension. */
final class EncounterSavedData extends SavedData {
    UUID owner;
    UUID active;
    UUID refund;
    long due;
    long next;
    long expires;
    long worldEventDayTime;
    Long bloodClockOffset;
    boolean bloodClockMoving;
    int worldEventKind;
    boolean manual;
    BlockPos site;
    BlockPos tideChest;

    static EncounterSavedData get(ServerLevel level, String key) {
        return level.getDataStorage().computeIfAbsent(EncounterSavedData::load, EncounterSavedData::new, key);
    }

    static EncounterSavedData peek(ServerLevel level, String key) {
        return level.getDataStorage().get(EncounterSavedData::load, key);
    }

    private static EncounterSavedData load(CompoundTag tag) {
        var data = new EncounterSavedData();
        if (tag.hasUUID("Owner")) data.owner = tag.getUUID("Owner");
        if (tag.hasUUID("Active")) data.active = tag.getUUID("Active");
        if (tag.hasUUID("Refund")) data.refund = tag.getUUID("Refund");
        data.due = tag.getLong("Due");
        data.next = tag.getLong("Next");
        data.expires = tag.getLong("Expires");
        data.worldEventDayTime = tag.getLong("WorldEventDayTime");
        if (tag.contains("BloodClockOffset", Tag.TAG_LONG)) {
            data.bloodClockOffset=tag.getLong("BloodClockOffset");
            data.bloodClockMoving=!tag.contains("BloodClockMoving",Tag.TAG_BYTE) || tag.getBoolean("BloodClockMoving");
        }
        data.worldEventKind = tag.getInt("WorldEventKind");
        data.manual = tag.getBoolean("Manual");
        if (tag.contains("Site")) data.site = BlockPos.of(tag.getLong("Site"));
        if (tag.contains("TideChest", Tag.TAG_LONG)) data.tideChest = BlockPos.of(tag.getLong("TideChest"));
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        if (owner != null) tag.putUUID("Owner", owner);
        if (active != null) tag.putUUID("Active", active);
        if (refund != null) tag.putUUID("Refund", refund);
        if (site != null) tag.putLong("Site", site.asLong());
        if (tideChest != null) tag.putLong("TideChest", tideChest.asLong());
        tag.putLong("Due", due);
        tag.putLong("Next", next);
        tag.putLong("Expires", expires);
        if (bloodClockOffset != null) {
            tag.putLong("BloodClockOffset",bloodClockOffset);
            tag.putBoolean("BloodClockMoving",bloodClockMoving);
        }
        if (owner != null && (worldEventKind != 0 || worldEventDayTime != 0)) {
            tag.putLong("WorldEventDayTime", worldEventDayTime);
            if (worldEventKind != 0) tag.putInt("WorldEventKind", worldEventKind);
        }
        tag.putBoolean("Manual", manual);
        return tag;
    }
}
