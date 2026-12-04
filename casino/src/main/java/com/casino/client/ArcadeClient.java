package com.casino.client;

import com.casino.arcade.ArcadePacket;
import com.casino.net.CasinoNet;
import net.minecraft.core.BlockPos;

/** Lo del cliente para la sala recreativa: abrir las pantallas de la garra y la carrera de patos. */
public final class ArcadeClient {
    private ArcadeClient() {
    }

    public static void openClaw(BlockPos pos) {
        CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.CLAW_START, pos, 0));
        ClientHooks.open(new ClawScreen(pos));
    }

    public static void openHoop(BlockPos pos) {
        CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.HOOP_START, pos, 0));
        ClientHooks.open(new HoopScreen(pos));
    }

    public static void openMole(BlockPos pos) {
        CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.MOLE_START, pos, 0));
        ClientHooks.open(new MoleScreen(pos));
    }

    public static void openSkee(BlockPos pos) {
        CasinoNet.sendToServer(new ArcadePacket(ArcadePacket.SKEE_START, pos, 0));
        ClientHooks.open(new SkeeScreen(pos));
    }

    public static void openDucks(BlockPos pos) {
        ClientHooks.open(new DuckBetScreen(pos));
    }
}
