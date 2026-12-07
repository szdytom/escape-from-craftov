package dev.craftov;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class GunnerSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Craftov.ID);
    static final Holder<SoundEvent> VILLAGER = register("gunner_alert_villager");
    static final Holder<SoundEvent> PILLAGER = register("gunner_alert_pillager");
    static final Holder<SoundEvent> VINDICATOR = register("gunner_alert_vindicator");
    static final Holder<SoundEvent> RAISE_GUN = register("gunner_raise_gun");

    static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }

    private static Holder<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Craftov.id(name)));
    }

    static Holder<SoundEvent> alert(RaidEncounters.Duty duty, YardGunner.Faction faction) {
        return switch (duty) {
            case BOMBER, MERCENARY -> PILLAGER;
            case REGULAR -> switch (faction) {
                case SCAVENGERS -> VILLAGER;
                case FREIGHT_CREW, BOMBERS, RAIDERS -> PILLAGER;
                case SECURITY -> VINDICATOR;
            };
            default -> VINDICATOR;
        };
    }
}
