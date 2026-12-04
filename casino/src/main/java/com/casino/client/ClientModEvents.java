package com.casino.client;

import com.casino.Casino;
import com.casino.registry.ModBlockEntities;
import com.casino.registry.ModEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
//#if MC >= 1.20.5
//$$ import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
//#else
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
//#endif
import com.casino.plat.Ids;
import com.casino.plat.client.G;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Casino.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    private ClientModEvents() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(ModBlockEntities.LUCKY_WHEEL.get(), LuckyWheelRenderer::new);
        e.registerBlockEntityRenderer(ModBlockEntities.PLINKO.get(), PlinkoRenderer::new);
        e.registerBlockEntityRenderer(ModBlockEntities.SLOT.get(), SlotRenderer::new);
        e.registerBlockEntityRenderer(ModBlockEntities.BLACKJACK.get(), BlackjackRenderer::new);
        e.registerBlockEntityRenderer(ModBlockEntities.POKER.get(), PokerRenderer::new);
        e.registerBlockEntityRenderer(ModBlockEntities.ROULETTE.get(), RouletteRenderer::new);
        e.registerBlockEntityRenderer(com.casino.diamond.DiamondReg.SHOP_BE.get(), PrizeShopRenderer::new);
        e.registerBlockEntityRenderer(com.casino.diamond.DiamondReg.RACE_BE.get(), RaceScreenRenderer::new);
        e.registerBlockEntityRenderer(com.casino.diamond.DiamondReg.RECORD_BE.get(), RecordScreenRenderer::new);
        e.registerBlockEntityRenderer(com.casino.heist.HeistReg.CAMERA_BE.get(), HeistRenderers.Camera::new);
        e.registerBlockEntityRenderer(com.casino.heist.HeistReg.LASER_BE.get(), HeistRenderers.Laser::new);
        e.registerBlockEntityRenderer(com.casino.heist.HeistReg.VAULT_BE.get(), HeistRenderers.VaultDoor::new);
        e.registerBlockEntityRenderer(com.casino.west.WestReg.DOOR_BE.get(), WestRenderers.Door::new);
        e.registerBlockEntityRenderer(com.casino.west.WestReg.GATE_BE.get(), WestRenderers.Door::new);
        e.registerBlockEntityRenderer(com.casino.west.WestReg.PIANO_BE.get(), WestRenderers.Piano::new);
        e.registerBlockEntityRenderer(com.casino.west.WestReg.BULL_BE.get(), WestRenderers.Bull::new);
        e.registerBlockEntityRenderer(com.casino.west.WestReg.GALLERY_BE.get(), WestRenderers.Gallery::new);
        e.registerBlockEntityRenderer(com.casino.west.WestReg.DUEL_BE.get(), WestRenderers.Duel::new);
        e.registerBlockEntityRenderer(com.casino.west.WestReg.DICE_BE.get(), WestRenderers.Dice::new);
        e.registerBlockEntityRenderer(com.casino.west.WestReg.ARM_BE.get(), WestRenderers.Arm::new);
        e.registerEntityRenderer(com.casino.west.WestReg.BULL_RIDE.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        e.registerBlockEntityRenderer(com.casino.arcade.ArcadeReg.CLAW_BE.get(), ArcadeRenderers.Claw::new);
        e.registerBlockEntityRenderer(com.casino.arcade.ArcadeReg.PUSHER_BE.get(), ArcadeRenderers.Pusher::new);
        e.registerBlockEntityRenderer(com.casino.arcade.ArcadeReg.DUCKS_BE.get(), ArcadeRenderers.Ducks::new);
        e.registerBlockEntityRenderer(com.casino.arcade.ArcadeReg.HOOP_BE.get(), ArcadeRenderers.Hoop::new);
        e.registerBlockEntityRenderer(com.casino.arcade.ArcadeReg.MOLE_BE.get(), ArcadeRenderers.Mole::new);
        e.registerBlockEntityRenderer(com.casino.arcade.ArcadeReg.SKEE_BE.get(), ArcadeRenderers.Skee::new);
        ArcadeAutoTest.start();
        ClawView.initPose();
        e.registerEntityRenderer(ModEntities.DEALER.get(), DealerRenderer::new);
        e.registerEntityRenderer(com.casino.registry.ModDecor.SEAT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
    }

    @SubscribeEvent
    public static void onKeys(net.minecraftforge.client.event.RegisterKeyMappingsEvent e) {
        e.register(RaceClient.BET);
        e.register(MemberHud.TOGGLE);
        e.register(HeistHud.HELP);
    }

    //#if MC >= 1.20.5
    //$$ @SubscribeEvent
    //$$ public static void onOverlays(AddGuiOverlayLayersEvent e) {
    //$$     e.getLayeredDraw().add(Ids.casino("win_banner"), (gg, delta) -> {
    //$$         MemberHud.render(new G(gg), gg.guiWidth(), gg.guiHeight());
    //$$         HeistHud.render(new G(gg), gg.guiWidth(), gg.guiHeight());
    //$$         RaceHud.render(new G(gg), gg.guiWidth(), gg.guiHeight());
    //$$         WestHud.render(new G(gg), gg.guiWidth(), gg.guiHeight());
    //$$         WinBanner.render(new G(gg), gg.guiWidth(), gg.guiHeight());
    //$$     });
    //$$ }
    //#else
    @SubscribeEvent
    public static void onOverlays(RegisterGuiOverlaysEvent e) {
        e.registerAboveAll("win_banner", (gui, gg, pt, w, h) -> {
            MemberHud.render(new G(gg), w, h);
            HeistHud.render(new G(gg), w, h);
            RaceHud.render(new G(gg), w, h);
            WestHud.render(new G(gg), w, h);
            WinBanner.render(new G(gg), w, h);
        });
    }
    //#endif
}
