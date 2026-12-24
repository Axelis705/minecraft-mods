package com.celular;

import com.celular.net.NetTest;
import com.celular.plat.Plat;
import com.celular.wallet.Wallet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Consumer;

/**
 * {@code /celular prueba}: pruebas que corren dentro de un servidor de verdad (el CI las hace en las 4 versiones al arrancar):
 * la pantalla del celular, la luz de la linterna, los mensajes, la billetera y los mensajes de red.
 */
public final class SelfTest {
    private SelfTest() {
    }

    private static int check(Consumer<String> log, String name, boolean ok) {
        log.accept(name + (ok ? " OK" : " FALLO"));
        return ok ? 0 : 1;
    }

    public static int run(MinecraftServer s, Consumer<String> out) {
        Consumer<String> log = t -> {
            Celular.LOGGER.info("PRUEBA_CELULAR {}", t);
            out.accept(t);
        };
        int bad = 0;
        // 1. la pantalla que ven los demás (custom_model_data) se pone y se quita sin dejar nada
        try {
            ItemStack st = new ItemStack(CelularReg.PHONES.get(0).get());
            boolean all = true;
            for (int i = 1; i < PhoneUse.COUNT; i++) {
                PhoneUse.put(st, i);
                all &= PhoneUse.get(st) == i;
            }
            // con funda: cambiar de pantalla no la quita ni le cambia los colores, y quitarla no deja nada
            Fundas.poner(st, 3, 0, 0);
            PhoneUse.put(st, PhoneUse.MUSIC);
            all &= Fundas.get(st) == 3 && PhoneUse.get(st) == PhoneUse.MUSIC;
            Fundas.poner(st, Fundas.PROPIAS + 1, 0xFF123456, 0xFFABCDEF);
            PhoneUse.put(st, PhoneUse.MAP);
            all &= Fundas.get(st) == Fundas.PROPIAS + 1 && Fundas.colores(st)[0] == 0xFF123456 && Fundas.colores(st)[1] == 0xFFABCDEF
                    && PhoneUse.get(st) == PhoneUse.MAP;
            Fundas.poner(st, 0, 0, 0);
            all &= Fundas.get(st) == 0 && PhoneUse.get(st) == PhoneUse.MAP;
            PhoneUse.put(st, PhoneUse.OFF);
            bad += check(log, "pantalla", all && PhoneUse.get(st) == 0 && ItemStack.matches(st, new ItemStack(CelularReg.PHONES.get(0).get())));
        } catch (Throwable e) {
            bad += check(log, "pantalla " + e, false);
        }
        // 2. la luz de la linterna: alumbra 15, y si nadie la usa se borra sola con un tick aleatorio
        try {
            ServerLevel lvl = s.overworld();
            BlockPos pos = new BlockPos(0, Plat.maxY(lvl) - 4, 0);
            lvl.getChunk(0, 0);
            if (!lvl.getBlockState(pos).isAir()) {
                log.accept("luz OMITIDA (no hay aire)");
            } else {
                lvl.setBlock(pos, CelularReg.FLASH_LIGHT.get().defaultBlockState(), 2);
                BlockState st = lvl.getBlockState(pos);
                boolean placed = st.getBlock() == CelularReg.FLASH_LIGHT.get() && st.getLightEmission() == 15 && !PhoneUse.lightInUse(lvl, pos);
                st.randomTick(lvl, pos, lvl.getRandom());
                boolean gone = lvl.getBlockState(pos).isAir();
                if (!gone) {
                    lvl.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                }
                bad += check(log, "luz", placed && gone);
                // la luz suave (10) igual
                lvl.setBlock(pos, CelularReg.FLASH_GLOW.get().defaultBlockState(), 2);
                BlockState sg = lvl.getBlockState(pos);
                boolean gPlaced = sg.getBlock() == CelularReg.FLASH_GLOW.get() && sg.getLightEmission() == 10;
                sg.randomTick(lvl, pos, lvl.getRandom());
                boolean gGone = lvl.getBlockState(pos).isAir();
                if (!gGone) {
                    lvl.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                }
                bad += check(log, "luz_suave", gPlaced && gGone);
                // la fuerza de la luz baja con la distancia (estado "nivel")
                bad += check(log, "luz_por_distancia",
                        CelularReg.FLASH_LIGHT.get().defaultBlockState().setValue(FlashLightBlock.NIVEL, 11).getLightEmission() == 11);
            }
        } catch (Throwable e) {
            bad += check(log, "luz " + e, false);
        }
        // 2b. la bocina: apagada no alumbra, encendida sí (7), y si nadie la usa se apaga sola
        try {
            ServerLevel lvl = s.overworld();
            BlockPos pos = new BlockPos(2, Plat.maxY(lvl) - 4, 0);
            if (!lvl.getBlockState(pos).isAir()) {
                log.accept("bocina OMITIDA (no hay aire)");
            } else {
                lvl.setBlock(pos, CelularReg.SPEAKER.get().defaultBlockState(), 2);
                BlockState off = lvl.getBlockState(pos);
                lvl.setBlock(pos, off.setValue(SpeakerBlock.ON, true), 2);
                BlockState on = lvl.getBlockState(pos);
                boolean lit = off.getLightEmission() == 0 && on.getLightEmission() == 7 && !com.celular.radio.Speakers.active(lvl, pos);
                on.randomTick(lvl, pos, lvl.getRandom());
                boolean offAgain = !lvl.getBlockState(pos).getValue(SpeakerBlock.ON);
                lvl.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                bad += check(log, "bocina", lit && offAgain);
            }
        } catch (Throwable e) {
            bad += check(log, "bocina " + e, false);
        }
        // 3. billetera: lo que no es ficha vale 0 (y dice si el Casino está)
        try {
            bad += check(log, "billetera", Wallet.value(new ItemStack(Items.DIAMOND)) == 0 && Wallet.value(ItemStack.EMPTY) == 0);
        } catch (Throwable e) {
            bad += check(log, "billetera " + e, false);
        }
        // 4. mensajes (claves, sin leer, guardar y leer el archivo)
        try {
            bad += com.celular.msg.Messages.selfTest(s, log);
        } catch (Throwable e) {
            bad += check(log, "mensajes " + e, false);
        }
        // 5. tiendas de Shopcraft (limpiar textos, objetos que existen)
        try {
            bad += com.celular.tienda.Tiendas.selfTest(log);
        } catch (Throwable e) {
            bad += check(log, "tiendas " + e, false);
        }
        // 6. Petcraft (códigos, nombres, misiones del día)
        try {
            bad += com.celular.mascota.Mascotas.selfTest(log);
        } catch (Throwable e) {
            bad += check(log, "mascota " + e, false);
        }
        // 7. Boom! (mazo, jugadas y una partida entera de bots)
        try {
            bad += com.celular.cartas.Mesas.selfTest(log);
        } catch (Throwable e) {
            bad += check(log, "boom " + e, false);
        }
        // Doodle! (textos, trazos y una partida entera de tres)
        try {
            bad += com.celular.dibujo.Salas.selfTest(log);
        } catch (Throwable e) {
            bad += check(log, "doodle " + e, false);
        }
        // Draft! (temáticas y subastas enteras de 2 a 6 bots)
        try {
            bad += com.celular.draft.Subastas.selfTest(log);
        } catch (Throwable e) {
            bad += check(log, "draft " + e, false);
        }
        // 8. Xcraft (limpiar texto, #temas, @menciones)
        try {
            java.util.List<String> xf = com.celular.xcraft.Xcraft.selfTest();
            for (String f : xf) {
                bad += check(log, f, false);
            }
            bad += check(log, "xcraft_textos", xf.isEmpty());
        } catch (Throwable e) {
            bad += check(log, "xcraft " + e, false);
        }
        // 9. mensajes de red (escribir y leer de vuelta)
        bad += NetTest.run(log);
        log.accept("TOTAL fallos=" + bad + " fin");
        return bad;
    }
}
