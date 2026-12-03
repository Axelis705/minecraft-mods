package com.casino.arcade;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/** Jugador -> servidor en la sala recreativa: la garra (empezar, teclas, bajar), el pachinko (comprar bolitas, lanzar) y apostar a un pato. */
public final class ArcadePacket {
    public static final int CLAW_START = 0;
    public static final int CLAW_INPUT = 1;
    public static final int CLAW_DROP = 2;
    public static final int PACHINKO_BUY = 3;
    /** value = fuerza × 1000. */
    public static final int PACHINKO_FIRE = 4;
    /** value = pato × 1000 + monedas. */
    public static final int DUCK_BET = 5;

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
            case PACHINKO_BUY -> {
                if (a instanceof PachinkoBE pa) {
                    pa.buy(p, m.value);
                }
            }
            case PACHINKO_FIRE -> {
                if (a instanceof PachinkoBE pa) {
                    pa.fire(p, Math.max(0, Math.min(1000, m.value)) / 1000F);
                }
            }
            case DUCK_BET -> {
                if (a instanceof DuckRaceBE d) {
                    d.bet(p, m.value / 1000, m.value % 1000);
                }
            }
            default -> {
            }
        }
    }
}
