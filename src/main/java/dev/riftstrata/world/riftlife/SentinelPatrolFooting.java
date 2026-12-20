package dev.riftstrata.world.riftlife;

final class SentinelPatrolFooting {
    private SentinelPatrolFooting() {}

    static boolean canStop(boolean loaded, boolean dynamicFloor, java.util.function.BooleanSupplier stable, boolean feetClear, boolean headClear, boolean roofClear) {
        return loaded && !dynamicFloor && feetClear && headClear && roofClear && stable.getAsBoolean();
    }
}
