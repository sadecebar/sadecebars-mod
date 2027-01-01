package dev.sadecebar.drills.track;

/** Counts the time in which the player does something. After a while without that it stops, and the while itself does not count either. */
final class TrackClock {
    private long last; // when something was done, 0 = not running

    /** @return milliseconds to write down */
    long active(long now, long limit) {
        long d = last == 0 || now < last || now - last > limit ? 0 : now - last;
        last = now;
        return d;
    }
    /** Not written down yet: it only counts when the player goes on. */
    long open(long now, long limit) { return last == 0 || now < last || now - last > limit ? 0 : now - last; }
    boolean afk(long now, long limit) { return last != 0 && now - last > limit; }
    /** Left the place. @return milliseconds to write down */
    long stop(long now, long limit) { long d = open(now, limit); last = 0; return d; }
    void start(long now) { if (last == 0) last = now; }
}
