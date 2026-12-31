package dev.lopyluna.slag.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import dev.lopyluna.slag.SlagEmbers;
import dev.lopyluna.slag.content.fluids.MoltenFluid;
import dev.lopyluna.slag.content.fluids.MoltenFluids;
import dev.lopyluna.slag.register.AllFluids;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;

import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Optional;
import java.util.function.IntUnaryOperator;

@SuppressWarnings({"OptionalUsedAsFieldOrParameterType", "NullableProblems"})
@ParametersAreNonnullByDefault
public record MoltenSprites() implements SpriteSource {
    public static final SpriteSourceType TYPE = new SpriteSourceType(MapCodec.unit(new MoltenSprites()));

    private static final int GRAY = 0x9A9A9A;
    private static final ResourceLocation STILL = SlagEmbers.loc("fluid/molten_iron_still");
    private static final ResourceLocation FLOW = SlagEmbers.loc("fluid/molten_iron_flow");
    private static final ResourceLocation BUCKET = SlagEmbers.loc("item/molten_iron_bucket");
    private static final ResourceLocation BUCKET_BASE = SlagEmbers.loc("item/molten_bucket_base");

    @Override
    public void run(ResourceManager manager, Output output) {
        var keys = MaterialTextures.ramp(manager, STILL);
        var bucketKeys = MaterialTextures.ramp(manager, BUCKET);
        var base = MaterialTextures.ramp(manager, BUCKET_BASE);
        if (keys == null || bucketKeys == null || base == null) {
            SlagEmbers.LOGGER.error("Couldn't generate molten fluid textures, the molten iron ones are missing");
            return;
        }
        var filled = bucketKeys.stream().filter(key -> !base.contains(key)).toList();
        var palettes = new ItemPalettes(manager);
        AllFluids.FLUIDS.forEach((name, entry) -> generate(manager, output, palettes, name, MoltenFluids.ALL.getOrDefault(name, MoltenFluid.DEFAULT), (AllFluids.TintableFluidType) entry.getType(), keys, filled));
    }

    private static void generate(ResourceManager manager, Output output, ItemPalettes palettes, String name, MoltenFluid fluid, AllFluids.TintableFluidType type, List<Integer> keys, List<Integer> filled) {
        var id = SlagEmbers.loc(AllFluids.MOLTEN + name);
        var still = made(manager, output, id.withPath(path -> "fluid/" + path + "_still"), fluid.textures().still());
        var flow = made(manager, output, id.withPath(path -> "fluid/" + path + "_flow"), fluid.textures().flow());
        var bucket = made(manager, output, id.withPath(path -> "item/" + path + "_bucket"), fluid.textures().bucket());

        var ramp = still == null ? null : MaterialTextures.ramp(manager, still);
        var animated = true;
        if (still == null || flow == null || bucket == null) {
            if (ramp == null) {
                ramp = palettes.get(fluid.entries());
                if (ramp == null) ramp = palettes.get(fluid.castable(name));
                if (ramp != null) ramp = PaletteHelper.molten(keys.size(), ramp);
            }
            if (ramp == null) {
                ramp = PaletteHelper.shades(fluid.color().orElse(GRAY));
                animated = fluid.color().isPresent() && fluid.entries().isEmpty();
            }
            var colors = PaletteHelper.colorsToGradient(keys.size(), ramp);
            var mapping = MaterialTextures.mapping(MaterialTextures.abgr(keys), MaterialTextures.abgr(colors));
            if (still == null) add(manager, output, id.withPath(path -> "fluid/" + path + "_still"), STILL, mapping, animated);
            if (flow == null) add(manager, output, id.withPath(path -> "fluid/" + path + "_flow"), FLOW, mapping, animated);
            if (bucket == null) add(manager, output, id.withPath(path -> "item/" + path + "_bucket"), BUCKET, MaterialTextures.mapping(MaterialTextures.abgr(filled), MaterialTextures.abgr(filled.stream().map(key -> PaletteHelper.swap(key, keys, colors)).toList())), true);
        }
        if (!fluid.hot()) type.setAlpha(still == null ? palettes.alpha(fluid.entries()) : 0xFF);
        type.setColor(fluid.color().orElse(PaletteHelper.average(ramp == null ? List.of(GRAY) : ramp)));
    }

    private static @Nullable ResourceLocation made(ResourceManager manager, Output output, ResourceLocation id, Optional<ResourceLocation> texture) {
        for (var candidate : texture.map(resourceLocation -> List.of(resourceLocation, id)).orElseGet(() -> List.of(id))) {
            var resource = manager.getResource(TEXTURE_ID_CONVERTER.idToFile(candidate));
            if (resource.isEmpty()) continue;
            output.add(id, resource.get());
            return candidate;
        }
        return null;
    }

    private static void add(ResourceManager manager, Output output, ResourceLocation id, ResourceLocation template, @Nullable IntUnaryOperator mapping, boolean animated) {
        var texture = manager.getResource(TEXTURE_ID_CONVERTER.idToFile(template));
        if (mapping == null || texture.isEmpty()) return;
        output.add(id, loader -> loader.loadSprite(id, texture.get(), (name, size, image, metadata) -> {
            try (image) {
                var mapped = image.mappedCopy(mapping);
                if (animated) return new SpriteContents(name, size, mapped, metadata);
                try (mapped) {
                    var frame = new NativeImage(size.width(), size.height(), false);
                    mapped.copyRect(frame, 0, 0, 0, 0, size.width(), size.height(), false, false);
                    return new SpriteContents(name, size, frame, ResourceMetadata.EMPTY);
                }
            }
        }));
    }

    @Override
    public SpriteSourceType type() {
        return TYPE;
    }
}
