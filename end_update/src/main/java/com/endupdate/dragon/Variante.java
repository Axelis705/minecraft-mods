package com.endupdate.dragon;

/**
 * Cómo es el dragón. La primera vez siempre es el de siempre; al revivirlo con cristales sale una de las otras tres, más fuerte y con
 * algo propio: la Brasa deja el piso ardiendo, la Escarcha congela y la Tormenta persigue con rayos.
 */
public enum Variante {
    NORMAL("", 0xB26BFF, 0xE2C4FF, 0x9FD8FF, 0xFF7AC8),
    BRASA("brasa", 0xFF7420, 0xFFD69A, 0xFFB04A, 0xFF3E24),
    ESCARCHA("escarcha", 0x3FA8FF, 0xD2F3FF, 0xA6F2FF, 0x7C9CFF),
    TORMENTA("tormenta", 0xF0CC2E, 0xFFF7C2, 0xC4DCFF, 0xFFF27A);

    /** Como se llama en los archivos ("" = el de siempre). */
    public final String id;
    /** Los colores de lo que suelta: el fuerte, el claro, el de los cristales y el del aviso de peligro. */
    public final int fuerte, claro, hielo, peligro;

    Variante(String id, int fuerte, int claro, int hielo, int peligro) {
        this.id = id;
        this.fuerte = fuerte;
        this.claro = claro;
        this.hielo = hielo;
        this.peligro = peligro;
    }

    public static Variante de(int n) {
        return values()[Math.max(0, Math.min(values().length - 1, n))];
    }

    public static Variante de(String id) {
        for (Variante v : values()) {
            if (v.id.equals(id)) {
                return v;
            }
        }
        return NORMAL;
    }

    /** (Servidor) Lo que le deja a quien le pega: fuego, frío o una sacudida. */
    public void dejar(net.minecraft.world.entity.LivingEntity a) {
        switch (this) {
            case BRASA -> com.endupdate.Ver.encender(a, 3);
            case ESCARCHA -> {
                a.setTicksFrozen(Math.min(a.getTicksRequiredToFreeze() + 90, a.getTicksFrozen() + 110));
                a.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
            }
            case TORMENTA -> {
                a.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 60, 0));
                if (a.level() instanceof net.minecraft.server.level.ServerLevel l) {
                    l.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, a.getX(), a.getY() + 1, a.getZ(), 26, 0.4, 0.7, 0.4, 0.4);
                }
            }
            default -> {
            }
        }
    }

    /** El sufijo de sus texturas. */
    public String sufijo() {
        return id.isEmpty() ? "" : "_" + id;
    }
}
