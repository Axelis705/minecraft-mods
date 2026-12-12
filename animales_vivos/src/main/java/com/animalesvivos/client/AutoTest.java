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
import static com.animalesvivos.client.Fotos.fotoSinHud;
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

    /** Gira la cámara (sin moverla) hacia una entidad. */
    private static void mirarHacia(net.minecraft.world.entity.Entity e) {
        mirarHacia(e, e.getBbHeight() * 0.6);
    }

    /** Gira la cámara hacia un punto a {@code alto} bloques sobre los pies de la entidad. */
    private static void mirarHacia(net.minecraft.world.entity.Entity e, double alto) {
        Minecraft mc = Minecraft.getInstance();
        net.minecraft.world.phys.Vec3 d = new net.minecraft.world.phys.Vec3(e.getX(), e.getY() + alto, e.getZ())
                .subtract(mc.player.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.setYHeadRot(yaw);
    }

    /** Se pone frente a la cara de la primera mascota de ese tipo (a bloque y medio), mirándola. */
    private static void cerca(net.minecraft.world.entity.EntityType<?> tipo) {
        Minecraft mc = Minecraft.getInstance();
        for (var e : mc.level.getEntitiesOfClass(TamableAnimal.class, mc.player.getBoundingBox().inflate(10), m -> m.getType() == tipo)) {
            float yaw = e.getYHeadRot();
            double dx = -Math.sin(Math.toRadians(yaw)), dz = Math.cos(Math.toRadians(yaw));
            double x = e.getX() + dx * 1.35, z = e.getZ() + dz * 1.35;
            cmd(String.format(java.util.Locale.ROOT, "tp @p %.2f %d %.2f", x, Y, z));
            mc.player.setPos(x, Y, z);
            mirarHacia(e, e.getBbHeight() * 0.75);
            return;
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
        // mirando atrás, un poco de lado: la fila de pollitos detrás de ti
        fotoSinHud("01_pollitos_fila", 1200, () -> {
            mc.player.setYRot(28F);
            mc.player.setXRot(30F);
        });
        paso("revisar pollitos", 300, () -> srv((l, p) -> {
            var cerca = l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(5), m -> m.getType() == Tipos.CHICKEN && m.isBaby());
            check(cerca.size() >= 3, "los pollitos siguieron al jugador (" + cerca.size() + " cerca)");
        }));
        // otro tramo caminando agachado (despacio: así los pollitos no se quedan atrás), con la cámara de frente y alta (el jugador
        // mira hacia arriba, a ella): se le ve venir y detrás de él, la fila de pollitos
        paso("caminar 2", 2600, () -> {
            mc.player.setYRot(180F);
            mc.player.setXRot(-45F);
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            mc.options.keyShift.setDown(true);
            mc.options.keyUp.setDown(true);
        });
        fotoSinHud("02_pollitos_siguen", 0, () -> {
        });
        paso("parar 2", 900, () -> {
            mc.options.keyUp.setDown(false);
            mc.options.keyShift.setDown(false);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        });
        // otro tramito: al caminar se vuelven a formar en fila detrás
        paso("caminar 3", 900, () -> {
            mc.player.setYRot(180F);
            mc.options.keyUp.setDown(true);
        });
        paso("parar 3", 500, () -> mc.options.keyUp.setDown(false));
        fotoSinHud("03_pollitos_detras", 500, () -> {
            mc.player.setYRot(20F);
            mc.player.setXRot(35F);
        });
        // la gallina enojada por el huevo
        paso("gallina", 1200, () -> {
            // (quitados sin /kill: al morir dejan nubecitas blancas que salían de fondo en la foto)
            srv((l, p) -> l.getEntitiesOfClass(Mob.class, new AABB(-30, Y - 2, -30, 30, Y + 8, 30), m -> m.getType() == Tipos.CHICKEN)
                    .forEach(net.minecraft.world.entity.Entity::discard));
            cmd("tp @p 8.5 " + Y + " 0.5 90 15");
            srv((l, p) -> picotazos = Gallinas.picotazosTotal);
        });
        // (la gallina aparece junto con el huevo: si no, se va paseando y queda lejos para enojarse)
        paso("huevo", 100, () -> {
            cmd("summon chicken 3.5 " + Y + " 0.5");
            cmd("summon item 8.5 " + (Y + 0.5) + " 0.5 {Item:{id:\"minecraft:egg\",Count:1b,count:1}}");
        });
        // cuando viene hacia ti, enojada (con su nubecita encima) y en tu mano el huevo que recogiste; la foto, antes del primer picotazo
        // (corre rápido: en lo que se toma la foto se acerca más de un bloque)
        hasta("gallina viene", 9000, () -> !mc.level.getEntitiesOfClass(Mob.class, mc.player.getBoundingBox().inflate(6),
                m -> m.getType() == Tipos.CHICKEN && !m.isBaby() && m.distanceTo(mc.player) <= 3.6F).isEmpty());
        foto("04_gallina_enojada", 0, () -> {
            for (Mob g : mc.level.getEntitiesOfClass(Mob.class, mc.player.getBoundingBox().inflate(5), m -> m.getType() == Tipos.CHICKEN)) {
                mirarHacia(g, 0.5); // (sigue acercándose mientras se toma: así queda en medio, con su nubecita arriba)
            }
        });
        paso("revisar gallina", 1500, () -> srv((l, p) -> check(Gallinas.picotazosTotal > picotazos,
                "la gallina picó al que recogió el huevo (" + (Gallinas.picotazosTotal - picotazos) + ")")));
        // la oveja mojada y su sacudida
        paso("oveja", 1500, () -> {
            cmd("kill @e[type=chicken]");
            cmd("fill -9 " + (Y - 1) + " -3 -7 " + (Y - 1) + " -1 stone");
            cmd("fill -9 " + Y + " -3 -7 " + Y + " -1 water");
            cmd("summon sheep -8 " + Y + " -2 {NoAI:1b,Color:0b}");
            cmd("clear @p");
            cmd("tp @p -6.5 " + Y + " -0.4 135 26");
            srv((l, p) -> sacudidas = Ovejas.sacudidas);
        });
        fotoSinHud("05_oveja_mojada", 1500, () -> {
        });
        paso("secar", 300, () -> cmd("fill -9 " + Y + " -3 -7 " + Y + " -1 air"));
        // espera a que se sacuda (dos segundos de juego después de salir del agua; el servidor de la prueba puede ir más lento)
        hasta("sacudida", 9000, () -> Ovejas.sacudidas > sacudidas);
        fotoSinHud("06_oveja_sacude", 60, () -> {
        });
        paso("revisar oveja", 300, () -> srv((l, p) -> check(Ovejas.sacudidas > sacudidas, "la oveja se sacudió al salir del agua")));
        // casi todos escurren al salir del agua: una vaca, un cerdo y un aldeano recién salidos de un charco
        paso("charco", 2200, () -> {
            cmd("kill @e[type=sheep]");
            cmd("fill -9 " + (Y - 1) + " 3 -5 " + (Y - 1) + " 5 stone");
            cmd("fill -9 " + Y + " 3 -5 " + Y + " 5 water");
            cmd("summon cow -8 " + Y + " 4 {NoAI:1b,Rotation:[-60f,0f]}");
            cmd("summon pig -6.2 " + Y + " 4.6 {NoAI:1b,Rotation:[-120f,0f]}");
            cmd("summon villager -7 " + Y + " 3.2 {NoAI:1b,Rotation:[180f,0f]}");
            cmd("tp @p -3.2 " + Y + " 8.2 145 14");
        });
        paso("salir del charco", 1300, () -> cmd("fill -9 " + Y + " 3 -5 " + Y + " 5 air"));
        fotoSinHud("07_todos_escurren", 300, () -> {
        });
        paso("revisar goteo", 300, () -> {
            var mojados = mc.level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(-11, Y - 1, 1, -3, Y + 3, 7),
                    e -> e != mc.player && Goteo.mojado(e));
            check(mojados.size() >= 3, "la vaca, el cerdo y el aldeano escurren al salir del agua (" + mojados.size() + ")");
            cmd("kill @e[type=cow]");
            cmd("kill @e[type=pig]");
            cmd("kill @e[type=villager]");
        });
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
        // en cuanto te ven empiezan a saludar (tres saltitos con corazones): una foto de lejos y otra de cerca, mirándote
        hasta("saludo", 5000, () -> Bienvenida.saludos >= saludos + 3);
        fotoSinHud("08_bienvenida", 150, () -> {
        });
        // de cerca: sonríen mientras te saludan (la boca se dibuja encima del hocico, como el collar)
        paso("sonrisas", 50, () -> {
            int n = 0;
            for (var e : mc.level.getEntitiesOfClass(TamableAnimal.class, mc.player.getBoundingBox().inflate(8))) {
                n += Sonrisas.sonrie(e.getId()) ? 1 : 0;
            }
            check(n >= 3, "las mascotas sonríen al saludar (" + n + ")");
        });
        fotoSinHud("09_sonrisa_perro", 350, () -> cerca(Tipos.WOLF));
        fotoSinHud("10_sonrisa_gato", 350, () -> cerca(Tipos.CAT));
        paso("revisar bienvenida", 1500, () -> srv((l, p) -> {
            check(Bienvenida.saludos - saludos >= 3, "las mascotas dieron la bienvenida (" + (Bienvenida.saludos - saludos) + ")");
            var sentadas = l.getEntitiesOfClass(TamableAnimal.class, new AABB(-6, Y - 1, -9, 6, Y + 3, -1), TamableAnimal::isInSittingPose);
            check(sentadas.size() == 3, "siguen sentadas después de saludar (" + sentadas.size() + ")");
        }));
        Fotos.fin();
    }
}
