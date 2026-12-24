package com.celular.client;

//#if MC < 1.20.2
import com.celular.draft.Temas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
//#endif

import java.util.function.BiConsumer;

/**
 * Solo para el CI (1.20.1, {@code -Dcelular.autotest.solo=laminas}): retrata cada criatura y objeto de Draft! en grande sobre un fondo
 * liso. Con esas fotos, {@code herramientas/cartas_draft.py} hace las imágenes de las cartas de Minecraft. En el juego normal no se usa.
 */
final class Laminas {
    private Laminas() {
    }

    //#if MC < 1.20.2
    private static final class Fondo extends Screen {
        final LivingEntity e;
        final ItemStack st;
        final int color;

        Fondo(LivingEntity e, ItemStack st, int color) {
            super(Component.literal("lamina"));
            this.e = e;
            this.st = st;
            this.color = color;
        }

        @Override
        public boolean isPauseScreen() {
            return true;
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float pt) {
            g.fill(0, 0, width, height, color);
            if (e != null) {
                double grande = Math.max(e.getBbHeight(), e.getBbWidth() * 1.15), k = 1;
                String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
                switch (id) {
                    case "ender_dragon" -> k = 0.95;
                    case "phantom" -> k = 0.32;
                    case "ghast" -> k = 0.46;
                    case "chicken" -> k = 0.52;
                    case "hoglin", "zoglin" -> k = 0.66;
                    case "llama", "witch", "drowned", "warden" -> k = 0.7;
                    case "elder_guardian", "guardian" -> k = 0.62;
                    case "axolotl", "bat", "bee", "silverfish", "spider", "wolf" -> k = 0.55;
                    case "polar_bear", "ravager", "goat" -> k = 0.78;
                    case "wither" -> k = 0.8;
                    default -> k = 0.86;
                }
                int s = (int) (height * 0.92 * k / grande);
                g.pose().pushPose();
                g.pose().translate(0, 0, 400);
                InventoryScreen.renderEntityInInventory(g, width / 2, (int) (height / 2.0 + e.getBbHeight() * s / 2), s, new Quaternionf().rotateZ((float) Math.PI).rotateX(-0.18F),
                        null, e);
                g.pose().popPose();
            } else {
                float s = height * 0.8F / 16F;
                g.pose().pushPose();
                g.pose().translate(width / 2F - 8 * s, height / 2F - 8 * s, 0);
                g.pose().scale(s, s, 1);
                g.renderItem(st, 0, 0);
                g.pose().popPose();
            }
        }
    }

    private static LivingEntity criatura(String id) {
        Minecraft mc = Minecraft.getInstance();
        Entity q = BuiltInRegistries.ENTITY_TYPE.get(new ResourceLocation("minecraft", id)).create(mc.level);
        LivingEntity e = (LivingEntity) q;
        CompoundTag t = new CompoundTag();
        t.putBoolean("IsImmuneToZombification", true);
        t.putBoolean("NoAI", true);
        t.putInt("Size", id.equals("phantom") ? 0 : 1);
        t.putByte("Peek", (byte) 40);
        t.putBoolean("HasLeftHorn", true);
        t.putBoolean("HasRightHorn", true);
        e.readAdditionalSaveData(t);
        ItemStack mano = switch (id) {
            case "skeleton" -> new ItemStack(Items.BOW);
            case "wither_skeleton" -> new ItemStack(Items.STONE_SWORD);
            case "piglin_brute" -> new ItemStack(Items.GOLDEN_AXE);
            case "vindicator" -> new ItemStack(Items.IRON_AXE);
            case "drowned" -> new ItemStack(Items.TRIDENT);
            default -> ItemStack.EMPTY;
        };
        e.setItemSlot(EquipmentSlot.MAINHAND, mano);
        if (e instanceof net.minecraft.world.entity.ambient.Bat b) {
            b.setResting(false);
        }
        if (e instanceof net.minecraft.world.entity.Mob m && !mano.isEmpty() && !id.equals("drowned")) {
            m.setAggressive(true);
        }
        float yaw = 213;
        e.setPos(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        e.yBodyRot = e.yBodyRotO = yaw;
        e.setYRot(yaw);
        e.yRotO = yaw;
        e.yHeadRot = e.yHeadRotO = yaw - 12;
        e.setXRot(0);
        e.xRotO = 0;
        e.tickCount = 14;
        if (e instanceof EnderDragon d) {
            for (double[] p : d.positions) {
                p[0] = yaw - 180;
                p[1] = 0;
            }
            d.posPointer = 0;
            d.flapTime = d.oFlapTime = 0.62F;
        }
        return e;
    }

    /** {@code paso}: (nombre de la foto, qué preparar antes). */
    static void build(BiConsumer<String, Runnable> paso) {
        for (Temas.Carta c : Temas.tema("mobs").cartas()) {
            paso.accept("l_mob_" + c.id() + "_n", () -> Minecraft.getInstance().setScreen(new Fondo(criatura(c.id()), null, 0xFF000000)));
            paso.accept("l_mob_" + c.id() + "_b", () -> {
                Fondo f = (Fondo) Minecraft.getInstance().screen;
                Minecraft.getInstance().setScreen(new Fondo(f.e, null, 0xFFFFFFFF));
            });
        }
        for (Temas.Carta c : Temas.tema("items").cartas()) {
            paso.accept("l_item_" + c.id(), () -> Minecraft.getInstance().setScreen(new Fondo(null, new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(c.objeto()))),
                    0xFFFF00FF)));
        }
    }
    //#else
    //$$ static void build(BiConsumer<String, Runnable> paso) {
    //$$ }
    //#endif
}
