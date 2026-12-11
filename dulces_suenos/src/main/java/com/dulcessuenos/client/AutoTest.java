package com.dulcessuenos.client;

import com.dulcessuenos.Cama;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static com.dulcessuenos.client.Fotos.check;
import static com.dulcessuenos.client.Fotos.cmd;
import static com.dulcessuenos.client.Fotos.foto;
import static com.dulcessuenos.client.Fotos.paso;
import static com.dulcessuenos.client.Fotos.srv;

/** Los pasos de la prueba con fotos (mundo plano: el piso está en y = -61). */
final class AutoTest {
    private AutoTest() {
    }

    private static final int Y = -60;
    private static final BlockPos CABEZA = new BlockPos(0, Y, -4), PIE = new BlockPos(0, Y, -3);

    private static void clic(BlockPos pos, Direction cara) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 v = Vec3.atCenterOf(pos).add(cara.getStepX() * 0.5, cara.getStepY() * 0.5, cara.getStepZ() * 0.5);
        mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(v, cara, pos, false));
    }

    static void pasos() {
        Minecraft mc = Minecraft.getInstance();
        paso("preparar", 2000, () -> {
            cmd("gamerule doDaylightCycle true");
            cmd("gamerule doMobSpawning false");
            cmd("gamerule doWeatherCycle false");
            cmd("weather clear");
            cmd("time set 14000");
            cmd("gamemode survival @p");
            cmd("clear @p");
            cmd("kill @e[type=!player]");
            cmd("fill -3 " + (Y - 1) + " -7 3 " + (Y - 1) + " 1 oak_planks");
            cmd("setblock 0 " + Y + " -4 blue_bed[facing=north,part=head]");
            cmd("setblock 0 " + Y + " -3 blue_bed[facing=north,part=foot]");
            cmd("tp @p 1.5 " + Y + " -2.5 160 30");
        });
        paso("acostarse", 1400, () -> clic(PIE, Direction.UP));
        foto("01_ovejas", 1300, () -> {
        });
        foto("02_ovejas_contando", 1900, () -> {
        });
        paso("revisar ovejas", 200, () -> check(Ovejas.contadas() >= 1, "se contaron ovejas (" + Ovejas.contadas() + ")"));
        // al dormirse se hace de día y el jugador se levanta solo
        paso("despertar", 7000, () -> {
        });
        paso("revisar cama", 300, () -> srv((l, p) -> check(Cama.revuelta(l, CABEZA), "la cama quedó revuelta al despertar")));
        foto("03_cama_revuelta", 1500, () -> cmd("tp @p 1.6 " + Y + " -1.2 150 40"));
        foto("04_cama_revuelta_cerca", 1200, () -> cmd("tp @p 0.5 " + (Y + 1) + " -1.0 180 55"));
        paso("agacharse", 800, () -> mc.options.keyShift.setDown(true));
        paso("tender", 900, () -> clic(PIE, Direction.UP));
        paso("pararse", 400, () -> mc.options.keyShift.setDown(false));
        foto("05_cama_tendida", 800, () -> {
        });
        paso("revisar tendida", 300, () -> srv((l, p) -> {
            check(!Cama.revuelta(l, CABEZA), "las sábanas se quitaron");
            check(p != null && !p.getActiveEffects().isEmpty(), "quedó bien descansado (efectos)");
        }));
        // bostezo: la cámara baja la mirada un momento
        paso("noche", 800, () -> {
            cmd("time set 15000");
            cmd("tp @p 0.5 " + Y + " 4.5 180 0");
        });
        paso("bostezar", 700, () -> cmd("execute as @p at @p run dulces_suenos bostezar"));
        foto("06_bostezo", 100, () -> {
        });
        Fotos.fin();
    }
}
