package com.celular;

import com.celular.plat.Ids;
import com.celular.plat.Reg;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

/** Objetos, sonidos y la pestaña del modo creativo. */
public final class CelularReg {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Celular.MODID);
    public static final DeferredRegister<net.minecraft.world.level.block.Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Celular.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Celular.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Celular.MODID);
    public static final DeferredRegister<net.minecraft.world.entity.EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,
            Celular.MODID);

    /** Marca invisible que solo existe en cada cliente: dibuja el haz de las linternas (ver {@code client/Haz}). Nunca se crea en el servidor. */
    public static final RegistryObject<net.minecraft.world.entity.EntityType<HazEntity>> HAZ = ENTITIES.register("haz",
            () -> Reg.entity("haz", net.minecraft.world.entity.EntityType.Builder.<HazEntity>of(HazEntity::new,
                    net.minecraft.world.entity.MobCategory.MISC).sized(0.1F, 0.1F).noSave().noSummon().clientTrackingRange(4)));

    /** Colores de la carcasa (el primero es el celular "normal"). */
    public static final String[] COLORS = {"black", "white", "pink", "blue", "green", "purple", "gold", "red"};
    public static final List<RegistryObject<Item>> PHONES = new ArrayList<>();

    static {
        for (int i = 0; i < COLORS.length; i++) {
            String name = i == 0 ? "phone" : "phone_" + COLORS[i];
            int color = i;
            PHONES.add(ITEMS.register(name, () -> new PhoneItem(Reg.item(name).stacksTo(1), color)));
        }
    }

    /** Audífonos: se ponen en la cabeza. */
    public static final RegistryObject<Item> HEADPHONES = ITEMS.register("headphones", () -> new HeadphonesItem(headphoneProps()));

    private static Item.Properties headphoneProps() {
        //#if MC >= 1.21.2
        //$$ return Reg.item("headphones").stacksTo(1).equippable(net.minecraft.world.entity.EquipmentSlot.HEAD);
        //#else
        return Reg.item("headphones").stacksTo(1);
        //#endif
    }

    /** Bocina Bluetooth (bloque con su objeto). */
    public static final RegistryObject<net.minecraft.world.level.block.Block> SPEAKER = BLOCKS.register("speaker",
            () -> new SpeakerBlock(Reg.block("speaker").strength(1.0F).sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion()
                    .randomTicks().lightLevel(st -> st.getValue(SpeakerBlock.ON) ? 7 : 0)));
    public static final RegistryObject<Item> SPEAKER_ITEM = ITEMS.register("speaker",
            () -> new net.minecraft.world.item.BlockItem(SPEAKER.get(), Reg.blockItem("speaker")));

    /** La luz invisible de la linterna (no tiene objeto). */
    public static final RegistryObject<net.minecraft.world.level.block.Block> FLASH_LIGHT = BLOCKS.register("flash_light",
            () -> new FlashLightBlock(Reg.block("flash_light").noCollission().replaceable().noLootTable().randomTicks()
                    .lightLevel(st -> st.getValue(FlashLightBlock.NIVEL)), 15));
    /** La luz suave de la linterna, unos pasos delante de quien alumbra. */
    public static final RegistryObject<net.minecraft.world.level.block.Block> FLASH_GLOW = BLOCKS.register("flash_glow",
            () -> new FlashLightBlock(Reg.block("flash_glow").noCollission().replaceable().noLootTable().randomTicks()
                    .lightLevel(st -> st.getValue(FlashLightBlock.NIVEL)), 10));

    public static final RegistryObject<SoundEvent> SHUTTER = sound("shutter");
    public static final RegistryObject<SoundEvent> RINGTONE = sound("ringtone");
    public static final RegistryObject<SoundEvent> RINGBACK = sound("ringback");
    public static final RegistryObject<SoundEvent> NOTIFY = sound("notify");
    public static final RegistryObject<SoundEvent> LIKE = sound("like");
    public static final RegistryObject<SoundEvent> HANGUP = sound("hangup");
    public static final RegistryObject<SoundEvent> TAP = sound("tap");
    public static final RegistryObject<SoundEvent> UNLOCK = sound("unlock");
    public static final RegistryObject<SoundEvent> FLASH_ON = sound("flash_on");
    public static final RegistryObject<SoundEvent> FLASH_OFF = sound("flash_off");
    /** Botonera de DJ del Jam: bocina, scratch, aplausos y bajo. */
    public static final List<RegistryObject<SoundEvent>> DJ = List.of(sound("dj_horn"), sound("dj_scratch"), sound("dj_claps"), sound("dj_drop"));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () ->
            //#if FABRIC
            //$$ net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup.builder()
            //#else
            CreativeModeTab.builder()
            //#endif
            .title(Component.translatable("itemGroup.celular"))
            .icon(() -> new ItemStack(PHONES.get(0).get()))
            .displayItems((params, out) -> {
                for (var p : PHONES) {
                    out.accept(p.get());
                }
                out.accept(HEADPHONES.get());
                out.accept(SPEAKER_ITEM.get());
            })
            .build());

    private CelularReg() {
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Ids.mod(name)));
    }

    /** ¿Lleva un celular en el inventario (o en la mano)? Devuelve el color de la carcasa o -1. */
    public static int phoneColor(net.minecraft.world.entity.player.Player p) {
        for (ItemStack s : com.celular.plat.Plat.mainAndOffhand(p.getInventory())) {
            if (s.getItem() instanceof PhoneItem ph) {
                return ph.color;
            }
        }
        return Bolsillo.de(p).getItem() instanceof PhoneItem ph ? ph.color : -1;
    }
}
