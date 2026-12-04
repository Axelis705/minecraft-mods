package com.casino.arcade;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** Jugador -> servidor en la sala recreativa: la garra (empezar, teclas, bajar), el empuja-monedas y apostar a un pato. */
public final class ArcadePacket {
    public static final int CLAW_START = 0;
    public static final int CLAW_INPUT = 1;
    public static final int CLAW_DROP = 2;
    /** value = pato × 1000 + monedas. */
    public static final int DUCK_BET = 5;
    /** Canasta: empezar; puntería y carga (para los brazos); lanzar. value = puntería (0 a 2000) × 1001 + fuerza (0 a 1000). */
    public static final int HOOP_START = 6;
    public static final int HOOP_AIM = 7;
    public static final int HOOP_SHOOT = 8;
    /** Topo: empezar; dónde está el mazo (x × 1001 + z, de 0 a 1000); golpe (value = agujero, 9 = entre agujeros). */
    public static final int MOLE_START = 9;
    public static final int MOLE_AIM = 10;
    public static final int MOLE_WHACK = 11;
    /** Skee-Ball: empezar; puntería y cuánto jala; rodar (value = puntería (0 a 2000) × 1001 + fuerza (0 a 1000)). */
    public static final int SKEE_START = 12;
    public static final int SKEE_AIM = 13;
    public static final int SKEE_ROLL = 14;

    public final int action;
    public final BlockPos pos;
    public final int value;

    public ArcadePacket(int action, BlockPos pos, int value) {
        this.action = action;
        this.pos = pos;
        this.value = value;
    }

    public static void encode(ArcadePacket m, FriendlyByteBuf b) {
        b.writeVarInt(m.action);
        b.writeBlockPos(m.pos);
        b.writeVarInt(m.value);
    }

    public static ArcadePacket decode(FriendlyByteBuf b) {
        return new ArcadePacket(b.readVarInt(), b.readBlockPos(), b.readVarInt());
    }

    public static void handle(ArcadePacket m, ServerPlayer p) {
        if (p == null || !p.level().isLoaded(m.pos)) {
            return;
        }
        var be = p.level().getBlockEntity(m.pos);
        if (!(be instanceof ArcadeBE a) || !a.near(p, 8)) {
            return;
        }
        switch (m.action) {
            case CLAW_START -> {
                if (a instanceof ClawBE c) {
                    c.start(p);
                }
            }
            case CLAW_INPUT -> {
                if (a instanceof ClawBE c) {
                    c.input(p, m.value);
                }
            }
            case CLAW_DROP -> {
                if (a instanceof ClawBE c) {
                    c.dropClaw(p);
                }
            }
            case DUCK_BET -> {
                if (a instanceof DuckRaceBE d) {
                    d.bet(p, m.value / 1000, m.value % 1000);
                }
            }
            case HOOP_START -> {
                if (a instanceof HoopBE h) {
                    h.start(p);
                }
            }
            case HOOP_AIM -> {
                if (a instanceof HoopBE h) {
                    h.input(p, m.value);
                }
            }
            case HOOP_SHOOT -> {
                if (a instanceof HoopBE h) {
                    h.shoot(p, m.value);
                }
            }
            case MOLE_START -> {
                if (a instanceof MoleBE mo) {
                    mo.start(p);
                }
            }
            case MOLE_AIM -> {
                if (a instanceof MoleBE mo) {
                    mo.input(p, m.value);
                }
            }
            case MOLE_WHACK -> {
                if (a instanceof MoleBE mo) {
                    mo.whack(p, m.value);
                }
            }
            case SKEE_START -> {
                if (a instanceof SkeeBE sk) {
                    sk.start(p);
                }
            }
            case SKEE_AIM -> {
                if (a instanceof SkeeBE sk) {
                    sk.input(p, m.value);
                }
            }
            case SKEE_ROLL -> {
                if (a instanceof SkeeBE sk) {
                    sk.roll(p, m.value);
                }
            }
            default -> {
            }
        }
    }
}
