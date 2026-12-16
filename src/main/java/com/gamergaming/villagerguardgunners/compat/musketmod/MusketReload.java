package com.gamergaming.villagerguardgunners.compat.musketmod;

/** Stage one starts the animation. Later stages on an unloaded player item already paid for a cartridge. */
record MusketReload(int stages, int ticksPerStage, int stage, boolean loaded) {
    MusketReload {
        if (stages < 1 || ticksPerStage < 1 || stage < 0 || stage > stages
                || (long) stages * ticksPerStage > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid Musket Mod loading state");
        }
    }

    int fullTicks() { return stages * ticksPerStage; }
    int remainingTicks() { return (stages - Math.max(0, stage - 1)) * ticksPerStage; }
    boolean prepaid() { return !loaded && stage > 1; }
}
