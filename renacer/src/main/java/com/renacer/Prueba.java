package com.renacer;

import com.mojang.authlib.GameProfile;
import com.renacer.altar.AltarTile;
import com.renacer.altar.Ritual;
import com.renacer.cuerpo.CuerpoEntity;
import com.renacer.datos.Alma;
import com.renacer.datos.Almas;
import com.renacer.reliquia.ReliquiaItem;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;

import java.util.Collections;
import java.util.UUID;

/**
 * Prueba automática del servidor ({@code /renacer prueba}): un jugador de mentira muere, otro le saca la reliquia, se le da la misión, la
 * lleva al altar y, al terminar el ritual, renace con su inventario y sin experiencia. Luego muere otra vez y el otro compra su alma en el
 * altar (sin tótem no, sin niveles no, lejos no; con todo sí). Escribe RENACER_PRUEBA ok/FALLO en el registro.
 */
public final class Prueba {
    private Prueba() {
    }

    private static final UUID MUERTO = UUID.fromString("00000000-0000-4000-8000-00000000a1a1");
    private static final UUID RESCATE = UUID.fromString("00000000-0000-4000-8000-00000000b2b2");
    private static int paso = -1, espera;
    private static boolean registrado;
    private static int fallos;
    private static FakePlayer muerto, rescate;
    private static BlockPos altarPos;
    private static UUID cuerpoViejo;
    /** El precio que tenía el servidor (se regresa al terminar). */
    private static int antesTotems = 1, antesNiveles;
    private static boolean antesComprar = true;

    public static void empezar(MinecraftServer s) {
        if (!registrado) {
            registrado = true;
            MinecraftForge.EVENT_BUS.addListener(Prueba::tick);
        }
        paso = 0;
        espera = 0;
        fallos = 0;
    }

    private static void ok(boolean bien, String que) {
        if (bien) {
            Renacer.LOGGER.info("RENACER_PRUEBA ok {}", que);
        } else {
            fallos++;
            Renacer.LOGGER.error("RENACER_PRUEBA_FALLO {}", que);
        }
    }

    private static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || paso < 0) {
            return;
        }
        MinecraftServer s = net.minecraftforge.fml.server.ServerLifecycleHooks.getCurrentServer();
        if (s == null) {
            return;
        }
        if (espera > 0) {
            espera--;
            return;
        }
        try {
            paso(s);
        } catch (RuntimeException ex) {
            Renacer.LOGGER.error("RENACER_PRUEBA_FALLO excepcion en el paso {}", paso, ex);
            paso = -1;
        }
    }

    private static void paso(MinecraftServer s) {
        ServerWorld w = s.overworld();
        Almas almas = Almas.get(s);
        switch (paso) {
            case 0: {
                ok(Logros.cargados(s), "los logros y la receta del altar se cargaron");
                almas.almas.remove(MUERTO);
                muerto = FakePlayerFactory.get(w, new GameProfile(MUERTO, "Muerto_Prueba"));
                rescate = FakePlayerFactory.get(w, new GameProfile(RESCATE, "Rescate_Prueba"));
                muerto.setGameMode(GameType.SURVIVAL);
                rescate.setGameMode(GameType.SURVIVAL);
                muerto.moveTo(8.5, 4, 8.5, 0, 0);
                rescate.moveTo(10.5, 4, 8.5, 0, 0);
                muerto.inventory.clearContent();
                muerto.inventory.add(new ItemStack(Items.DIAMOND, 5));
                muerto.inventory.add(new ItemStack(Items.STONE, 32));
                muerto.experienceLevel = 12;
                rescate.inventory.clearContent();
                for (int x = -2; x <= 2; x++) {
                    for (int z = -2; z <= 2; z++) {
                        w.setBlockAndUpdate(new BlockPos(8 + x, 3, 8 + z), Blocks.STONE.defaultBlockState());
                        for (int y = 4; y <= 7; y++) {
                            w.setBlockAndUpdate(new BlockPos(8 + x, y, 8 + z), Blocks.AIR.defaultBlockState());
                        }
                    }
                }
                Alma a = Muerte.morir(muerto);
                ok(a != null, "muere y queda como alma");
                if (a == null) {
                    paso = -1;
                    return;
                }
                ok(a.inventario.size() == 2, "su inventario se guarda (" + a.inventario.size() + " pilas)");
                ok(muerto.inventory.isEmpty(), "no suelta nada al morir");
                ok(muerto.experienceLevel == 0, "pierde la experiencia");
                ok(a.todos, "la misión es para todos (modo " + almas.modo + ")");
                ok(Math.abs(a.y - 4) < 0.1, "el cuerpo queda en el suelo (y=" + a.y + ")");
                paso = 1;
                espera = 10;
                break;
            }
            case 1: {
                Alma a = almas.de(MUERTO);
                Entity e = a.cuerpo == null ? null : w.getEntity(a.cuerpo);
                ok(e instanceof CuerpoEntity, "el cuerpo existe");
                if (!(e instanceof CuerpoEntity)) {
                    paso = -1;
                    return;
                }
                CuerpoEntity c = (CuerpoEntity) e;
                ok(c.conReliquia(), "el cuerpo trae la reliquia");
                Muerte.sacarReliquia(rescate, c);
                ok(!c.conReliquia(), "se le saca la reliquia");
                ok(a.estado == Alma.LLEVADA && "Rescate_Prueba".equals(a.portadorNombre), "la reliquia la lleva Rescate_Prueba");
                boolean tiene = false;
                for (int i = 0; i < rescate.inventory.getContainerSize(); i++) {
                    ItemStack st = rescate.inventory.getItem(i);
                    if (ReliquiaItem.esReliquia(st) && MUERTO.equals(ReliquiaItem.dueno(st))) {
                        tiene = true;
                    }
                }
                ok(tiene, "la reliquia está en su inventario");
                Muerte.asignar(s, a, Collections.singletonList(rescate), false);
                ok(!a.todos && a.asignados.contains(RESCATE), "/mision se la da a Rescate_Prueba");
                Muerte.asignar(s, a, Collections.emptyList(), true);
                ok(a.todos, "/mision todos");
                paso = 2;
                break;
            }
            case 2: {
                altarPos = new BlockPos(6, 4, 6);
                w.setBlockAndUpdate(altarPos, Registros.ALTAR.get().defaultBlockState());
                TileEntity te = w.getBlockEntity(altarPos);
                ok(te instanceof AltarTile, "el altar tiene su entidad");
                if (!(te instanceof AltarTile)) {
                    paso = -1;
                    return;
                }
                ItemStack r = ItemStack.EMPTY;
                for (int i = 0; i < rescate.inventory.getContainerSize(); i++) {
                    if (ReliquiaItem.esReliquia(rescate.inventory.getItem(i))) {
                        r = rescate.inventory.getItem(i);
                    }
                }
                Muerte.usarAltar(rescate, (AltarTile) te, r);
                Alma a = almas.de(MUERTO);
                ok(((AltarTile) te).enRitual(), "empieza el ritual");
                ok(a.estado == Alma.RITUAL, "el alma está en el ritual");
                ok(r.isEmpty(), "la reliquia se usa");
                paso = 3;
                espera = Ritual.RENACE + 10;
                break;
            }
            case 3: {
                Alma a = almas.de(MUERTO);
                // el jugador de mentira no está "conectado": renace al entrar
                ok(a != null && a.estado == Alma.PENDIENTE, "renace (pendiente hasta que entre)");
                paso = 4;
                espera = Ritual.FIN - Ritual.RENACE + 20;
                break;
            }
            case 4: {
                TileEntity te = w.getBlockEntity(altarPos);
                ok(te instanceof AltarTile && !((AltarTile) te).enRitual(), "el altar termina el ritual");
                Alma a = almas.de(MUERTO);
                Entity e = a == null || a.cuerpo == null ? null : w.getEntity(a.cuerpo);
                ok(e == null || !e.isAlive(), "el cuerpo se deshizo");
                // ahora "entra": aparece en el altar con su inventario
                Muerte.entrar(muerto);
                ok(almas.de(MUERTO) == null, "ya no es alma");
                ok(muerto.inventory.countItem(Items.DIAMOND) == 5 && muerto.inventory.countItem(Items.STONE) == 32, "recupera su inventario");
                ok(muerto.experienceLevel == 0, "sigue sin experiencia");
                ok(new BlockPos(muerto.getX(), muerto.getY(), muerto.getZ()).distSqr(altarPos.above()) <= 2,
                        "aparece sobre el altar (" + (int) muerto.getX() + " " + (int) muerto.getY() + " " + (int) muerto.getZ() + ")");
                paso = 5;
                espera = 10;
                break;
            }
            case 5: {
                // comprar su alma (por si murió muy lejos): muere otra vez y Rescate_Prueba la compra en el altar
                antesTotems = almas.precioTotems;
                antesNiveles = almas.precioNiveles;
                antesComprar = almas.comprar;
                almas.comprar = true;
                almas.precioTotems = 1;
                almas.precioNiveles = 5;
                muerto.setGameMode(GameType.SURVIVAL);
                muerto.moveTo(8.5, 4, 8.5, 0, 0);
                Alma a = Muerte.morir(muerto);
                ok(a != null && a.estado == Alma.CUERPO, "muere otra vez (para comprar su alma)");
                if (a == null) {
                    paso = -1;
                    return;
                }
                // su cuerpo no se va con /kill; y si algo lo borra, a los 3 segundos sale otro con su reliquia
                Entity viejo = a.cuerpo == null ? null : w.getEntity(a.cuerpo);
                ok(viejo instanceof CuerpoEntity, "su cuerpo esta ahi");
                if (viejo == null) {
                    paso = -1;
                    return;
                }
                viejo.kill();
                ok(viejo.isAlive(), "/kill no se lleva el cuerpo mientras su reliquia esta ahi");
                viejo.remove();
                cuerpoViejo = viejo.getUUID();
                paso = 8;
                espera = 90;
                break;
            }
            case 8: {
                Alma a = almas.de(MUERTO);
                Entity nuevo = a == null || a.cuerpo == null ? null : w.getEntity(a.cuerpo);
                ok(nuevo instanceof CuerpoEntity && nuevo.isAlive() && !nuevo.getUUID().equals(cuerpoViejo) && ((CuerpoEntity) nuevo).conReliquia(),
                        "si el cuerpo se pierde, sale otro con su reliquia");
                if (a == null) {
                    paso = -1;
                    return;
                }
                rescate.setGameMode(GameType.SURVIVAL);
                rescate.inventory.clearContent();
                rescate.experienceLevel = 3;
                rescate.moveTo(6.5, 4, 8.5, 0, 0);
                ok("totems".equals(Muerte.comprar(rescate, MUERTO, altarPos)), "compra: sin totem no se puede");
                rescate.inventory.add(new ItemStack(Items.TOTEM_OF_UNDYING));
                ok("niveles".equals(Muerte.comprar(rescate, MUERTO, altarPos)), "compra: con el totem pero sin los 5 niveles no se puede");
                rescate.experienceLevel = 8;
                rescate.moveTo(60.5, 4, 8.5, 0, 0);
                ok("lejos".equals(Muerte.comprar(rescate, MUERTO, altarPos)), "compra: lejos del altar no se puede");
                rescate.moveTo(6.5, 4, 8.5, 0, 0);
                Entity e = a.cuerpo == null ? null : w.getEntity(a.cuerpo);
                String r = Muerte.comprar(rescate, MUERTO, altarPos);
                ok("ok".equals(r), "compra: con el totem y los niveles, junto al altar, se compra (" + r + ")");
                ok(rescate.inventory.countItem(Items.TOTEM_OF_UNDYING) == 0, "compra: se gasta el totem");
                ok(rescate.experienceLevel == 3, "compra: se gastan los 5 niveles (le quedan " + rescate.experienceLevel + ")");
                TileEntity te = w.getBlockEntity(altarPos);
                ok(te instanceof AltarTile && ((AltarTile) te).enRitual(), "compra: empieza el ritual en el altar");
                ok(a.estado == Alma.RITUAL && "Rescate_Prueba".equals(a.portadorNombre), "compra: el alma esta en su ritual (gracias a Rescate_Prueba)");
                ok(e instanceof CuerpoEntity && !((CuerpoEntity) e).conReliquia(), "compra: su cuerpo se queda sin la reliquia");
                ok("ritual".equals(Muerte.comprar(rescate, MUERTO, altarPos)), "compra: no se compra dos veces");
                ok(te instanceof AltarTile && ((AltarTile) te).comprada && ((AltarTile) te).tiempo(0) < 0, "compra: antes del ritual va la ofrenda del totem");
                paso = 6;
                espera = Ritual.OFRENDA + Ritual.RENACE + 10;
                break;
            }
            case 6: {
                Alma a = almas.de(MUERTO);
                ok(a != null && a.estado == Alma.PENDIENTE, "compra: renace (pendiente hasta que entre)");
                paso = 7;
                espera = Ritual.FIN - Ritual.RENACE + 20;
                break;
            }
            case 7: {
                Muerte.entrar(muerto);
                ok(almas.de(MUERTO) == null && muerto.inventory.countItem(Items.DIAMOND) == 5, "compra: vuelve con su inventario");
                almas.precioTotems = antesTotems;
                almas.precioNiveles = antesNiveles;
                almas.comprar = antesComprar;
                almas.setDirty();
                Renacer.LOGGER.info("RENACER_PRUEBA_FIN fallos={}", fallos);
                paso = -1;
                break;
            }
            default:
                paso = -1;
        }
    }
}
