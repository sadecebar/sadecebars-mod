package dev.sadecebar.drills.nucleus;

import dev.sadecebar.drills.nucleus.scene.Cinema;

/** The sound of the "???". Until it opens it is one finished track, the same for every item. */
final class MysterySound {
    private MysterySound() {}
    static void start() { try { Cinema.mystery(true); } catch (Throwable t) { NucleusChat.problem("playing a sound", t); } }
    static void stop() { try { Cinema.mystery(false); } catch (Throwable t) { NucleusChat.problem("stopping a sound", t); } }
    /** The wheels roll and stop. false = this sound is not there (yet). */
    static boolean roll(boolean hidden) { try { return Cinema.roll(hidden); } catch (Throwable t) { NucleusChat.problem("playing a sound", t); return true; } }
    /** effect 0..2: one strong hit */
    static void open(int effect) { try { Cinema.opened(effect); } catch (Throwable t) { NucleusChat.problem("playing a sound", t); } }
}
