package ru.astral.arms.shinobi;

import net.minecraft.nbt.CompoundTag;

/** Per-player shinobi state. Timers are absolute overworld game times. */
public class ShinobiData {
    public static final int MAX_GEMS = 8;

    public boolean headband;
    public int gems;
    public long cloakEnd, cloakReady;
    public long sageEnd, sageReady;
    public long cloneReady, rasenganReady;

    // Not saved: used to notice that a mode has just run out.
    boolean cloakWasOn, sageWasOn;

    /** One tail from the start, +1 per gem, at most 9. */
    public int tails() { return 1 + gems; }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("headband", headband);
        t.putInt("gems", gems);
        t.putLong("cloakEnd", cloakEnd);
        t.putLong("cloakReady", cloakReady);
        t.putLong("sageEnd", sageEnd);
        t.putLong("sageReady", sageReady);
        t.putLong("cloneReady", cloneReady);
        t.putLong("rasenganReady", rasenganReady);
        return t;
    }

    public void load(CompoundTag t) {
        headband = t.getBoolean("headband");
        gems = Math.min(MAX_GEMS, t.getInt("gems"));
        cloakEnd = t.getLong("cloakEnd");
        cloakReady = t.getLong("cloakReady");
        sageEnd = t.getLong("sageEnd");
        sageReady = t.getLong("sageReady");
        cloneReady = t.getLong("cloneReady");
        rasenganReady = t.getLong("rasenganReady");
    }
}
