package com.celular.fab;

/** Solo una marca (ver {@link SubscribeEvent}). */
public @interface Mod {
    @interface EventBusSubscriber {
        String modid() default "";

        Dist[] value() default {};

        Bus bus() default Bus.FORGE;

        enum Bus {
            FORGE, MOD
        }
    }
}
