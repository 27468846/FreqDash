package com.freqdash.app;

public enum PowerMode {
    ECO("节能模式", 0xFF17C3C8),
    BALANCED("均衡模式", 0xFFF5B81D),
    PERF("性能模式", 0xFFE8442E),
    AWAKEN("觉醒模式", 0xFFFF2D55);

    public final String label;
    public final int color;

    PowerMode(String label, int color) {
        this.label = label;
        this.color = color;
    }

    public PowerMode next() {
        PowerMode[] all = values();
        return all[(ordinal() + 1) % all.length];
    }
}
