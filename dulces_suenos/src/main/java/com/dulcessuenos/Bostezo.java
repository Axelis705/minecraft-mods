package com.dulcessuenos;

import com.dulcessuenos.plat.Plat;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Bostezos que se contagian: si llevas un día de Minecraft sin dormir, de noche a veces bostezas (se oye, sale un vaho y tu cámara
 * se inclina un poco). Quien esté cerca, jugador o aldeano, a veces bosteza también... como en la vida real.
 */
public final class Bostezo {
    private static final Map<UUID, Long> ULTIMO = new HashMap<>();
    /** Cuántos bostezos van (para las pruebas). */
    public static int cuenta;

    private Bostezo() {
    }

    static void tick(MinecraftServer s) {
        if (!Config.bostezos || Tareas.ahora() % 20 != 0) {
            return;
        }
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (p.isSleeping() || p.isSpectator() || !p.isAlive() || p.getRandom().nextInt(8) != 0) {
                continue;
            }
            long dia = Plat.dayTime(p.level()) % 24000L;
            boolean noche = dia > 12800 && dia < 23200;
            int sinDormir = p.getStats().getValue(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
            if (noche && sinDormir >= Config.diasParaBostezar * 24000) {
                bostezar(p, true);
            }
        }
    }

    /** Bosteza (si no bostezó hace poco). Si {@code contagia}, a los de cerca se les puede pegar. */
    public static boolean bostezar(LivingEntity e, boolean contagia) {
        if (!(e.level() instanceof ServerLevel level)) {
            return false;
        }
        long ahora = Tareas.ahora();
        Long antes = ULTIMO.get(e.getUUID());
        if (antes != null && ahora - antes < 20 * 45) {
            return false;
        }
        ULTIMO.put(e.getUUID(), ahora);
        cuenta++;
        float tono = e.getType() == com.dulcessuenos.plat.Tipos.VILLAGER ? 1.15F : 0.95F + e.getRandom().nextFloat() * 0.1F;
        level.playSound(null, e.getX(), e.getEyeY(), e.getZ(), Registro.BOSTEZO.get(), e instanceof ServerPlayer ? SoundSource.PLAYERS
                : SoundSource.NEUTRAL, 0.9F, tono);
        // el vaho del bostezo lo ven los demás; al que bosteza no se le manda (en primera persona le saldría pegado a los ojos,
        // como cuadros blancos enormes): él ya lo siente con la cámara y el sonido
        Vec3 boca = e.getEyePosition().add(e.getLookAngle().scale(0.35)).add(0, -0.1, 0);
        for (ServerPlayer ver : level.players()) {
            if (ver == e) {
                continue;
            }
            //#if MC >= 26.1
            //$$ level.sendParticles(ver, ParticleTypes.CLOUD, false, false, boca.x, boca.y, boca.z, 3, 0.05, 0.03, 0.05, 0.005);
            //#else
            level.sendParticles(ver, ParticleTypes.CLOUD, false, boca.x, boca.y, boca.z, 3, 0.05, 0.03, 0.05, 0.005);
            //#endif
        }
        if (contagia) {
            for (LivingEntity o : level.getEntitiesOfClass(LivingEntity.class, new AABB(e.blockPosition()).inflate(10),
                    x -> x != e && (x instanceof ServerPlayer || x.getType() == com.dulcessuenos.plat.Tipos.VILLAGER) && x.isAlive())) {
                if (o instanceof ServerPlayer sp && (sp.isSleeping() || sp.isSpectator())) {
                    continue;
                }
                if (siempreContagia || level.getRandom().nextFloat() < 0.6F) {
                    Tareas.en(25 + level.getRandom().nextInt(35), () -> bostezar(o, false));
                }
            }
        }
        return true;
    }

    static void salio(UUID u) {
        ULTIMO.remove(u);
    }

    /** Solo para las pruebas: que se le pegue a todos (para que no dependa de la suerte). */
    public static boolean siempreContagia;

    public static void limpiarPrueba() {
        ULTIMO.clear();
    }
}
