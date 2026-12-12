package com.animalesvivos.client;

import com.animalesvivos.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.decoration.ArmorStand;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * (Cliente) Al salir del agua, casi todos los animales (y los jugadores) escurren: gotas que caen del cuerpo y salpican al llegar al
 * piso, muchas al principio y cada vez menos, hasta secarse (unos 25 segundos; las de lana, 45). Cada cliente lo calcula con lo que ve:
 * no hace falta el servidor. No gotean los del agua (peces, calamares, ajolotes, ahogados...) ni los que no tienen sentido (de lava,
 * fantasmas).
 */
public final class Goteo {
    /** Ticks que le quedan mojado a cada entidad (número de entidad → ticks). */
    private static final Map<Integer, Integer> MOJADO = new HashMap<>();
    private static final Set<String> NO = Set.of("drowned", "guardian", "elder_guardian", "turtle", "frog", "tadpole", "strider", "blaze",
            "ghast", "magma_cube", "vex", "allay", "phantom", "wither", "ender_dragon", "snow_golem", "squid", "glow_squid", "dolphin");
    private static final Set<String> LANA = Set.of("sheep", "llama", "trader_llama");
    private static int ticks;

    private Goteo() {
    }

    /** Cuántos ticks tarda en secarse. */
    static int dura(LivingEntity e) {
        return LANA.contains(nombre(e)) ? 900 : 500;
    }

    /** ¿Está escurriendo? (para la prueba con fotos) */
    static boolean mojado(LivingEntity e) {
        return MOJADO.getOrDefault(e.getId(), 0) > 0;
    }

    private static String nombre(LivingEntity e) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
    }

    static boolean seMoja(LivingEntity e) {
        if (e instanceof ArmorStand || e.isInvisible() || !e.isAlive()) {
            return false;
        }
        MobCategory c = e.getType().getCategory();
        if (c == MobCategory.WATER_CREATURE || c == MobCategory.WATER_AMBIENT || c == MobCategory.UNDERGROUND_WATER_CREATURE
                || c == MobCategory.AXOLOTLS) {
            return false;
        }
        return !NO.contains(nombre(e));
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel l = mc.level;
        if (l == null || mc.player == null || !Config.goteo) {
            MOJADO.clear();
            return;
        }
        ticks++;
        RandomSource r = l.getRandom();
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(40), Goteo::seMoja)) {
            int id = e.getId(), d = dura(e);
            if (e.isInWater()) {
                MOJADO.put(id, d); // (adentro del agua no: ya está en el agua)
                continue;
            }
            Integer quedan = MOJADO.get(id);
            if (e.isInWaterOrRain()) {
                // la lluvia también moja, menos; mientras llueve encima no se ve escurrir (ya hay lluvia)
                MOJADO.put(id, Math.max(quedan == null ? 0 : quedan, d / 3));
                continue;
            }
            if (quedan == null) {
                continue;
            }
            if (quedan <= 0) {
                MOJADO.remove(id);
                continue;
            }
            MOJADO.put(id, quedan - 1);
            float f = quedan / (float) d; // 1 recién salido → 0 seco
            float prob = 0.05F + 0.7F * f * f;
            int n = r.nextFloat() < prob ? (f > 0.85F ? 3 : f > 0.5F ? 2 : 1) : 0;
            for (int i = 0; i < n; i++) {
                gota(mc, l, e, r);
            }
        }
        if (ticks % 200 == 0) {
            MOJADO.keySet().removeIf(id -> l.getEntity(id) == null);
        }
    }

    /**
     * Una gota que cae de algún lugar del cuerpo y salpica al llegar al piso (no la que se queda colgando en el aire: esa flotaba y se
     * quedaba atrás cuando el animal caminaba).
     */
    private static void gota(Minecraft mc, ClientLevel l, LivingEntity e, RandomSource r) {
        float w = e.getBbWidth(), h = e.getBbHeight();
        double x = e.getX() + (r.nextDouble() - 0.5) * w * 0.9;
        double z = e.getZ() + (r.nextDouble() - 0.5) * w * 0.9;
        double y = e.getY() + h * (0.2 + r.nextDouble() * 0.6);
        if (e == mc.player && mc.options.getCameraType().isFirstPerson()) {
            // las tuyas, del pecho para abajo (nada delante de los ojos)
            y = e.getY() + r.nextDouble() * Math.min(0.9, h * 0.5);
        }
        l.addParticle(ParticleTypes.FALLING_WATER, x, y, z, 0, 0, 0);
    }
}
