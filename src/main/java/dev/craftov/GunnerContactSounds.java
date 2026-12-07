package dev.craftov;

import java.util.HashMap;
import java.util.Map;

final class GunnerContactSounds<T> {
    private static final int RESET_TICKS = 40;
    private static final int VOICE_LEAD_TICKS = 10;
    private static final int VOICE_BEFORE_RAISE_TICKS = 6;
    private static final int RAISE_LEAD_TICKS = 4;
    private final Map<T, Contact> contacts = new HashMap<>();

    void forgetExpired(int tick) {
        contacts.values().removeIf(contact -> tick - contact.lastSeen >= RESET_TICKS);
    }

    Contact observe(T target, int tick) {
        var contact = contacts.computeIfAbsent(target, ignored -> new Contact());
        contact.lastSeen = tick;
        return contact;
    }

    Contact get(T target) {
        return contacts.get(target);
    }

    static final class Contact {
        private int lastSeen;
        private int raiseAfter;
        private int fireAfter;
        private boolean voiced;
        private boolean raised;
        private boolean fired;

        boolean voice(int tick) {
            if (voiced || fired) return false;
            voiced = true;
            raiseAfter = tick + VOICE_BEFORE_RAISE_TICKS;
            fireAfter = Math.max(fireAfter, tick + VOICE_LEAD_TICKS);
            return true;
        }

        boolean raise(int tick) {
            if (raised || fired || tick < raiseAfter) return false;
            raised = true;
            fireAfter = Math.max(fireAfter, tick + RAISE_LEAD_TICKS);
            return true;
        }

        boolean canFire(int tick, boolean expectsRaise) {
            return fired || tick >= fireAfter && (!expectsRaise || raised);
        }

        void fired() {
            fired = true;
        }
    }
}
