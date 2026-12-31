package dev.lopyluna.slag.register;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.tterrag.registrate.builders.FluidBuilder;
import com.tterrag.registrate.providers.ProviderType;
import com.tterrag.registrate.util.entry.FluidEntry;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;
import dev.lopyluna.slag.SlagEmbers;
import dev.lopyluna.slag.content.fluids.MoltenFluid;
import dev.lopyluna.slag.content.fluids.MoltenFluids;
import dev.lopyluna.slag.content.utils.Registration;
import net.createmod.catnip.theme.Color;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.DispenseFluidContainer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import org.joml.Vector3f;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static dev.lopyluna.slag.SlagEmbers.REG;

@SuppressWarnings("unused")
public class AllFluids {
    public static final String MOLTEN = "molten_";
    public static final Map<String, FluidEntry<LavaLikeFluid.Flowing>> FLUIDS = new LinkedHashMap<>();
    public static List<FluidEntry<LavaLikeFluid.Flowing>> HIDDEN = List.of();

    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_OBSIDIAN = molten("obsidian");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_AMETHYST = molten("amethyst");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_COPPER = molten("copper");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_DEBRIS = molten("debris");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_DIAMOND = molten("diamond");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_ECHO = molten("echo");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_EMERALD = molten("emerald");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_GLOWSTONE = molten("glowstone");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_GOLD = molten("gold");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_IRON = molten("iron");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_LAPIS = molten("lapis");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_NETHERITE = molten("netherite");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_PRISMARINE = molten("prismarine");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_QUARTZ = molten("quartz");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_REDSTONE = molten("redstone");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_ROSE_GOLD = molten("rose_gold");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_ALUMINIUM = molten("aluminium");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_BRASS = molten("brass");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_BRONZE = molten("bronze");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_CAST_IRON = molten("cast_iron");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_ELECTRUM = molten("electrum");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_INVAR = molten("invar");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_LEAD = molten("lead");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_NICKEL = molten("nickel");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_OSMIUM = molten("osmium");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_PLATINUM = molten("platinum");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_ROSE_QUARTZ = molten("rose_quartz");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_SILVER = molten("silver");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_STEEL = molten("steel");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_TIN = molten("tin");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_TUNGSTEN = molten("tungsten");
    public static final FluidEntry<LavaLikeFluid.Flowing> MOLTEN_ZINC = molten("zinc");

    public static FluidEntry<LavaLikeFluid.Flowing> molten(String name) {
        var entry = FLUIDS.get(name);
        if (entry == null) FLUIDS.put(name, entry = newMoltenFluid(REG, MOLTEN + name, MoltenFluids.ALL.getOrDefault(name, MoltenFluid.DEFAULT)).register());
        return entry;
    }

    public static FluidBuilder<LavaLikeFluid.Flowing, Registration> newMoltenFluid(Registration reg, String id, MoltenFluid fluid) {
        var hot = fluid.hot();
        return reg.fluid(id, SlagEmbers.loc("fluid/" + id + "_still"), SlagEmbers.loc("fluid/" + id + "_flow"), TintableFluidType.create(fluid.color().orElse(0x808080), () -> hot ? 0.025f : 0.1f), LavaLikeFluid.Flowing::new)
                .setData(ProviderType.LANG, NonNullBiConsumer.noop())
                .renderType(() -> hot ? RenderType::solid : RenderType::translucent)
                .properties(b -> b
                        .lightLevel(fluid.light())
                        .viscosity(hot ? 6000 : 2000)
                        .density(hot ? 1600 : 1100)
                        .temperature(fluid.temperature())
                        .canSwim(!hot)
                        .canDrown(!hot)
                        .canExtinguish(!hot)
                        .supportsBoating(!hot)
                        .fallDistanceModifier(hot ? 0.5f : 0f)
                        .pathType(hot ? PathType.LAVA : PathType.WATER)
                        .sound(SoundActions.BUCKET_FILL, hot ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL)
                        .sound(SoundActions.BUCKET_EMPTY, hot ? SoundEvents.BUCKET_EMPTY_LAVA : SoundEvents.BUCKET_EMPTY)
                ).fluidProperties(p -> p.levelDecreasePerBlock(hot ? 2 : 1)
                        .tickRate(hot ? 10 : 5)
                        .slopeFindDistance(hot ? 3 : 4)
                        .explosionResistance(100f))
                .source(LavaLikeFluid.Source::new)
                .bucket()
                .onRegister(bucket -> DispenserBlock.registerBehavior(bucket, DispenseFluidContainer.getInstance()))
                .setData(ProviderType.LANG, NonNullBiConsumer.noop())
                .model(NonNullBiConsumer.noop())
                .build()
                .block()
                .setData(ProviderType.LANG, NonNullBiConsumer.noop())
                .blockstate(NonNullBiConsumer.noop())
                .build();
    }

    public static @Nullable TagKey<Fluid> commonTag(Fluid fluid) {
        var id = BuiltInRegistries.FLUID.getKey(fluid instanceof FlowingFluid flowing ? flowing.getSource() : fluid);
        if (!id.getNamespace().equals(SlagEmbers.MOD_ID) || !id.getPath().startsWith(MOLTEN)) return null;
        return AllTags.fluidC("molten/" + id.getPath().substring(MOLTEN.length()));
    }

    public static List<FluidEntry<LavaLikeFluid.Flowing>> updateHidden() {
        return HIDDEN = FLUIDS.entrySet().stream().filter(e -> !MoltenFluids.ALL.getOrDefault(e.getKey(), MoltenFluid.DEFAULT).present(e.getKey())).map(Map.Entry::getValue).toList();
    }

    public static void register() {
        MoltenFluids.ALL.keySet().forEach(AllFluids::molten);
    }


    public static FluidBuilder<BaseFlowingFluid.Flowing, Registration> standardFluid(Registration reg, String name, FluidBuilder.FluidTypeFactory typeFactory) {
        return reg.fluid(name, SlagEmbers.loc("fluid/" + name + "_still"), SlagEmbers.loc("fluid/" + name + "_flow"), typeFactory);
    }

    @ParametersAreNonnullByDefault
    public abstract static class LavaLikeFluid extends BaseFlowingFluid {
        protected LavaLikeFluid(Properties properties) {
            super(properties);
        }

        private boolean hot() {
            return getFluidType().getTemperature() >= 1000;
        }

        public void animateTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
            if (!hot()) return;
            var above = pos.above();
            if (level.getBlockState(above).isAir() && !level.getBlockState(above).isSolidRender(level, above)) {
                if (random.nextInt(100) == 0) {
                    double d0 = (double)pos.getX() + random.nextDouble(), d1 = (double)pos.getY() + (double)1.0F, d2 = (double)pos.getZ() + random.nextDouble();
                    level.playLocalSound(d0, d1, d2, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.2F + random.nextFloat() * 0.2F, 0.9F + random.nextFloat() * 0.15F, false);
                }
                if (random.nextInt(200) == 0) level.playLocalSound(pos.getX(), pos.getY(), pos.getZ(), SoundEvents.LAVA_AMBIENT, SoundSource.BLOCKS, 0.2F + random.nextFloat() * 0.2F, 0.9F + random.nextFloat() * 0.15F, false);
            }
        }

        @SuppressWarnings("deprecation")
        public void randomTick(Level level, BlockPos pos, FluidState state, RandomSource random) {
            if (hot() && level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) {
                int i = random.nextInt(3);
                if (i > 0) {
                    var relPos = pos;
                    for (int j = 0; j < i; ++j) {
                        relPos = relPos.offset(random.nextInt(3) - 1, 1, random.nextInt(3) - 1);
                        if (!level.isLoaded(relPos)) return;

                        var relState = level.getBlockState(relPos);
                        if (relState.isAir()) {
                            if (hasFlammableNeighbours(level, relPos)) {
                                level.setBlockAndUpdate(relPos, EventHooks.fireFluidPlaceBlockEvent(level, relPos, pos, BaseFireBlock.getState(level, relPos)));
                                return;
                            }
                        } else if (relState.blocksMotion()) return;
                    }
                } else for (int k = 0; k < 3; ++k) {
                    var offset = pos.offset(random.nextInt(3) - 1, 0, random.nextInt(3) - 1);
                    if (!level.isLoaded(offset)) return;
                    if (level.isEmptyBlock(offset.above()) && isFlammable(level, offset, Direction.UP)) level.setBlockAndUpdate(offset.above(), EventHooks.fireFluidPlaceBlockEvent(level, offset.above(), pos, BaseFireBlock.getState(level, offset)));
                }
            }
        }

        private boolean hasFlammableNeighbours(LevelReader level, BlockPos pos) {
            for (var dir : Direction.values()) if (isFlammable(level, pos.relative(dir), dir.getOpposite())) return true;
            return false;
        }

        @SuppressWarnings("deprecation")
        private boolean isFlammable(LevelReader pLevel, BlockPos pPos, Direction pFace) {
            if (pPos.getY() >= pLevel.getMinBuildHeight() && pPos.getY() < pLevel.getMaxBuildHeight() && !pLevel.hasChunkAt(pPos)) return false;
            var state = pLevel.getBlockState(pPos);
            return state.ignitedByLava() && state.isFlammable(pLevel, pPos, pFace);
        }

        protected void beforeDestroyingBlock(LevelAccessor level, BlockPos pos, BlockState state) {
            if (hot()) fizz(level, pos);
            else super.beforeDestroyingBlock(level, pos, state);
        }

        private void fizz(LevelAccessor level, BlockPos pos) {
            level.levelEvent(1501, pos, 0);
        }

        @Override
        protected boolean isRandomlyTicking() {
            return true;
        }

        public static class Flowing extends LavaLikeFluid {
            protected Flowing(Properties properties) { super(properties); this.registerDefaultState(this.getStateDefinition().any().setValue(LEVEL, 7)); }
            @Override protected void createFluidStateDefinition(StateDefinition.Builder<Fluid, FluidState> builder) { super.createFluidStateDefinition(builder); builder.add(LEVEL); }
            @Override public boolean isSource(FluidState fluidState) { return false; }
            @Override public int getAmount(FluidState fluidState) { return fluidState.getValue(LEVEL); }
        }
        public static class Source extends LavaLikeFluid {
            protected Source(Properties properties) { super(properties); }
            @Override public boolean isSource(FluidState fluidState) { return true; }
            @Override public int getAmount(FluidState fluidState) { return 8; }
        }
    }

    @ParametersAreNonnullByDefault
    public static class TintableFluidType extends AllFluids.TintedFluidType {
        private Vector3f fogColor;
        private Supplier<Float> fogDistance;
        private int alpha = 0xFF;

        public static FluidBuilder.FluidTypeFactory create(int fogColor, Supplier<Float> fogDistance) {
            return (p, s, f) -> {
                var fluidType = new TintableFluidType(p, s, f);
                fluidType.setColor(fogColor);
                fluidType.fogDistance = fogDistance;
                return fluidType;
            };
        }

        public void setColor(int color) {
            fogColor = new Color(color, false).asVectorF();
        }

        public void setAlpha(int alpha) {
            this.alpha = alpha;
        }

        private TintableFluidType(Properties properties, ResourceLocation stillTexture, ResourceLocation flowingTexture) { super(properties, stillTexture, flowingTexture); }


        @Override protected int getTintColor(FluidStack stack) {
            return alpha << 24 | 0x00ffffff;
        }
        @Override public int getTintColor(FluidState state, BlockAndTintGetter world, BlockPos pos) {
            return alpha << 24 | 0x00ffffff;
        }
        @Override protected Vector3f getCustomFogColor() {
            return fogColor;
        }
        @Override protected float getFogDistanceModifier() {
            return fogDistance.get();
        }

    }


    @SuppressWarnings("removal")
    @ParametersAreNonnullByDefault
    public static abstract class TintedFluidType extends FluidType {

        protected static final int NO_TINT = 0xffffffff;
        private final ResourceLocation stillTexture;
        private final ResourceLocation flowingTexture;

        public TintedFluidType(Properties properties, ResourceLocation stillTexture, ResourceLocation flowingTexture) {
            super(properties);
            this.stillTexture = stillTexture;
            this.flowingTexture = flowingTexture;
        }

        @Override
        public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
            consumer.accept(new IClientFluidTypeExtensions() {
                @Override public @Nonnull ResourceLocation getStillTexture() { return stillTexture; }
                @Override public @Nonnull ResourceLocation getFlowingTexture() { return flowingTexture; }
                @Override public int getTintColor(FluidStack stack) { return TintedFluidType.this.getTintColor(stack); }
                @Override public int getTintColor(FluidState state, BlockAndTintGetter getter, BlockPos pos) { return TintedFluidType.this.getTintColor(state, getter, pos); }

                @Override
                public @Nonnull Vector3f modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance, float darkenWorldAmount, Vector3f fluidFogColor) {
                    var customFogColor = TintedFluidType.this.getCustomFogColor();
                    return customFogColor == null ? fluidFogColor : customFogColor;
                }

                @Override
                public void modifyFogRender(Camera camera, FogRenderer.FogMode mode, float renderDistance, float partialTick, float nearDistance, float farDistance, FogShape shape) {
                    float modifier = TintedFluidType.this.getFogDistanceModifier();
                    float baseWaterFog = 96.0f;
                    if (modifier != 1f) {
                        RenderSystem.setShaderFogShape(FogShape.CYLINDER);
                        RenderSystem.setShaderFogStart(-8);
                        RenderSystem.setShaderFogEnd(baseWaterFog * modifier);
                    }
                }
            });
        }
        protected abstract int getTintColor(FluidStack stack);
        protected abstract int getTintColor(FluidState state, BlockAndTintGetter getter, BlockPos pos);
        protected Vector3f getCustomFogColor() {
            return null;
        }
        protected float getFogDistanceModifier() {
            return 1f;
        }
    }
}
