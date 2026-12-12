package com.sesientereal.client;

import com.mojang.authlib.GameProfile;
import com.sesientereal.Clima;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static com.sesientereal.client.Fotos.check;
import static com.sesientereal.client.Fotos.cmd;
import static com.sesientereal.client.Fotos.foto;
import static com.sesientereal.client.Fotos.fotoSinHud;
import static com.sesientereal.client.Fotos.paso;
import static com.sesientereal.client.Fotos.srv;

/** Los pasos de la prueba con fotos (mundo plano: el piso está en y = -61). */
final class AutoTest {
    private AutoTest() {
    }

    private static final int Y = -60;
    private static float antes;

    private static void camara(CameraType t) {
        Minecraft.getInstance().options.setCameraType(t);
    }

    /** Número del "amigo" de la foto del aliento (negativo: el servidor nunca da esos números). */
    private static final int AMIGO = -4242;

    /**
     * Un amigo (otro jugador, que solo existe en este juego, para la foto): parado en la nieve mirando hacia {@code yaw}. Así se ve
     * desde un lado cómo le sale el aliento, como se vería con amigos de verdad.
     */
    private static void amigo(double x, double y, double z, float yaw) {
        Minecraft mc = Minecraft.getInstance();
        RemotePlayer a = new RemotePlayer(mc.level, new GameProfile(
                UUID.nameUUIDFromBytes("se_siente_real_amigo".getBytes(StandardCharsets.UTF_8)), "Amigo"));
        a.setId(AMIGO);
        a.moveTo(x, y, z, yaw, 0F);
        a.setYHeadRot(yaw);
        a.yHeadRotO = yaw;
        a.yBodyRot = yaw;
        a.yBodyRotO = yaw;
        //#if MC >= 26.1
        //$$ mc.level.addEntity(a);
        //#else
        mc.level.addPlayer(AMIGO, a);
        //#endif
    }

    private static void sinAmigo() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(AMIGO) != null) {
            mc.level.removeEntity(AMIGO, Entity.RemovalReason.DISCARDED);
        }
    }

    static void pasos() {
        Minecraft mc = Minecraft.getInstance();
        paso("preparar", 2500, () -> {
            Fotos.reglas();
            cmd("gamerule doDaylightCycle false");
            cmd("gamerule doMobSpawning false");
            cmd("gamerule doWeatherCycle false");
            cmd("weather clear");
            cmd("time set 5000");
            cmd("gamemode survival @p");
            cmd("effect give @p minecraft:resistance 900 4 true");
            cmd("clear @p");
            cmd("kill @e[type=!player]");
            cmd("fill -14 " + Y + " -14 14 " + (Y + 8) + " 14 air");
            cmd("fill 0 " + Y + " 0 2 " + (Y + 39) + " 2 stone");
            cmd("tp @p 1.5 " + (Y + 40) + " 1.5 0 20"); // (menos de 22 grados: sin vértigo)
        });
        // vértigo: arriba de una columna de 40 bloques
        foto("01_arriba_sin_vertigo", 2200, () -> {
        });
        paso("orilla", 300, () -> cmd("tp @p 1.5 " + (Y + 40) + " 2.72 0 72"));
        foto("02_vertigo", 3200, () -> {
        });
        paso("revisar vertigo", 200, () -> check(Vertigo.nivel() > 0.5F, "vértigo al asomarse (" + String.format("%.2f", Vertigo.nivel()) + ")"));
        foto("03_vertigo_lado", 1200, () -> mc.player.setYRot(25F));
        // nieve: bioma nevado y a nevar
        paso("nevada", 2500, () -> {
            cmd("tp @p 0.5 " + Y + " 6.5 180 5");
            cmd("fill 0 " + Y + " 0 2 " + (Y + 39) + " 2 air");
            // (la prueba del servidor dejó sus cuevas de piedra aquí cerca: salían de fondo en las fotos de la nieve)
            cmd("fill 4 " + Y + " 4 40 " + (Y + 11) + " 30 air");
            // fillbiome redondea la zona a cuadros de 4 y acepta 32768 bloques como máximo (si se pasa, no hace nada y no avisa):
            // poca altura (de -64 a -56) y mucho alrededor (56 x 56), para que en toda la foto nieve y no se vea la lluvia de afuera
            cmd("fillbiome -28 " + (Y - 2) + " -28 27 " + (Y + 2) + " 27 minecraft:snowy_plains");
            cmd("fill -14 " + Y + " -14 14 " + Y + " 14 snow");
            cmd("weather rain");
        });
        paso("quieto", 6500, () -> {
        });
        paso("revisar nieve", 200, () -> {
            float n = Nieve.de(mc.player.getUUID());
            check(n > 0.08F, "la nieve se juntó estando quieto (" + String.format("%.2f", n) + ")");
        });
        fotoSinHud("04_nieve_poca", 1200, () -> {
            camara(CameraType.THIRD_PERSON_FRONT);
            Nieve.poner(mc.player.getUUID(), 0.45F);
        });
        fotoSinHud("05_nieve_media", 900, () -> Nieve.poner(mc.player.getUUID(), 0.7F));
        fotoSinHud("06_nieve_mucha", 900, () -> Nieve.poner(mc.player.getUUID(), 1.0F));
        fotoSinHud("07_nieve_atras", 900, () -> {
            camara(CameraType.THIRD_PERSON_BACK);
            Nieve.poner(mc.player.getUUID(), 1.0F);
        });
        // primera persona: la escarcha en las orillas y tu vaho abajo (sin cuadros encima de la vista)
        paso("escarcha", 900, () -> {
            camara(CameraType.FIRST_PERSON);
            Nieve.poner(mc.player.getUUID(), 1.0F);
        });
        paso("soplar", 500, Aliento::soplar);
        foto("08_escarcha", 0, () -> {
        });
        paso("caminar", 200, () -> {
            antes = Nieve.de(mc.player.getUUID());
            camara(CameraType.THIRD_PERSON_FRONT);
            mc.options.keyUp.setDown(true);
        });
        fotoSinHud("09_sacudir", 500, () -> {
        });
        paso("parar", 500, () -> mc.options.keyUp.setDown(false));
        paso("revisar sacudir", 200, () -> check(Nieve.de(mc.player.getUUID()) < antes, "al caminar se sacudió la nieve"));
        // el aliento en el frío: el de un amigo, visto de lado (el tuyo, en primera persona, es el vaho de abajo de la foto 08)
        paso("amigo", 600, () -> {
            camara(CameraType.FIRST_PERSON);
            Nieve.poner(mc.player.getUUID(), 0F);
            amigo(0.5, Y + 0.125, 1.0, -90F);
            Aliento.siempre = true;
            cmd("tp @p 2.0 " + Y + " 3.8 152 3");
        });
        fotoSinHud("10_aliento", 1200, () -> {
        });
        // bajo techo no se ve el aliento: el amigo dentro de una casita abierta al frente (afuera sigue nevando)
        paso("casita", 1500, () -> {
            sinAmigo();
            cmd("fill -1 " + Y + " -1 2 " + (Y + 3) + " 2 spruce_planks hollow");
            cmd("fill 0 " + (Y + 1) + " 2 1 " + (Y + 2) + " 2 air");
            cmd("setblock 1 " + (Y + 1) + " 0 lantern");
            amigo(0.5, Y + 1, 0.7, 0F);
            cmd("tp @p 1.6 " + Y + " 5.2 166.5 -10.5");
        });
        fotoSinHud("11_en_casa_sin_aliento", 300, () -> {
        });
        paso("revisar casa", 200, () -> {
            var a = mc.level.getEntity(AMIGO);
            check(a != null && Clima.bajoTecho(mc.level, BlockPos.containing(a.getEyePosition())), "dentro de la casita hay techo (sin aliento)");
        });
        paso("sin aliento", 300, () -> {
            Aliento.siempre = false;
            sinAmigo();
            cmd("weather clear");
        });
        Fotos.fin();
    }
}
