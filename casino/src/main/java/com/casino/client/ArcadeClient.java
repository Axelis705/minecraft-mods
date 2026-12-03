package com.casino.client;

import com.casino.arcade.ArcadePacket;
import com.casino.net.CasinoNet;
import net.minecraft.core.BlockPos;

/** Lo del cliente para la sala recreativa: abrir las pantallas de la garra, el pachinko y la carrera de patos. */
public final class ArcadeClient {
    private ArcadeClient() {
    }

    public static void openClaw(BlockPos pos) {
        CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.CLAW_START, pos, 0));
        ClientHooks.open(new ClawScreen(pos));
    }

    public static void openPachinko(BlockPos pos) {
        ClientHooks.open(new ArcadePachinkoScreen(pos));
    }

    public static void openDucks(BlockPos pos) {
        ClientHooks.open(new DuckBetScreen(pos));
    }
}
