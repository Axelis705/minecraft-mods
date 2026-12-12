package com.sesientereal.client;

import com.sesientereal.Clima;
import com.sesientereal.Config;
import com.sesientereal.Registro;
import com.sesientereal.SeSienteReal;
import com.sesientereal.plat.Ids;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * (Cliente) La nieve que se te junta encima: si estás quieto mientras te nieva, en unos 40 segundos quedas cubierto (cabeza, hombros,
 * brazos). Al moverte te la sacudes (cae nieve y suena), y bajo techo o sin nevar se derrite poco a poco. Se ve en todos los jugadores
 * (cada cliente lo calcula: no hace falta el servidor). En primera persona, con mucha nieve, se escarchan las orillas de la pantalla.
 */
public final class Nieve {
    static final ResourceLocation ESCARCHA = Ids.rl(SeSienteReal.MODID, "textures/misc/escarcha.png");
    private static final Map<UUID, Float> NIVEL = new HashMap<>();
    private static final Map<UUID, Vec3> ANTES = new HashMap<>();
    private static final Set<UUID> SACUDIENDO = new HashSet<>();
    private static int ticks;

    private Nieve() {
    }

    public static float de(UUID id) {
        return NIVEL.getOrDefault(id, 0F);
    }

    /** Para la prueba con fotos. */
    static void poner(UUID id, float n) {
        NIVEL.put(id, n);
    }

    static void tick() {
        ticks++;
        ClientLevel l = Minecraft.getInstance().level;
        if (l == null) {
            NIVEL.clear();
            ANTES.clear();
            return;
        }
        for (Player p : l.players()) {
            UUID id = p.getUUID();
            Vec3 pos = p.position();
            Vec3 a = ANTES.put(id, pos);
            boolean quieto = a != null && a.distanceToSqr(pos) < 0.0009;
            float n = NIVEL.getOrDefault(id, 0F);
            boolean nieva = Config.nieve && !p.isSpectator() && Clima.nieva(l, BlockPos.containing(p.getEyePosition()));
            if (nieva && quieto) {
                n = Math.min(1F, n + 1F / (20 * 40));
                SACUDIENDO.remove(id);
            } else if (!quieto && n > 0) {
                float antes = n;
                n = Math.max(0F, n - 1F / (20 * 1.3F));
                sacudir(l, p, antes, SACUDIENDO.add(id));
            } else if (!nieva && n > 0) {
                n = Math.max(0F, n - 1F / (20 * 25));
            }
            if (n <= 0) {
                NIVEL.remove(id);
                SACUDIENDO.remove(id);
            } else {
                NIVEL.put(id, n);
            }
        }
        if (ticks % 400 == 0) {
            Set<UUID> hay = new HashSet<>();
            l.players().forEach(p -> hay.add(p.getUUID()));
            ANTES.keySet().retainAll(hay);
            NIVEL.keySet().retainAll(hay);
        }
    }

    /** Al moverse cae la nieve (más mientras más traía). */
    private static void sacudir(ClientLevel l, Player p, float n, boolean empieza) {
        if (n < 0.08F) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        // la tuya, en primera persona, cae alrededor y abajo de los ojos (pegada a la cámara se veían cuadros enormes)
        boolean yo = p == mc.player && mc.options.getCameraType().isFirstPerson();
        int cuantas = 1 + (int) (n * 4);
        for (int i = 0; i < cuantas; i++) {
            double x, y, z;
            if (yo) {
                double ang = l.getRandom().nextDouble() * Math.PI * 2, r = 0.42 + l.getRandom().nextDouble() * 0.25;
                x = p.getX() + Math.cos(ang) * r;
                z = p.getZ() + Math.sin(ang) * r;
                y = p.getY() + 0.15 + l.getRandom().nextDouble() * 0.9;
            } else {
                x = p.getX() + (l.getRandom().nextDouble() - 0.5) * 0.7;
                y = p.getY() + 0.9 + l.getRandom().nextDouble() * 1.0;
                z = p.getZ() + (l.getRandom().nextDouble() - 0.5) * 0.7;
            }
            l.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()), x, y, z, 0, 0, 0);
        }
        if (empieza && n > 0.25F) {
            l.playLocalSound(p.getX(), p.getY() + 1, p.getZ(), Registro.SACUDIR.get(), SoundSource.PLAYERS, 0.35F + 0.4F * n,
                    0.9F + l.getRandom().nextFloat() * 0.2F, false);
        }
    }

    /** La escarcha en las orillas de la pantalla (primera persona). */
    static void pantalla(G g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        float n = de(mc.player.getUUID());
        if (n > 0.3F) {
            int a = (int) (Math.min(1F, (n - 0.3F) / 0.7F) * 210);
            g.blitTint(ESCARCHA, 0, 0, w, h, 0, 0, 256, 256, 256, 256, (a << 24) | 0xFFFFFF);
        }
    }
}
