package br.com.formigueiroldz;

// Prefer the display refresh rate. On slow TVs, step down to about 30 fps
// and periodically probe the faster rate again without changing game time.
final class GameFramePacer {
    private boolean reduced = true;
    private boolean initialized;
    private boolean probing;
    private int slowEvidence;
    private int probeSlowFrames;
    private int probeFrames;
    private long lastAdvance;
    private long lastDraw;
    private long nextProbe;
    private long probeStarted;
    private float drawAverage;

    boolean shouldAdvance(long now, boolean television) {
        if (television && !initialized) {
            initialized = true;
            nextProbe = now + 4000L;
        }
        if (television && reduced && !probing && now >= nextProbe) {
            if (drawAverage > 9f) nextProbe = now + 6000L;
            else {
                probing = true;
                probeStarted = now;
                probeSlowFrames = 0;
                probeFrames = 0;
                lastDraw = 0;
            }
        }
        if (television && reduced && !probing && lastAdvance != 0 && now - lastAdvance < 30L) return false;
        lastAdvance = now;
        return true;
    }

    void drawn(long now, float drawMillis, boolean television) {
        if (!television) return;
        drawAverage = drawAverage == 0f ? drawMillis : drawAverage * .9f + drawMillis * .1f;
        long gap = lastDraw == 0 ? 0 : now - lastDraw;
        lastDraw = now;
        boolean slow = drawMillis > 12f || gap > 27L;
        if (probing) {
            probeFrames++;
            if (slow) probeSlowFrames++;
            if (now - probeStarted >= 900L) {
                reduced = probeFrames < 12 || probeSlowFrames * 5 > probeFrames;
                probing = false;
                slowEvidence = 0;
                nextProbe = now + 6000L;
            }
        } else if (!reduced) {
            slowEvidence = slow ? slowEvidence + 1 : Math.max(0, slowEvidence - 1);
            if (slowEvidence >= 6) {
                reduced = true;
                nextProbe = now + 6000L;
                slowEvidence = 0;
            }
        }
    }

    void idle() {
        lastAdvance = 0;
        lastDraw = 0;
        slowEvidence = 0;
        probing = false;
    }
}
