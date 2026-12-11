package com.animalesvivos.client;

import com.animalesvivos.Bienvenida;
import com.animalesvivos.Gallinas;
import com.animalesvivos.Ovejas;
import com.animalesvivos.plat.Plat;
import com.animalesvivos.plat.Tipos;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.AABB;

import static com.animalesvivos.client.Fotos.check;
import static com.animalesvivos.client.Fotos.cmd;
import static com.animalesvivos.client.Fotos.foto;
import static com.animalesvivos.client.Fotos.hasta;
import static com.animalesvivos.client.Fotos.paso;
import static com.animalesvivos.client.Fotos.srv;

/** Los pasos de la prueba con fotos (mundo plano: el piso está en y = -61). */
final class AutoTest {
    private AutoTest() {
    }

    private static final int Y = -60;
    private static int picotazos, sacudidas, saludos;
    private static final java.util.List<java.util.UUID> MASCOTAS = new java.util.ArrayList<>();

    static void pasos() {
        Minecraft mc = Minecraft.getInstance();
        paso("preparar", 2500, () -> {
            cmd("gamerule doDaylightCycle false");
            cmd("gamerule doMobSpawning false");
            cmd("gamerule doWeatherCycle false");
            cmd("weather clear");
            cmd("time set 3000");
            cmd("gamemode survival @p");
            cmd("clear @p");
            cmd("effect give @p minecraft:resistance 600 4 true");
            cmd("kill @e[type=!player]");
            cmd("fill -20 " + Y + " -20 20 " + (Y + 6) + " 20 air");
            cmd("tp @p 0.5 " + Y + " 8.5 180 10");
        });
        // pollitos recién salidos: adoptan al jugador y lo siguen en fila
        paso("pollitos", 1200, () -> {
            for (int i = 0; i < 4; i++) {
                cmd("summon chicken " + (0.5 + i * 0.6) + " " + Y + " 10.5 {Age:-24000}");
            }
        });
        paso("caminar", 2600, () -> mc.options.keyUp.setDown(true));
        paso("parar", 1500, () -> mc.options.keyUp.setDown(false));
        foto("01_pollitos_fila", 1200, () -> {
            mc.player.setYRot(0F);
            mc.player.setXRot(28F);
        });
        paso("revisar pollitos", 300, () -> srv((l, p) -> {
            var cerca = l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(5), m -> m.getType() == Tipos.CHICKEN && m.isBaby());
            check(cerca.size() >= 3, "los pollitos siguieron al jugador (" + cerca.size() + " cerca)");
        }));
        // caminando, con la cámara de frente (tercera persona): se ve al jugador con la fila de pollitos detrás
        // de espaldas a los pollitos, con la cámara de frente y desde arriba: se ve al jugador con su fila de pollitos detrás
        foto("02_pollitos_lado", 1300, () -> {
            mc.player.setYRot(180F);
            mc.player.setXRot(-28F);
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
        });
        paso("camara normal", 300, () -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        paso("caminar 2", 900, () -> mc.options.keyUp.setDown(true));
        paso("parar 2", 900, () -> mc.options.keyUp.setDown(false));
        foto("03_pollitos_detras", 700, () -> {
            mc.player.setYRot(20F);
            mc.player.setXRot(35F);
        });
        // la gallina enojada por el huevo
        paso("gallina", 1200, () -> {
            cmd("kill @e[type=chicken]");
            cmd("tp @p 8.5 " + Y + " 0.5 90 15");
            cmd("summon chicken 5.5 " + Y + " 0.5");
            srv((l, p) -> picotazos = Gallinas.picotazosTotal);
        });
        paso("huevo", 2500, () -> cmd("summon item 8.5 " + (Y + 0.5) + " 0.5 {Item:{id:\"minecraft:egg\",Count:1b,count:1}}"));
        foto("04_gallina_enojada", 200, () -> {
        });
        paso("revisar gallina", 1500, () -> srv((l, p) -> check(Gallinas.picotazosTotal > picotazos,
                "la gallina picó al que recogió el huevo (" + (Gallinas.picotazosTotal - picotazos) + ")")));
        // la oveja mojada y su sacudida
        paso("oveja", 1500, () -> {
            cmd("kill @e[type=chicken]");
            cmd("fill -9 " + (Y - 1) + " -3 -7 " + (Y - 1) + " -1 stone");
            cmd("fill -9 " + Y + " -3 -7 " + Y + " -1 water");
            cmd("summon sheep -8 " + Y + " -2 {NoAI:1b,Color:0b}");
            cmd("tp @p -5.0 " + (Y + 1) + " 1.0 135 20");
            srv((l, p) -> sacudidas = Ovejas.sacudidas);
        });
        foto("05_oveja_mojada", 1500, () -> {
        });
        paso("secar", 300, () -> cmd("fill -9 " + Y + " -3 -7 " + Y + " -1 air"));
        // espera a que se sacuda (dos segundos de juego después de salir del agua; el servidor de la prueba puede ir más lento)
        hasta("sacudida", 9000, () -> Ovejas.sacudidas > sacudidas);
        foto("06_oveja_sacude", 120, () -> {
        });
        paso("revisar oveja", 300, () -> srv((l, p) -> check(Ovejas.sacudidas > sacudidas, "la oveja se sacudió al salir del agua")));
        // bienvenida de las mascotas sentadas
        paso("mascotas", 1200, () -> {
            cmd("kill @e[type=sheep]");
            cmd("tp @p 0.5 " + Y + " -8.5 0 15");
            srv((l, p) -> {
                MASCOTAS.clear();
                for (int i = 0; i < 3; i++) {
                    net.minecraft.world.entity.EntityType<?> tipo = i == 1 ? Tipos.CAT : Tipos.WOLF;
                    var t = (TamableAnimal) Plat.create(tipo, l);
                    t.moveTo(-1.5 + i * 1.6, Y, -5.0, 180, 0);
                    l.addFreshEntity(t);
                    t.tame(p);
                    t.setOrderedToSit(true);
                    t.setInSittingPose(true);
                    MASCOTAS.add(t.getUUID());
                }
            });
        });
        paso("irse", 2500, () -> cmd("tp @p 0.5 " + Y + " -40.5 0 15"));
        paso("volver", 600, () -> {
            srv((l, p) -> {
                MASCOTAS.forEach(Bienvenida::olvidar);
                saludos = Bienvenida.saludos;
            });
            cmd("tp @p 0.5 " + Y + " -0.5 180 18");
        });
        foto("07_bienvenida", 800, () -> {
        });
        foto("08_bienvenida_2", 300, () -> {
        });
        paso("revisar bienvenida", 1500, () -> srv((l, p) -> {
            check(Bienvenida.saludos - saludos >= 3, "las mascotas dieron la bienvenida (" + (Bienvenida.saludos - saludos) + ")");
            var sentadas = l.getEntitiesOfClass(TamableAnimal.class, new AABB(-6, Y - 1, -9, 6, Y + 3, -1), TamableAnimal::isInSittingPose);
            check(sentadas.size() == 3, "siguen sentadas después de saludar (" + sentadas.size() + ")");
        }));
        Fotos.fin();
    }
}
