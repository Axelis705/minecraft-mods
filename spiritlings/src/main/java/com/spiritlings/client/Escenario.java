package com.spiritlings.client;

import com.axeliscore.data.client.ClientData;
import com.axeliscore.plat.Nbt;
import com.axeliscore.plat.client.Screens;
import com.axeliscore.test.ClientTest;
import com.spiritlings.Spiritlings;
import com.spiritlings.bloque.MacetaBlock;
import com.spiritlings.espiritu.Elemento;
import com.spiritlings.espiritu.Espiritin;
import com.spiritlings.espiritu.Espiritus;
import com.spiritlings.espiritu.Trucos;
import com.spiritlings.espiritu.Habilidades;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

/**
 * La prueba con fotos del juego de verdad ({@code cliente-core.yml} con {@code mod=spiritlings} y {@code escenario=spiritlings}):
 * la galería de los diez, nacer de la semilla en cada lugar, el compañero al hombro, los cinco trucos, la evolución, la ventana
 * y el HUD.
 */
final class Escenario {
    private Escenario() {
    }

    private static CompoundTag datos() {
        return ClientData.player(Spiritlings.MODID);
    }

    /** Qué está haciendo mi espiritín (se mira en el servidor del propio juego); -1 si no está afuera. */
    /** ¿El espiritín me está esperando? */
    private static boolean espera() {
        var servidor = Minecraft.getInstance().getSingleplayerServer();
        Espiritin e = servidor == null || servidor.getPlayerList().getPlayers().isEmpty() ? null : Espiritus.afuera(servidor.getPlayerList().getPlayers().get(0));
        return e != null && e.esperando();
    }

    /** ¿El espiritín está delante de mí, a la vista (en el servidor)? */
    private static boolean delante() {
        var servidor = Minecraft.getInstance().getSingleplayerServer();
        if (servidor == null || servidor.getPlayerList().getPlayers().isEmpty()) {
            return false;
        }
        var p = servidor.getPlayerList().getPlayers().get(0);
        Espiritin e = Espiritus.afuera(p);
        if (e == null) {
            return false;
        }
        net.minecraft.world.phys.Vec3 hacia = e.position().subtract(p.getEyePosition());
        return hacia.lengthSqr() < 45 && hacia.normalize().dot(p.getLookAngle()) > 0.55;
    }

    private static final boolean[] menuBien = {false};

    /** Usa lo que tengo en la mano, como con el botón derecho del ratón (sin apuntar a un bloque). */
    private static void usar() {
        Minecraft mc = Minecraft.getInstance();
        mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    /** ¿La cama de ese lugar es de ese espiritín (guardado con el jugador y con su color)? */
    private static boolean camaDe(String id, int x, int y, int z) {
        var t = datos();
        var st = yo().level().getBlockState(new net.minecraft.core.BlockPos(x, y, z));
        return Nbt.i(t, id + ".cama.x") == x && Nbt.i(t, id + ".cama.z") == z && st.getBlock() instanceof com.spiritlings.bloque.CamaBlock
                && st.getValue(com.spiritlings.bloque.CamaBlock.ELEMENTO) == Espiritus.elementoDe(id).ordinal() + 1;
    }

    /** Los que descansan: de día, cerca de su cama y en el suelo; de noche (los chicos), sobre su cama. Vacío si todo bien. */
    private static String cercaDeSuCama(boolean noche) {
        String mal = "";
        for (String id : Espiritus.lista(datos())) {
            Espiritin d = Espiritus.descansando(yo(), id);
            if (d == null) {
                continue;
            }
            var c = d.hogar();
            double r = Math.sqrt(Math.pow(d.getX() - c.getX() - 0.5, 2) + Math.pow(d.getZ() - c.getZ() - 0.5, 2));
            boolean bien = noche && d.forma() < 2 ? r < 0.4 && d.getY() > c.getY() + 0.1 && d.getY() < c.getY() + 0.5
                    : r < 4.0 && Math.abs(d.getY() - c.getY()) < 0.3;
            if (!bien) {
                mal += String.format(" [%s r=%.2f y=%.2f]", id, r, d.getY() - c.getY());
            }
        }
        return mal;
    }

    private static boolean nidoEntero() {
        var l = yo().level();
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                var st = l.getBlockState(new net.minecraft.core.BlockPos(-4 + dx, -60, -8 + dz));
                if (!(st.getBlock() instanceof com.spiritlings.bloque.NidoBlock) || st.getValue(com.spiritlings.bloque.NidoBlock.PARTE) != (dx + 1) + (dz + 1) * 3) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean nidoAlgo() {
        var l = yo().level();
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (l.getBlockState(new net.minecraft.core.BlockPos(-4 + dx, -60, -8 + dz)).getBlock() instanceof com.spiritlings.bloque.NidoBlock) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Los que descansan en el nido: ¿andan a su alrededor (fuera de la cama) y pisando el suelo? */
    private static String pisanAlrededor() {
        String mal = "";
        int n = 0;
        for (Elemento e : Elemento.values()) {
            Espiritin d = Espiritus.descansando(yo(), e);
            if (d == null) {
                continue;
            }
            n++;
            double r = Math.sqrt(Math.pow(d.getX() + 3.5, 2) + Math.pow(d.getZ() + 7.5, 2));
            if (!(r > 1.9 && r < 5.2 && Math.abs(d.getY() + 60) < 0.25)) {
                mal += String.format(" [%s r=%.2f y=%.2f]", e.id, r, d.getY());
            }
        }
        return n == 0 ? " [nadie]" : mal;
    }

    /** De noche: los chiquitos, en el cojín (en medio del nido, un poquito arriba del suelo). */
    private static String duermenEnElNido() {
        String mal = "";
        int n = 0;
        for (Elemento e : Elemento.values()) {
            Espiritin d = Espiritus.descansando(yo(), e);
            if (d == null || d.forma() == 2) {
                continue;
            }
            n++;
            double r = Math.sqrt(Math.pow(d.getX() + 3.5, 2) + Math.pow(d.getZ() + 7.5, 2));
            if (!(r < 1.1 && d.getY() > -60 + 0.2 && d.getY() < -60 + 0.45)) {
                mal += String.format(" [%s r=%.2f y=%.2f]", e.id, r, d.getY());
            }
        }
        return n == 0 ? " [nadie]" : mal;
    }

    private static net.minecraft.server.level.ServerPlayer yo() {
        var servidor = Minecraft.getInstance().getSingleplayerServer();
        return servidor == null || servidor.getPlayerList().getPlayers().isEmpty() ? null : servidor.getPlayerList().getPlayers().get(0);
    }

    /** Miro a mi compañero (a la mitad de su cuerpo). */
    private static void mirarAlCompa() {
        var p = Minecraft.getInstance().player;
        Espiritin e = Espiritus.afuera(yo());
        if (p == null || e == null) {
            return;
        }
        net.minecraft.world.phys.Vec3 d = e.position().add(0, e.getBbHeight() * 0.7, 0).subtract(p.getEyePosition());
        float giro = (float) (Math.atan2(d.z, d.x) * 180 / Math.PI) - 90F;
        float cabeceo = (float) -(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180 / Math.PI);
        mirar(giro, cabeceo);
    }

    /** Hacia dónde miro (giro y cabeceo, en grados). */
    private static void mirar(float giro, float cabeceo) {
        var p = Minecraft.getInstance().player;
        if (p != null) {
            p.setYRot(giro);
            p.setXRot(cabeceo);
            p.yRotO = giro;
            p.xRotO = cabeceo;
        }
    }

    /** ¿Voy montado en mi espiritín (visto en el servidor)? */
    private static boolean montado() {
        var servidor = Minecraft.getInstance().getSingleplayerServer();
        if (servidor == null || servidor.getPlayerList().getPlayers().isEmpty()) {
            return false;
        }
        var p = servidor.getPlayerList().getPlayers().get(0);
        return p.getVehicle() instanceof Espiritin;
    }

    private static int estado() {
        var servidor = Minecraft.getInstance().getSingleplayerServer();
        if (servidor == null || servidor.getPlayerList().getPlayers().isEmpty()) {
            return -1;
        }
        Espiritin e = Espiritus.afuera(servidor.getPlayerList().getPlayers().get(0));
        return e == null ? -1 : e.estado();
    }

    private static int enElFarol() {
        var servidor = Minecraft.getInstance().getSingleplayerServer();
        return servidor == null || servidor.getPlayerList().getPlayers().isEmpty() ? -1 : Espiritus.enElFarol(servidor.getPlayerList().getPlayers().get(0));
    }

    private static boolean llevaAlgo() {
        var servidor = Minecraft.getInstance().getSingleplayerServer();
        if (servidor == null || servidor.getPlayerList().getPlayers().isEmpty()) {
            return false;
        }
        Espiritin e = Espiritus.afuera(servidor.getPlayerList().getPlayers().get(0));
        return e != null && !e.getMainHandItem().isEmpty();
    }

    /** Un clic derecho DE VERDAD (como el del ratón) sobre esa cara de un bloque, con lo que tenga en la mano. */
    private static void clicEn(int x, int y, int z) {
        Minecraft mc = Minecraft.getInstance();
        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(x, y, z);
        mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(
                net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0, 0.5, 0), net.minecraft.core.Direction.UP, pos, false));
    }

    /** Un clic derecho DE VERDAD sobre mi compañero (o, si {@code delFarol}, sobre el más cercano de los que descansan en el farol). */
    private static boolean clicA(boolean delFarol) {
        Minecraft mc = Minecraft.getInstance();
        var servidor = mc.getSingleplayerServer();
        if (servidor == null || servidor.getPlayerList().getPlayers().isEmpty()) {
            return false;
        }
        var sp = servidor.getPlayerList().getPlayers().get(0);
        Espiritin cual = null;
        if (!delFarol) {
            cual = Espiritus.afuera(sp);
        } else {
            for (Elemento e : Elemento.values()) {
                Espiritin d = Espiritus.descansando(sp, e);
                if (d != null && (cual == null || d.distanceToSqr(sp) < cual.distanceToSqr(sp))) {
                    cual = d;
                }
            }
        }
        net.minecraft.world.entity.Entity aqui = cual == null ? null : mc.level.getEntity(cual.getId());
        if (aqui == null) {
            return false;
        }
        //#if MC >= 26.1
        //$$ mc.gameMode.interact(mc.player, aqui, new net.minecraft.world.phys.EntityHitResult(aqui), net.minecraft.world.InteractionHand.MAIN_HAND);
        //#else
        mc.gameMode.interact(mc.player, aqui, net.minecraft.world.InteractionHand.MAIN_HAND);
        //#endif
        return true;
    }

    /** El último golpe que recibió el jugador, visto en el servidor ("nada" si ninguno). */
    private static String ultimoGolpe() {
        var servidor = Minecraft.getInstance().getSingleplayerServer();
        if (servidor == null || servidor.getPlayerList().getPlayers().isEmpty()) {
            return "nada";
        }
        var g = servidor.getPlayerList().getPlayers().get(0).getLastDamageSource();
        return g == null ? "nada" : g.type().msgId();
    }

    /** La maceta que hay en (x, -60, z), vista en el servidor (null si ahí no hay una). */
    private static net.minecraft.world.level.block.state.BlockState maceta(int x, int z) {
        var servidor = Minecraft.getInstance().getSingleplayerServer();
        if (servidor == null || servidor.getPlayerList().getPlayers().isEmpty()) {
            return null;
        }
        var st = servidor.getPlayerList().getPlayers().get(0).level().getBlockState(new net.minecraft.core.BlockPos(x, -60, z));
        return st.getBlock() instanceof MacetaBlock ? st : null;
    }

    private static int etapa(int x, int z) {
        var st = maceta(x, z);
        return st == null ? -1 : st.getValue(MacetaBlock.ETAPA);
    }

    private static boolean sed(int x, int z) {
        var st = maceta(x, z);
        return st != null && st.getValue(MacetaBlock.SED);
    }

    private static String elemento(int x, int z) {
        var st = maceta(x, z);
        Elemento e = st == null ? null : MacetaBlock.elemento(st);
        return e == null ? "nada" : e.id;
    }

    private static boolean estorba() {
        var servidor = Minecraft.getInstance().getSingleplayerServer();
        if (servidor == null || servidor.getPlayerList().getPlayers().isEmpty()) {
            return true;
        }
        Espiritin e = Espiritus.afuera(servidor.getPlayerList().getPlayers().get(0));
        return e == null || e.blocksBuilding;
    }

    private static void camara(CameraType c) {
        Minecraft.getInstance().options.setCameraType(c);
    }

    static void registrar() {
        ClientTest.scenario(Spiritlings.MODID, t -> {
            int[] antes = new int[8];
            String[] era = {""};
            t.add("preparar", 2500, () -> {
                t.cmd("gamemode creative @a");
                t.cmd("time set 6000");
                t.cmd("weather clear");
                t.cmd("gamerule doMobSpawning false");
                t.cmd("kill @e[type=!player]");
                t.cmd("spiritlings limpiar");
                t.cmd(Spiritlings.MODID);
                t.hud(false);
            });
            // ---------------------------------------------------------------- la galería: los diez
            t.add("galeria", 2500, () -> {
                t.cmd("execute positioned 0.5 -60 0.5 run spiritlings galeria");
                t.lookFrom(0.5, -60, -1.8, 0.5, -57.9, 5.0);
            });
            t.photo("10_galeria_dia", 1200, () -> {
            });
            t.add("noche", 1500, () -> t.cmd("time set 18000"));
            t.photo("11_galeria_noche", 1500, () -> {
            });
            t.photo("12_galeria_cerca", 1500, () -> t.lookFrom(-1.4, -60, 1.6, -1.4, -58.0, 5.2));
            t.add("de dia", 800, () -> t.cmd("time set 6000"));
            for (String el : new String[] {"fuego", "agua", "tierra", "aire", "luz", "sombra"}) {
                // las tres edades de cada uno, de cerca
                t.photo("13_edades_" + el, 1400, () -> {
                    t.cmd("execute positioned 0.5 -60 0.5 run spiritlings galeria edades " + el);
                    t.lookFrom(0.6, -60, 0.2, 0.5, -58.75, 4.2);
                });
            }
            t.add("quitar galeria", 1000, () -> {
                t.cmd("execute positioned 0.5 -60 0.5 run spiritlings galeria quitar");
                t.cmd("time set 6000");
            });
            // ---------------------------------------------------------------- la semilla: el lugar decide quién nace
            // ---------------------------------------------------------------- la maceta: se planta, se riega tres veces y nace
            // (todo con clics de verdad, como lo haría el jugador)
            int[] mac = new int[4];
            t.add("maceta en la mano", 900, () -> {
                t.cmd("setblock 18 -60 6 minecraft:stone");
                t.cmd("item replace entity @a weapon.mainhand with spiritlings:maceta");
                t.lookFrom(6.5, -60, 3.4, 6.5, -59.6, 6.5);
                antes[0] = Espiritus.nacidos;
                mac[0] = MacetaBlock.plantadas;
                mac[1] = MacetaBlock.riegos;
                mac[2] = MacetaBlock.crecidas;
            });
            t.add("poner la maceta (clic de verdad)", 900, () -> clicEn(6, -61, 6));
            t.add("semilla en la mano", 700, () -> {
                t.check(etapa(6, 6) == 0 && maceta(6, 6) != null, "la maceta se pone con un clic y está vacía");
                t.cmd("item replace entity @a weapon.mainhand with spiritlings:semilla");
            });
            t.add("plantar (clic de verdad)", 900, () -> {
                t.cmd("spiritlings maceta forzar fuego");
                clicEn(6, -60, 6);
            });
            t.photo("14_maceta_plantada", 500, () -> {
                t.check(MacetaBlock.plantadas == mac[0] + 1 && etapa(6, 6) == 1 && sed(6, 6) && "fuego".equals(elemento(6, 6)),
                        "la semilla queda plantada, ya sabe quién será y pide que la rieguen (etapa " + etapa(6, 6) + ", " + elemento(6, 6) + ")");
                t.check(Nbt.b(datos(), "logro.maceta"), "se apunta el logro de plantar");
            });
            t.add("lava en la mano", 700, () -> t.cmd("item replace entity @a weapon.mainhand with minecraft:lava_bucket"));
            t.add("regar con lava (clic de verdad)", 900, () -> clicEn(6, -60, 6));
            t.photo("15_maceta_regada", 400, () -> t.check(MacetaBlock.riegos == mac[1] + 1 && "fuego".equals(elemento(6, 6)) && !sed(6, 6),
                    "la riego con lo que pide (lava) y deja de tener sed (" + elemento(6, 6) + ")"));
            // la primera etapa crece sola, con su tiempo de verdad (40 s); las otras dos se adelantan con el comando de prueba
            t.waitFor("la maceta crece sola con el tiempo", 90000, () -> etapa(6, 6) == 2);
            t.photo("16_maceta_capullo", 400, () -> t.check(sed(6, 6) && MacetaBlock.crecidas == mac[2] + 1, "al crecer vuelve a tener sed"));
            t.add("agua en la mano", 700, () -> t.cmd("item replace entity @a weapon.mainhand with minecraft:water_bucket"));
            t.add("regar con agua a la de fuego", 900, () -> clicEn(6, -60, 6));
            t.add("no era lo suyo", 600, () -> {
                t.check(MacetaBlock.riegos == mac[1] + 1 && sed(6, 6), "con lo que no es suyo (agua) no se riega");
                t.cmd("item replace entity @a weapon.mainhand with minecraft:magma_cream");
            });
            t.add("regar con magma (clic de verdad)", 900, () -> clicEn(6, -60, 6));
            t.add("crecer 2", 900, () -> {
                t.check(MacetaBlock.riegos == mac[1] + 2 && !sed(6, 6), "otra cosa de fuego (crema de magma) también la riega");
                t.cmd("execute positioned 6 -60 6 run spiritlings maceta crecer");
            });
            t.photo("17_maceta_grande", 400, () -> {
                t.check(etapa(6, 6) == 3 && sed(6, 6), "segunda etapa: capullo grande con sed");
                t.cmd("item replace entity @a weapon.mainhand with minecraft:coal");
            });
            t.add("regar con carbón (clic de verdad)", 900, () -> clicEn(6, -60, 6));
            t.add("crecer 3", 900, () -> t.cmd("execute positioned 6 -60 6 run spiritlings maceta crecer"));
            t.photo("18_maceta_lista", 500, () -> {
                t.check(etapa(6, 6) == 4 && !sed(6, 6), "tercera etapa: lista para nacer (etapa " + etapa(6, 6) + ")");
                t.cmd("clear @a");
            });
            // las seis macetas (cada una pidiendo lo suyo) para la foto, y de ahí nacen los otros cinco
            String[] ids = {"fuego", "agua", "tierra", "aire", "luz", "sombra"};
            t.add("las seis", 1200, () -> {
                for (int i = 1; i < ids.length; i++) {
                    t.cmd("execute positioned " + (6 + i * 2) + " -60 6 run spiritlings maceta estado " + ids[i] + " 3 1");
                }
                t.lookFrom(11.5, -60, 2.2, 11.5, -59.4, 6.5);
            });
            t.photo("19_macetas_seis", 600, () -> {
            });
            t.add("listas", 900, () -> {
                for (int i = 1; i < ids.length; i++) {
                    t.cmd("execute positioned " + (6 + i * 2) + " -60 6 run spiritlings maceta estado " + ids[i] + " 4 0");
                }
            });
            for (int i = 0; i < ids.length; i++) {
                int x = 6 + i * 2, k = i;
                t.add("ir a la de " + ids[i], 800, () -> t.lookFrom(x + 0.5, -60, 3.4, x + 0.5, -59.6, 6.5));
                t.add("nace " + ids[i] + " (clic de verdad)", 500, () -> clicEn(x, -60, 6));
                t.photo("2" + i + "_nace_" + ids[i], 1100, () -> {
                });
                t.add("nació " + ids[i], 1800, () -> {
                    t.check(Espiritus.nacidos == antes[0] + k + 1, "nace el de " + ids[k] + " al tocar su maceta lista");
                    t.check(ids[k].equals(Nbt.s(datos(), "activo")), "el recién nacido queda de compañero (" + Nbt.s(datos(), "activo") + ")");
                    t.check(etapa(x, 6) == 0, "y la maceta queda vacía para otra semilla");
                });
            }
            t.add("repetido", 900, () -> {
                t.cmd("execute positioned 6 -60 6 run spiritlings maceta estado fuego 4 0");
                t.lookFrom(6.5, -60, 3.4, 6.5, -59.6, 6.5);
            });
            t.add("repetido (clic de verdad)", 300, () -> {
                // y, al lado, otra maceta lista: mientras uno nace, la otra espera (antes el primero se perdía a medio nacer)
                t.cmd("execute positioned 8 -60 6 run spiritlings maceta estado agua 4 0");
                clicEn(6, -60, 6);
            });
            t.add("la otra maceta mientras nace", 500, () -> clicEn(8, -60, 6));
            t.add("la otra espera", 1500, () -> {
                t.check(etapa(8, 6) == 4, "mientras uno nace, la otra maceta espera (no se pierde ninguno)");
                t.cmd("execute positioned 8 -60 6 run spiritlings maceta estado agua 0 0");
            });
            t.add("semilla en la piedra", 300, () -> {
                t.check(Espiritus.nacidos == antes[0] + ids.length + 1 && "fuego2".equals(Nbt.s(datos(), "activo")),
                        "nace otro de fuego aunque ya tenga uno (" + Nbt.s(datos(), "activo") + ")");
                t.check(Espiritus.lista(datos()).size() == 7, "ahora tengo 7 espiritines, dos de fuego (" + Nbt.s(datos(), "lista") + ")");
                t.cmd("item replace entity @a weapon.mainhand with spiritlings:semilla");
                t.lookFrom(18.5, -60, 2.8, 18.5, -59.2, 6.5);
            });
            t.add("semilla en la piedra (clic de verdad)", 800, () -> clicEn(18, -60, 6));
            t.add("fuera de la maceta no nace nada", 300, () -> {
                t.check(Espiritus.nacidos == antes[0] + ids.length + 1, "la semilla fuera de una maceta no hace nacer nada");
                t.check(Nbt.b(datos(), "logro.amigo") && Nbt.b(datos(), "logro.cinco") && Nbt.b(datos(), "logro.secreto"), "se apuntan los logros de reunirlos");
                t.cmd("clear @a");
                for (int i = 0; i < ids.length; i++) {
                    t.cmd("setblock " + (6 + i * 2) + " -60 6 minecraft:air");
                }
                t.cmd("setblock 18 -60 6 minecraft:air");
            });
            // ---------------------------------------------------------------- el compañero al hombro (en primera y tercera persona)
            t.add("a mi sitio", 1500, () -> {
                t.lookFrom(0.5, -60, -6.5, 0.5, -59, 6.5);
                t.hud(true);
            });
            t.add("fuego de compañero", 0, () -> t.cmd("spiritlings dar fuego"));
            // al llegar se pone delante un momento: se ve en primera persona
            t.photo("30_companero_primera", 1400, () -> {
            });
            t.photo("31_companero_tercera", 3500, () -> camara(CameraType.THIRD_PERSON_BACK));
            t.photo("32_companero_frente", 1500, () -> camara(CameraType.THIRD_PERSON_FRONT));
            // ---------------------------------------------------------------- vida propia: cabeza, susto y baile
            // caminando NO se sube (nueve segundos avanzando a pasitos); quieto, sí
            for (int k = 0; k < 45; k++) {
                t.add("caminar " + k, 200, () -> t.cmd("execute as @a at @s run tp @s ~ ~ ~0.25"));
            }
            t.add("caminando no se sube", 300, () -> {
                t.check(estado() == Espiritin.HOMBRO, "mientras camino sigue al hombro (" + estado() + ")");
                t.lookFrom(0.5, -60, -6.5, 0.5, -59, 6.5);
            });
            t.add("quieto un momento", 2500, () -> t.check(!espera(), "si me detengo un momento, no se me pone enfrente de golpe"));
            t.waitFor("quieto un rato: se pone delante, sin prisa", 15000, () -> espera() && delante());
            t.photo("33a_te_espera", 2500, () -> {
                camara(CameraType.FIRST_PERSON);
                t.check(espera() && delante(), "quieto un rato, me espera delante (a la vista)");
            });
            t.photo("33b_te_espera_lado", 600, () -> camara(CameraType.THIRD_PERSON_FRONT));
            t.add("girar la cámara", 2500, () -> {
                camara(CameraType.FIRST_PERSON);
                t.cmd("execute as @a at @s run tp @s ~ ~ ~ ~40 ~");
            });
            t.add("girar poquito no lo mueve", 300, () -> t.check(espera(), "si giro un poco la cámara sigue esperándome"));
            t.waitFor("quieto mucho rato: se me sube a la cabeza", 50000, () -> estado() == Espiritin.CABEZA);
            t.photo("33_en_la_cabeza", 300, () -> {
                camara(CameraType.THIRD_PERSON_BACK);
                t.check(estado() == Espiritin.CABEZA, "si me quedo quieto mucho rato se me sube a la cabeza (" + estado() + ")");
            });
            t.add("creeper", 2000, () -> {
                t.cmd("summon minecraft:creeper 3.5 -60 -4.5 {NoAI:1b,PersistenceRequired:1b}");
                camara(CameraType.THIRD_PERSON_BACK);
            });
            t.photo("34_asustado", 300, () -> t.check(estado() == Espiritin.ASUSTADO, "con un creeper cerca se esconde detrás de mí (" + estado() + ")"));
            t.add("sin creeper", 3500, () -> {
                t.cmd("kill @e[type=minecraft:creeper]");
                t.cmd("setblock 2 -60 -5 minecraft:jukebox[has_record=true]");
                camara(CameraType.THIRD_PERSON_FRONT);
            });
            t.photo("35_baila", 300, () -> t.check(estado() == Espiritin.BAILA, "con música baila (" + estado() + ")"));
            t.add("sin música", 2500, () -> {
                t.cmd("setblock 2 -60 -5 minecraft:air");
                t.cmd("kill @e[type=minecraft:item]");
                t.cmd("weather rain");
            });
            t.photo("35b_lluvia", 2500, () -> {
            });
            t.add("escampa", 2500, () -> {
                t.check(estado() == Espiritin.ASUSTADO, "bajo la lluvia, Brasa de cría se resguarda detrás de mí (" + estado() + ")");
                t.cmd("weather clear");
                t.cmd("spiritlings nombre Chispita");
            });
            t.add("nombre", 300, () -> t.check("Chispita".equals(Nbt.s(datos(), "fuego.nombre")), "se le pone nombre con el comando"));
            // ---------------------------------------------------------------- lleva lo que le des en la manita
            t.add("golosina", 900, () -> {
                t.cmd("item replace entity @a weapon.mainhand with spiritlings:golosina");
                camara(CameraType.FIRST_PERSON);
                antes[4] = Nbt.i(datos(), "fuego.lazo");
                t.check(!estorba(), "el compañero no estorba para poner bloques donde flota");
            });
            t.add("golosina (clic de verdad)", 1500, () -> t.check(clicA(false), "le hago clic con la golosina"));
            t.add("comió", 300, () -> t.check(Nbt.i(datos(), "fuego.lazo") >= antes[4] + 20,
                    "con un clic de verdad se come la golosina y sube su lazo (" + antes[4] + " → " + Nbt.i(datos(), "fuego.lazo") + ")"));
            t.add("flor", 900, () -> t.cmd("item replace entity @a weapon.mainhand with minecraft:poppy"));
            t.add("flor (clic de verdad)", 900, () -> clicA(false));
            t.photo("36_lleva_una_flor", 1300, () -> {
            });
            t.add("antorcha", 300, () -> {
                t.check(llevaAlgo(), "toma en su manita lo que le doy");
                t.cmd("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
                t.cmd("spiritlings tocar");
            });
            t.photo("37_lleva_una_espada", 1300, () -> {
            });
            t.photo("38_lleva_de_lejos", 3500, () -> camara(CameraType.THIRD_PERSON_FRONT));
            t.add("devuelve", 800, () -> {
                t.cmd("clear @a");
                t.cmd("spiritlings tocar");
            });
            t.add("devolvió", 300, () -> t.check(!llevaAlgo(), "con la mano vacía me devuelve lo que llevaba"));
            // ---------------------------------------------------------------- la ventana
            t.add("ventana", 1500, () -> {
                camara(CameraType.FIRST_PERSON);
                com.axeliscore.ui.ScreenRegistry.open(Espiritus.PANTALLA);
            });
            t.photo("40_ventana", 1200, () -> t.check(Screens.current() instanceof EspirituScreen, "se abre la ventana de los espiritines"));
            t.photo("41_ventana_otro", 1200, () -> {
                if (Screens.current() instanceof EspirituScreen s) {
                    s.ver(Elemento.LUZ);
                }
            });
            t.add("ventana: cabe", 300, () -> {
                t.check(!EspirituScreen.desborde, "las tarjetas caben en la ventana");
                Screens.close();
            });
            // ---------------------------------------------------------------- los trucos (de noche se ven mejor)
            t.add("noche", 1500, () -> {
                t.cmd("time set 18000");
                t.lookFrom(0.5, -60, -6.5, 0.5, -59.5, 0.5);
                t.cmd("summon minecraft:item 1.5 -60 -4.5 {Item:{id:\"minecraft:beef\",Count:3b}}");
                camara(CameraType.THIRD_PERSON_BACK);
            });
            for (int i = 0; i < ids.length; i++) {
                int k = i;
                t.add("elegir " + ids[i], 1800, () -> {
                    // zombis nuevos para cada truco (los de antes pueden haberse quemado)
                    t.cmd("kill @e[type=minecraft:zombie]");
                    for (int z = 0; z < 4; z++) {
                        t.cmd("summon minecraft:zombie " + (-1.5 + z) + " -60 -2.5 {NoAI:1b,PersistenceRequired:1b}");
                    }
                    t.lookFrom(0.5, -60, -6.5, 0.5, -59.5, 0.5);
                    t.cmd("spiritlings dar " + ids[k]);
                    antes[1] = Espiritus.trucos;
                });
                t.add("truco " + ids[i], 0, () -> t.cmd("spiritlings truco"));
                t.photo("5" + i + "_truco_" + ids[i], 450, () -> {
                });
                t.add("truco hecho " + ids[i], 1500, () -> {
                    t.check(Espiritus.trucos == antes[1] + 1, "el truco de " + ids[k] + " se hace");
                    if (k != 1) {
                        t.check(Trucos.tocados > 0, "el truco de " + ids[k] + " toca a los zombis (" + Trucos.tocados + ")");
                    }
                    if (k == 3) {
                        // la ráfaga me lanzó: vuelvo a mi sitio
                        t.lookFrom(0.5, -60, -6.5, 0.5, -59.5, 0.5);
                    }
                });
            }
            // con Soplo de compañero, una caída larga no lastima
            t.add("caer con Soplo", 1500, () -> {
                // de día y sin monstruos: mientras cae está en supervivencia, y un golpe de un monstruo no es daño de caída
                t.cmd("time set 1000");
                for (String m : new String[] {"skeleton", "spider", "creeper", "slime", "enderman", "witch", "zombie_villager", "drowned"}) {
                    t.cmd("kill @e[type=minecraft:" + m + "]");
                }
                t.cmd("kill @e[type=minecraft:zombie]");
                t.cmd("spiritlings dar aire");
                t.cmd("gamemode survival @a");
                antes[3] = Espiritus.frenadas;
            });
            t.add("desde lo alto", 2500, () -> {
                camara(CameraType.FIRST_PERSON);
                t.cmd("tp @a 20.5 -20 -20.5 0 0");
            });
            // (en la nube el juego a veces va lento: se espera a que de verdad toque el suelo)
            t.waitFor("con Soplo llego al suelo flotando", 40000, () -> Minecraft.getInstance().player.onGround());
            t.add("cayó bien", 500, () -> {
                float vida = Minecraft.getInstance().player.getHealth();
                String golpe = ultimoGolpe();
                t.cmd("gamemode creative @a");
                t.cmd("time set 18000");
                camara(CameraType.THIRD_PERSON_BACK);
                t.check(Espiritus.frenadas > antes[3] && Espiritus.frenadas - antes[3] < 12, "Soplo me atrapa en la caída (" + (Espiritus.frenadas - antes[3]) + " soplos)");
                t.check(vida >= 20F || !golpe.contains("fall"), "y la caída de 40 bloques no lastima (vida " + vida + ", último golpe: " + golpe + ")");
            });
            t.add("cocinó", 300, () -> t.check(Trucos.cocinados > 0, "la llamarada cocinó la carne tirada (" + Trucos.cocinados + ")"));
            // ---------------------------------------------------------------- la evolución
            t.add("antes de evolucionar", 2500, () -> {
                t.cmd("kill @e[type=minecraft:zombie]");
                t.cmd("kill @e[type=minecraft:item]");
                t.cmd("spiritlings dar fuego");
                t.lookFrom(0.5, -60, -6.5, 0.5, -59, 6.5);
                camara(CameraType.THIRD_PERSON_FRONT);
                antes[2] = Espiritus.evolucionados;
            });
            t.add("lazo", 0, () -> t.cmd("spiritlings lazo 700"));
            t.photo("60_evolucion_girando", 3000, () -> {
            });
            t.photo("61_evolucion_estalla", 2650, () -> {
            });
            t.photo("62_evolucionado", 3000, () -> {
                t.check(Espiritus.evolucionados == antes[2] + 1, "al llegar al nivel 10 evoluciona");
                t.check(Nbt.b(datos(), "fuego.evo"), "queda guardado que evolucionó");
            });
            t.photo("63_evolucionado_dia", 1500, () -> t.cmd("time set 6000"));
            // ---------------------------------------------------------------- la forma final (nivel 20)
            t.add("lazo final", 0, () -> {
                antes[2] = Espiritus.evolucionados;
                t.cmd("time set 18000");
                t.cmd("spiritlings lazo 2000");
            });
            t.photo("64_forma_final_estalla", 5650, () -> {
            });
            t.photo("65_forma_final", 3000, () -> {
                t.check(Espiritus.evolucionados == antes[2] + 1, "al llegar al nivel 20 toma su forma final");
                t.check(Nbt.b(datos(), "fuego.mayor") && Nbt.b(datos(), "logro.maximo"), "queda guardada la forma final y su logro");
            });
            t.photo("66_forma_final_dia", 1500, () -> t.cmd("time set 6000"));
            // ---------------------------------------------------------------- montarlo (de adulto, con la mano vacía, clic de verdad)
            t.add("mano vacía", 600, () -> {
                t.cmd("clear @a");
                camara(CameraType.THIRD_PERSON_BACK);
            });
            // sin montura no se deja montar: primero hay que ponérsela (agachado + clic con la mano vacía abre la ventana)
            t.add("sin montura (clic de verdad)", 900, () -> t.check(clicA(false), "le doy clic a mi adulto"));
            t.add("sin montura no se sube", 400, () -> {
                t.check(!montado(), "sin montura no me subo");
                // (si todavía lleva algo en la manita, se lo quito: así el clic agachado abre sus monturas)
                Minecraft.getInstance().getSingleplayerServer().execute(() -> {
                    var e = Espiritus.afuera(yo());
                    if (e != null) {
                        Espiritus.objeto(yo(), e, net.minecraft.world.item.ItemStack.EMPTY);
                    }
                });
                Minecraft.getInstance().options.keyShift.setDown(true);
            });
            t.add("ventana de monturas (agachado, clic de verdad)", 1000, () -> t.check(clicA(false), "agachado le doy clic con la mano vacía"));
            t.add("poner las monturas", 900, () -> {
                Minecraft.getInstance().options.keyShift.setDown(false);
                var servidor = Minecraft.getInstance().getSingleplayerServer();
                servidor.execute(() -> {
                    var sp = yo();
                    if (sp != null && sp.containerMenu instanceof com.spiritlings.espiritu.MonturaMenu m) {
                        var montura = new net.minecraft.world.item.ItemStack(com.spiritlings.registry.ModRegistry.MONTURA.get());
                        menuBien[0] = !m.slots.get(0).mayPickup(sp) && !m.slots.get(2).mayPickup(sp)
                                && !m.slots.get(1).mayPlace(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT))
                                && m.slots.get(1).mayPlace(montura) && m.slots.get(3).mayPlace(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SADDLE));
                        m.slots.get(1).set(montura);
                        m.slots.get(3).set(montura.copy());
                        m.broadcastChanges();
                    }
                });
            });
            t.photo("66b_ventana_monturas", 900, () -> {
                t.check(Minecraft.getInstance().player.containerMenu instanceof net.minecraft.world.inventory.HopperMenu, "se abre la ventana de sus monturas");
                t.check(menuBien[0], "los huecos solo aceptan monturas y los letreros no se toman");
                var e = Espiritus.afuera(yo());
                t.check(e != null && e.monturas() == 3, "con las dos monturas puestas, se le ven en el lomo");
            });
            t.add("cerrar la ventana", 600, () -> {
                Minecraft.getInstance().player.closeContainer();
                camara(CameraType.FIRST_PERSON);
                mirarAlCompa();
            });
            t.photo("66c_con_monturas", 1500, () -> {
                mirarAlCompa();
                t.check(datos().contains("fuego.montura1") && datos().contains("fuego.montura2"), "las monturas quedan guardadas");
                t.check(Nbt.b(datos(), "logro.montura"), "se apunta el logro de ponerle montura");
            });
            t.add("montar (clic de verdad)", 900, () -> {
                mirar(0F, 10F);
                t.check(clicA(false), "le doy clic a mi adulto");
            });
            t.photo("67_montado", 1500, () -> {
                t.check(montado(), "con la mano vacía me subo a su lomo");
                t.check(Nbt.b(datos(), "logro.jinete"), "se apunta el logro de montarlo");
            });
            t.photo("68_montado_frente", 900, () -> camara(CameraType.THIRD_PERSON_FRONT));
            // en primera persona no lo tapa: su cuello y su cabeza no se dibujan para quien lo monta
            t.photo("68b_montado_primera", 1200, () -> {
                camara(CameraType.FIRST_PERSON);
                mirar(0F, 10F);
            });
            // volar de verdad, con las teclas: en supervivencia, para ver que bajar volando no hace daño de caída
            double[] ini = new double[3];
            t.add("volar: subir (salto)", 2500, () -> {
                t.cmd("gamemode survival @a");
                var y = yo();
                if (y != null) {
                    y.setHealth(y.getMaxHealth());
                    ini[0] = y.getY();
                }
                mirar(0F, 0F);
                Minecraft.getInstance().options.keyJump.setDown(true);
            });
            // subiendo, visto desde atrás: el jinete tiene que verse sentado en su lomo (antes desaparecía dentro del dragón)
            t.photo("68bb_subiendo_tercera", 900, () -> {
                camara(CameraType.THIRD_PERSON_BACK);
                var y = yo();
                if (y != null && y.getVehicle() != null) {
                    Spiritlings.LOGGER.info("SP_JINETE dy={} vy={} vivo={}", y.getY() - y.getVehicle().getY(), y.getVehicle().getDeltaMovement().y,
                            y.getVehicle().position().subtract(y.getVehicle().xo, y.getVehicle().yo, y.getVehicle().zo).y);
                    Spiritlings.LOGGER.info("SP_JINETE_DET veh={} vy={} vyo={} yy={} yyo={}", y.getVehicle().getType(), y.getVehicle().getY(), y.getVehicle().yo,
                            y.getY(), y.yo);
                }
            });
            t.add("volar: ya arriba", 200, () -> {
                camara(CameraType.FIRST_PERSON);
                Minecraft.getInstance().options.keyJump.setDown(false);
                var y = yo();
                t.check(y != null && y.getY() > ini[0] + 6, "con el salto sube volando");
                if (y != null) {
                    ini[1] = y.getX();
                    ini[2] = y.getZ();
                }
            });
            t.photo("68c_volando_primera", 400, () -> mirar(0F, 15F));
            // subiendo y avanzando mirando hacia arriba, en tercera persona: así desaparecía el jinete en el video
            t.add("volar: sube mirando arriba", 600, () -> {
                camara(CameraType.THIRD_PERSON_BACK);
                mirar(0F, -25F);
                Minecraft.getInstance().options.keyJump.setDown(true);
                Minecraft.getInstance().options.keyUp.setDown(true);
            });
            t.photo("68cc_subiendo_mirando_arriba", 500, () -> {
                var y = yo();
                if (y != null && y.getVehicle() != null) {
                    var v = y.getVehicle();
                    Spiritlings.LOGGER.info("SP_JINETE2 dy={} dyRender={} dxz={} pasajero={} invisible={}", y.getY() - v.getY(),
                            (y.getY() - y.yo) - (v.getY() - v.yo), Math.hypot(y.getX() - v.getX(), y.getZ() - v.getZ()), y.isPassenger(), y.isInvisible());
                    Spiritlings.LOGGER.info("SP_JINETE_DET veh={} vy={} vyo={} yy={} yyo={}", v.getType(), v.getY(), v.yo, y.getY(), y.yo);
                }
            });
            t.add("volar: deja de subir", 2500, () -> {
                Minecraft.getInstance().options.keyJump.setDown(false);
                Minecraft.getInstance().options.keyUp.setDown(false);
                camara(CameraType.FIRST_PERSON);
                mirar(0F, 0F);
            });
            // (con inercia: al soltar W se va frenando; el paso anterior ya esperó 2.5 s)
            t.add("volar: ya se detuvo", 100, () -> {
                var y = yo();
                if (y != null) {
                    ini[1] = y.getX();
                    ini[2] = y.getZ();
                }
            });
            t.add("volar: a la derecha (D)", 1400, () -> {
                mirar(0F, 0F);
                Minecraft.getInstance().options.keyRight.setDown(true);
            });
            t.add("volar: se fue a la derecha", 200, () -> {
                Minecraft.getInstance().options.keyRight.setDown(false);
                var y = yo();
                // mirando al sur (giro 0), la derecha es el oeste (x baja)
                t.check(y != null && ini[1] - y.getX() > 2 && Math.abs(y.getZ() - ini[2]) < 2, "con la D va a la derecha (no a la izquierda)");
                if (y != null) {
                    ini[1] = y.getX();
                }
            });
            t.add("volar: a la izquierda (A)", 1400, () -> Minecraft.getInstance().options.keyLeft.setDown(true));
            t.add("volar: se fue a la izquierda", 200, () -> {
                Minecraft.getInstance().options.keyLeft.setDown(false);
                var y = yo();
                t.check(y != null && y.getX() - ini[1] > 2, "con la A va a la izquierda");
            });
            t.add("volar: en picada al suelo", 6500, () -> {
                mirar(0F, 80F);
                Minecraft.getInstance().options.keyUp.setDown(true);
            });
            t.add("volar: aterriza sin dolor", 300, () -> {
                Minecraft.getInstance().options.keyUp.setDown(false);
                var y = yo();
                t.check(y != null && y.getY() < ini[0] + 2.5, "bajó volando hasta el suelo");
                t.check(y != null && y.getHealth() >= y.getMaxHealth(), "bajar volando no hace daño de caída" + (y == null ? "" : " (vida " + y.getHealth()
                        + (y.getLastDamageSource() == null ? "" : ", " + y.getLastDamageSource().getMsgId()) + ")"));
                t.check(montado(), "sigo montado");
                t.cmd("gamemode creative @a");
                mirar(0F, 10F);
            });
            // montado, la V ataca hacia donde miras: a un zombi, su mejor habilidad; al cielo, su aliento
            int[] ataques = new int[2];
            t.add("montado: un zombi enfrente", 900, () -> {
                t.cmd("execute at @p run summon minecraft:zombie ~ ~ ~10 {NoAI:1b,PersistenceRequired:1b,Health:200f,Attributes:[{Name:\"generic.max_health\",Base:200d}]}");
                camara(CameraType.THIRD_PERSON_BACK);
                mirar(0F, 9F);
            });
            t.add("montado: V al zombi", 0, () -> {
                ataques[0] = Habilidades.montadoHabilidades;
                ataques[1] = Habilidades.alientos;
                t.cmd("spiritlings truco");
            });
            t.photo("68d_ataque_montado", 700, () -> t.check(Habilidades.montadoHabilidades == ataques[0] + 1,
                    "montado, con la V le suelta su habilidad al que miro"));
            t.add("montado: mira al cielo", 300, () -> mirar(0F, -30F));
            t.add("montado: V al cielo", 500, () -> t.cmd("spiritlings truco"));
            t.photo("68e_aliento_montado", 350, () -> t.check(Habilidades.alientos == ataques[1] + 1, "montado, sin blanco escupe su aliento"));
            t.add("montado: sin zombi", 200, () -> {
                t.cmd("kill @e[type=minecraft:zombie]");
                camara(CameraType.FIRST_PERSON);
                mirar(0F, 10F);
            });
            // un amigo atrás (en la prueba no hay otro jugador: lo hace un aldeano en la segunda montura)
            t.add("un amigo atrás", 1200, () -> {
                camara(CameraType.THIRD_PERSON_BACK);
                mirar(150F, 35F);
                t.cmd("execute at @p run summon minecraft:villager ~2 ~ ~2 {NoAI:1b,Tags:[\"amigo\"]}");
                t.cmd("ride @e[tag=amigo,limit=1] mount @e[type=spiritlings:espiritin,limit=1,sort=nearest]");
            });
            t.photo("69_dos_jinetes", 1200, () -> {
                camara(CameraType.THIRD_PERSON_FRONT);
                mirar(150F, 20F);
                var e = Espiritus.afuera(yo());
                t.check(e != null && e.getPassengers().size() == 2, "caben dos: yo adelante y mi amigo atrás");
                t.check(e != null && e.getControllingPassenger() == yo(), "lo manejo yo (el amigo va de pasajero)");
                if (e != null && e.getPassengers().size() == 2) {
                    var amigo = e.getPassengers().stream().filter(x -> x != yo()).findFirst().orElse(null);
                    var adelante = net.minecraft.world.phys.Vec3.directionFromRotation(0, e.getYRot());
                    t.check(amigo != null && amigo.position().subtract(yo().position()).dot(adelante) < -0.4, "mi amigo va detrás de mí");
                }
            });
            t.photo("69b_dos_jinetes_arriba", 900, () -> {
                camara(CameraType.THIRD_PERSON_BACK);
                mirar(150F, 50F);
            });
            t.photo("69c_dos_jinetes_lado", 900, () -> mirar(240F, 30F));
            t.add("quitar la montura de atrás", 600, () -> {
                var servidor = Minecraft.getInstance().getSingleplayerServer();
                servidor.execute(() -> {
                    var e = Espiritus.afuera(yo());
                    if (e != null) {
                        Espiritus.monturas(yo(), e, new net.minecraft.world.item.ItemStack(com.spiritlings.registry.ModRegistry.MONTURA.get()),
                                net.minecraft.world.item.ItemStack.EMPTY);
                    }
                });
            });
            t.add("sin la de atrás, el amigo se baja", 400, () -> {
                var e = Espiritus.afuera(yo());
                t.check(e != null && e.getPassengers().size() == 1 && montado(), "sin la montura de atrás, mi amigo se baja y yo sigo");
                t.cmd("kill @e[tag=amigo]");
            });
            t.add("bajarse", 800, () -> {
                camara(CameraType.THIRD_PERSON_BACK);
                t.cmd("ride @p dismount");
            });
            t.add("ya abajo", 300, () -> t.check(!montado(), "me bajo y vuelve a acompañarme"));
            // ---------------------------------------------------------------- guardarlo y llamarlo
            t.add("guardar", 1200, () -> t.cmd("spiritlings llamar"));
            t.photo("70_guardado", 800, () -> t.check(!Nbt.b(datos(), "fuera"), "se guarda"));
            t.add("llamar", 1500, () -> t.cmd("spiritlings llamar"));
            t.photo("71_llamado", 600, () -> t.check(Nbt.b(datos(), "fuera"), "vuelve al llamarlo"));
            t.add("ventana evolucionado", 1500, () -> {
                camara(CameraType.FIRST_PERSON);
                com.axeliscore.ui.ScreenRegistry.open(Espiritus.PANTALLA);
            });
            t.photo("72_ventana_evolucionado", 1200, () -> t.check(!EspirituScreen.desborde, "las tarjetas del adulto caben en la ventana"));
            // ---------------------------------------------------------------- las camas: cada uno la suya
            t.add("camas", 1500, () -> {
                Screens.close();
                t.cmd("time set 6000");
                t.cmd("fill -8 -60 -12 8 -56 -1 minecraft:air");
                t.cmd("fill 1 -61 -3 3 -61 0 minecraft:farmland");
                t.cmd("fill 1 -60 -3 3 -60 0 minecraft:wheat[age=0]");
                // dos camas puestas con el comando (como si las pusiera y les diera clic): la del de agua y la del de tierra
                t.cmd("spiritlings dar agua");
                t.cmd("execute positioned 4 -60 -5 run spiritlings hogar");
                t.cmd("spiritlings dar tierra");
                t.cmd("execute positioned -2 -60 -2 run spiritlings hogar");
                t.cmd("spiritlings dar luz");
                t.cmd("item replace entity @a weapon.mainhand with spiritlings:cama");
                t.lookFrom(0.5, -60, -7.5, 0.5, -60.5, -4.5);
            });
            // la tercera, con clics de verdad: ponerla y dársela al de luz
            t.add("poner una cama (clic de verdad)", 900, () -> clicEn(-3, -61, -7));
            t.add("darle la cama (clic de verdad)", 900, () -> {
                t.cmd("clear @a");
                clicEn(-3, -60, -7);
            });
            t.add("vuelve el de fuego", 6000, () -> {
                t.check(camaDe("luz", -3, -60, -7), "con un clic, la cama es del de luz (y toma su color)");
                t.cmd("spiritlings dar fuego");
                t.cmd("tp @p 0.5 -57.5 -11.5 0 30");
            });
            t.photo("80_camas_de_dia", 300, () -> {
                t.check(enElFarol() == 3, "los tres que tienen cama descansan en ella (" + enElFarol() + ")");
                String mal = cercaDeSuCama(false);
                t.check(mal.isEmpty(), "de día andan cerca de su cama, pisando el suelo" + mal);
            });
            t.add("noche", 7000, () -> t.cmd("time set 18000"));
            t.photo("81_camas_de_noche", 300, () -> {
                String mal = cercaDeSuCama(true);
                t.check(mal.isEmpty(), "de noche cada uno duerme en su cama" + mal);
            });
            t.add("crecer", 6000, () -> {
                t.cmd("time set 6000");
                camara(CameraType.FIRST_PERSON);
            });
            t.add("jardín", 900, () -> {
                t.check(Espiritus.jardinCrecio > 0, "con Brote en su cama, crecen los cultivos de alrededor (" + Espiritus.jardinCrecio + ")");
                t.cmd("clear @a");
                t.lookFrom(-1.5, -60, -6.0, -2.5, -59.6, -2.5);
                era[0] = Nbt.s(datos(), "activo");
            });
            t.add("elegir en su cama (clic de verdad)", 1800, () -> t.check(clicA(true), "le hago clic a uno de los que descansan"));
            t.add("elegido", 500, () -> {
                t.check(!era[0].equals(Nbt.s(datos(), "activo")), "con un clic de verdad, el que descansa se va conmigo (" + era[0] + " → " + Nbt.s(datos(), "activo") + ")");
            });
            // ---------------------------------------------------------------- la flauta: órdenes
            t.add("flauta", 1500, () -> {
                t.cmd("spiritlings dar fuego");
                t.cmd("tp @p 0.5 -60 8.5 0 -60");
                t.cmd("item replace entity @a weapon.mainhand with spiritlings:flauta");
            });
            t.add("quieto (flauta)", 900, () -> usar());
            t.add("me alejo", 3000, () -> {
                Espiritin e = Espiritus.afuera(yo());
                t.check(e != null && e.orden() == Espiritin.QUIETO, "con la flauta: ¡quieto!");
                antes[2] = e == null ? 0 : (int) Math.round(e.getX() * 10);
                antes[3] = e == null ? 0 : (int) Math.round(e.getZ() * 10);
                t.cmd("tp @p 0.5 -60 22.5 180 -10");
            });
            t.photo("82_quieto", 300, () -> {
                Espiritin e = Espiritus.afuera(yo());
                t.check(e != null && Math.abs(e.getX() * 10 - antes[2]) < 20 && Math.abs(e.getZ() * 10 - antes[3]) < 20, "me alejo y se queda donde le dije");
            });
            t.add("se echa", 9000, () -> camara(CameraType.FIRST_PERSON));
            t.photo("82b_echado", 1200, () -> {
                Espiritin e = Espiritus.afuera(yo());
                if (e != null) {
                    t.cmd(String.format(java.util.Locale.ROOT, "tp @p %.2f %.2f %.2f 155 18", e.getX() - 3.0, e.getY() + 1.2, e.getZ() + 6.5));
                }
            });
            t.add("vuelvo", 600, () -> t.cmd("tp @p 0.5 -60 22.5 180 -10"));
            t.add("pasear (flauta)", 4000, () -> usar());
            t.add("paseando", 300, () -> {
                Espiritin e = Espiritus.afuera(yo());
                t.check(e != null && e.orden() == Espiritin.PASEAR, "con la flauta otra vez: pasea por ahí");
            });
            t.add("sígueme (flauta)", 4000, () -> usar());
            t.add("me sigue", 300, () -> {
                Espiritin e = Espiritus.afuera(yo());
                t.check(e != null && e.orden() == Espiritin.SIGUE && e.distanceTo(yo()) < (e.mayor() ? 9 : 6), "y otra vez: vuelve a seguirme");
            });
            t.add("agresivo (agachado + flauta)", 600, () -> Minecraft.getInstance().options.keyShift.setDown(true));
            t.add("tocar agachado", 600, () -> usar());
            t.add("agresivo", 300, () -> {
                Minecraft.getInstance().options.keyShift.setDown(false);
                Espiritin e = Espiritus.afuera(yo());
                t.check(e != null && e.actitud() == Espiritin.AGRESIVO, "agachado + flauta: ahora es agresivo");
                t.check(Nbt.b(datos(), "logro.flauta"), "se apunta el logro de la flauta");
            });
            // ---------------------------------------------------------------- a pelear
            t.add("monstruos", 1200, () -> {
                // de noche (de día los zombis se queman solos con el sol)
                t.cmd("time set 18000");
                Espiritin.depurar = true;
                antes[4] = Habilidades.basicos + Habilidades.habilidades;
                antes[5] = Habilidades.derrotados;
                for (int z = 0; z < 3; z++) {
                    // (quietos: así no se van caminando lejos y la prueba no depende de por dónde anden)
                    t.cmd("summon minecraft:zombie " + (-2.5 + z * 2.5) + " -60 29.5 {PersistenceRequired:1b,NoAI:1b}");
                }
                t.cmd("tp @p 0.5 -59 20.5 0 10");
                camara(CameraType.THIRD_PERSON_BACK);
            });
            t.photo("86_pelea", 3500, () -> {
            });
            t.photo("87_pelea_habilidad", 2500, () -> {
            });
            t.waitFor("pelea y los derrota", 60000, () -> Habilidades.derrotados >= antes[5] + 3);
            t.photo("88_gano", 600, () -> {
                t.check(Habilidades.basicos + Habilidades.habilidades > antes[4], "ataca con su básico y sus habilidades (" + Habilidades.basicos + " básicos, "
                        + Habilidades.habilidades + " habilidades)");
                t.check(Nbt.b(datos(), "logro.pelea"), "se apunta el logro de pelear juntos");
            });
            // ---------------------------------------------------------------- desmayo
            t.add("se desmaya", 3500, () -> {
                t.cmd("kill @e[type=minecraft:zombie]");
                t.cmd("time set 6000");
                camara(CameraType.FIRST_PERSON);
                antes[6] = Espiritus.desmayos;
                t.cmd("spiritlings desmayar");
            });
            t.photo("89_desmayado", 300, () -> {
                t.check(Espiritus.desmayos == antes[6] + 1 && Espiritus.afuera(yo()) == null, "si se le acaba la vida se desmaya y se va (no muere)");
                t.check(Nbt.l(datos(), "fuego.desmayo") > yo().level().getGameTime(), "queda desmayado un rato");
            });
            t.add("llamar desmayado", 1500, () -> t.cmd("spiritlings llamar"));
            t.add("no sale desmayado", 300, () -> {
                t.check(Espiritus.afuera(yo()) == null, "desmayado no se le puede llamar");
                t.cmd("spiritlings curar");
            });
            t.add("curado", 2500, () -> t.cmd("spiritlings llamar"));
            t.add("fin", 500, () -> {
                t.check(Espiritus.afuera(yo()) != null, "ya recuperado, vuelve");
                t.cmd("spiritlings ver");
            });
        });
    }
}
