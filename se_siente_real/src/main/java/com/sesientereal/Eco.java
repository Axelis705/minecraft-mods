package com.sesientereal;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * El eco de las cuevas: si escribes en el chat dentro de una cueva (sin cielo encima), los que están cerca oyen cómo se repite la última
 * palabra cada vez más bajito: "...hola..." "...ola..." "...la...". Una cueva grande hace más eco que un túnel; afuera no hay eco.
 */
public final class Eco {
    /** Cuántos ecos sonaron (para las pruebas). */
    public static int ecos;
    private static final Vec3[] RAYOS;

    static {
        List<Vec3> l = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            l.add(new Vec3(Math.cos(a), 0, Math.sin(a)));
            l.add(new Vec3(Math.cos(a) * 0.7, 0.7, Math.sin(a) * 0.7).normalize());
        }
        l.add(new Vec3(0, 1, 0));
        l.add(new Vec3(0, -1, 0));
        RAYOS = l.toArray(new Vec3[0]);
    }

    private Eco() {
    }

    /** Alguien escribió en el chat. */
    static void hablo(ServerPlayer p, String texto) {
        if (!Config.eco || texto == null || texto.isBlank() || p.isSpectator()) {
            return;
        }
        ServerLevel l = (ServerLevel) p.level();
        double amp = amplitud(l, BlockPos.containing(p.getEyePosition()));
        if (amp < 4.5) {
            return;
        }
        List<String> partes = ecos(texto, amp >= 13 ? 3 : amp >= 8 ? 2 : 1);
        int paso = (int) (10 + Math.min(amp, 24) * 0.7);
        for (int i = 0; i < partes.size(); i++) {
            int k = i;
            String t = partes.get(i);
            Tareas.en(paso * (i + 1), () -> sonar(l, p, t, k));
        }
    }

    /**
     * -1 si no es cueva (se ve el cielo o entra su luz); si lo es, qué tan grande es: el promedio de lo que recorren 18 rayos hasta chocar
     * con la roca (hasta 32 bloques).
     */
    public static double amplitud(ServerLevel l, BlockPos ojo) {
        if (l.canSeeSky(ojo) || l.getBrightness(LightLayer.SKY, ojo) > 4) {
            return -1;
        }
        double suma = 0;
        for (Vec3 d : RAYOS) {
            suma += rayo(l, ojo, d, 32);
        }
        return suma / RAYOS.length;
    }

    private static double rayo(ServerLevel l, BlockPos o, Vec3 d, int max) {
        Vec3 c = Vec3.atCenterOf(o);
        for (int t = 1; t <= max; t++) {
            BlockPos q = BlockPos.containing(c.x + d.x * t, c.y + d.y * t, c.z + d.z * t);
            BlockState st = l.getBlockState(q);
            if (!st.getCollisionShape(l, q).isEmpty()) {
                return t;
            }
        }
        return max;
    }

    /** Lo que regresa el eco: la última palabra, cada vez un poquito más corta. */
    public static List<String> ecos(String texto, int n) {
        String[] palabras = texto.trim().split("\\s+");
        String ultima = palabras[palabras.length - 1].replaceAll("[^\\p{L}\\p{N}]", "");
        if (ultima.isEmpty()) {
            ultima = palabras[palabras.length - 1];
        }
        if (ultima.length() > 18) {
            ultima = ultima.substring(ultima.length() - 18);
        }
        List<String> l = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String w = ultima.length() > 3 + i ? ultima.substring(i) : ultima;
            l.add("  ".repeat(i + 1) + "..." + w.toLowerCase() + "...");
        }
        return l;
    }

    private static void sonar(ServerLevel l, ServerPlayer quien, String t, int k) {
        if (quien.isRemoved()) {
            return;
        }
        Component c = Component.literal(t).withStyle(k == 0 ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC);
        for (ServerPlayer o : l.players()) {
            if (o.distanceToSqr(quien) < 48 * 48) {
                o.sendSystemMessage(c);
            }
        }
        l.playSound(null, quien.blockPosition(), Registro.ECO.get(), SoundSource.PLAYERS, 0.6F / (k + 1), 1.0F - k * 0.06F);
        ecos++;
    }
}
