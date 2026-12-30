package ru.astral.arms;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import ru.astral.arms.entity.DirtBolt;
import ru.astral.arms.entity.HolyPike;
import ru.astral.arms.entity.LightDrone;
import ru.astral.arms.entity.ShadowClone;
import ru.astral.arms.entity.SpaceRift;
import ru.astral.arms.entity.ThrownTrident;
import ru.astral.arms.item.EclipseTetherItem;
import ru.astral.arms.item.HeadbandItem;
import ru.astral.arms.item.TailGemItem;
import ru.astral.arms.item.LagonserItem;
import ru.astral.arms.item.ShiftGlassItem;
import ru.astral.arms.item.SpaceBladeItem;
import ru.astral.arms.item.StormRifleItem;

@Mod(AstralArms.ID)
public class AstralArms {
    public static final String ID = "astralarms";

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final RegistryObject<Item> SPACE_BLADE = ITEMS.register("space_blade", SpaceBladeItem::new);
    public static final RegistryObject<Item> STORM_RIFLE = ITEMS.register("storm_rifle", StormRifleItem::new);
    public static final RegistryObject<Item> LAGONSER = ITEMS.register("lagonser", LagonserItem::new);
    public static final RegistryObject<Item> TETHER = ITEMS.register("eclipse_tether", EclipseTetherItem::new);
    public static final RegistryObject<Item> GLASS = ITEMS.register("shift_glass", ShiftGlassItem::new);
    public static final RegistryObject<Item> HEADBAND = ITEMS.register("shinobi_headband", HeadbandItem::new);
    public static final RegistryObject<Item> TAIL_GEM = ITEMS.register("tail_gem", TailGemItem::new);
    public static final RegistryObject<Item> CORE_MODEL = prop("tether_core");
    public static final RegistryObject<Item> LINK_MODEL = prop("tether_link");
    public static final RegistryObject<Item> ORB_MODEL = prop("water_orb");
    public static final RegistryObject<Item> SHARD_MODEL = prop("sand_shard");
    /* Hidden items: only used to draw the drone and the pike with their 3D models. */
    public static final RegistryObject<Item> DRONE_MODEL = ITEMS.register("light_drone", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PIKE_MODEL = ITEMS.register("holy_pike", () -> new Item(new Item.Properties()));

    public static final RegistryObject<EntityType<SpaceRift>> RIFT = entity("space_rift", SpaceRift::new, 0.5f, 0.5f);
    public static final RegistryObject<EntityType<DirtBolt>> BOLT = entity("dirt_bolt", DirtBolt::new, 0.35f, 0.35f);
    public static final RegistryObject<EntityType<LightDrone>> DRONE = entity("light_drone", LightDrone::new, 0.7f, 0.5f);
    public static final RegistryObject<EntityType<HolyPike>> PIKE = entity("holy_pike", HolyPike::new, 0.4f, 0.4f);

    public static final RegistryObject<EntityType<ThrownTrident>> TRIDENT = entity("thrown_lagonser", ThrownTrident::new, 0.6f, 0.6f);
    public static final RegistryObject<EntityType<ShadowClone>> CLONE = entity("shadow_clone", ShadowClone::new, 0.6f, 1.8f);
    public static final RegistryObject<SoundEvent> S_WATERFALL = sound("waterfall");
    public static final RegistryObject<SoundEvent> S_THROW = sound("trident_throw");
    public static final RegistryObject<SoundEvent> S_CHAIN = sound("chain");
    public static final RegistryObject<SoundEvent> S_BURST = sound("grav_burst");
    public static final RegistryObject<SoundEvent> S_SAND = sound("sand");
    public static final RegistryObject<SoundEvent> S_FLIP = sound("glass_flip");
    public static final RegistryObject<SoundEvent> S_TIME_STOP = sound("time_stop");
    public static final RegistryObject<SoundEvent> S_TIME_RESUME = sound("time_resume");
    public static final RegistryObject<SoundEvent> S_SLASH = sound("slash");
    public static final RegistryObject<SoundEvent> S_SPACE_CUT = sound("space_cut");
    public static final RegistryObject<SoundEvent> S_SHOT = sound("rifle_shot");
    public static final RegistryObject<SoundEvent> S_MARK = sound("mark");
    public static final RegistryObject<SoundEvent> S_CHARM = sound("charm");
    public static final RegistryObject<SoundEvent> S_BEAM = sound("holy_beam");

    public static final RegistryObject<SimpleParticleType> P_GEAR = PARTICLES.register("gear", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> P_SLASH = PARTICLES.register("air_slash", () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> P_FLAME = PARTICLES.register("black_flame", () -> new SimpleParticleType(true));

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.astralarms"))
                .icon(() -> new ItemStack(SPACE_BLADE.get()))
                .displayItems((params, out) -> {
                    out.accept(SPACE_BLADE.get());
                    out.accept(STORM_RIFLE.get());
                    out.accept(LAGONSER.get());
                    out.accept(TETHER.get());
                    out.accept(GLASS.get());
                    out.accept(HEADBAND.get());
                    out.accept(TAIL_GEM.get());
                }).build());
    }

    private static RegistryObject<Item> prop(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties()));
    }

    private static <T extends Entity> RegistryObject<EntityType<T>> entity(String name, EntityType.EntityFactory<T> f, float w, float h) {
        return ENTITIES.register(name, () -> EntityType.Builder.of(f, MobCategory.MISC)
                .sized(w, h).clientTrackingRange(10).updateInterval(1).noSave().build(name));
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, name)));
    }

    public AstralArms() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        ENTITIES.register(bus);
        SOUNDS.register(bus);
        PARTICLES.register(bus);
        TABS.register(bus);
        bus.addListener((net.minecraftforge.event.entity.EntityAttributeCreationEvent e) ->
                e.put(CLONE.get(), ShadowClone.attributes().build()));
        Net.init();
    }
}
