package de.nxclient;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;

import java.util.Map;
import java.util.Set;

/** Entscheidet, welche Partikel angezeigt werden. Ausgeschaltet im Menü = unsichtbar. */
public final class ParticleFilter {
    private static final Map<Module, Set<ParticleType<?>>> GROUPS = Map.of(
            Module.P_TOTEM, Set.<ParticleType<?>>of(ParticleTypes.TOTEM_OF_UNDYING),
            Module.P_ROCKET, Set.<ParticleType<?>>of(ParticleTypes.FIREWORK, ParticleTypes.FLASH),
            Module.P_EXPLOSION, Set.<ParticleType<?>>of(ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER,
                    ParticleTypes.GUST, ParticleTypes.SMALL_GUST,
                    ParticleTypes.GUST_EMITTER_LARGE, ParticleTypes.GUST_EMITTER_SMALL),
            Module.P_HIT, Set.<ParticleType<?>>of(ParticleTypes.CRIT, ParticleTypes.ENCHANTED_HIT,
                    ParticleTypes.DAMAGE_INDICATOR, ParticleTypes.SWEEP_ATTACK),
            Module.P_POTION, Set.<ParticleType<?>>of(ParticleTypes.ENTITY_EFFECT, ParticleTypes.EFFECT,
                    ParticleTypes.INSTANT_EFFECT));

    /** Der Partikel, den das Spiel gerade erzeugt (siehe ParticleEngineMixin). */
    private static ParticleOptions current;

    private ParticleFilter() {
    }

    public static void begin(ParticleOptions options) {
        current = options;
    }

    public static void end() {
        current = null;
    }

    public static boolean hideCurrent() {
        if (current == null) {
            return false;
        }
        ParticleType<?> type = current.getType();
        for (Map.Entry<Module, Set<ParticleType<?>>> group : GROUPS.entrySet()) {
            if (!group.getKey().enabled && group.getValue().contains(type)) {
                return true;
            }
        }
        return false;
    }
}
