package dev.lopyluna.slag.content.fluids;

import dev.lopyluna.slag.SlagEmbers;
import dev.lopyluna.slag.content.utils.SlagFolder;
import dev.lopyluna.slag.register.AllFluids;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.event.AddPackFindersEvent;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

@SuppressWarnings("NullableProblems")
public class MoltenFluids {
    public static final Map<String, MoltenFluid> ALL = SlagFolder.load("fluids", "molten fluid", MoltenFluid.CODEC, MoltenFluid::loaded);

    public static List<MoltenFluid.Entry> entries(Fluid fluid) {
        var tag = AllFluids.commonTag(fluid);
        return tag == null ? List.of() : ALL.getOrDefault(tag.location().getPath().substring("molten/".length()), MoltenFluid.DEFAULT).entries();
    }

    public static @Nullable String find(String name) {
        if (ALL.containsKey(name)) return name;
        return ALL.entrySet().stream().filter(entry -> entry.getValue().aliases().contains(name)).map(Map.Entry::getKey).findFirst().orElse(null);
    }

    public static @Nullable String find(ResourceLocation id) {
        for (var entry : ALL.entrySet()) if (entry.getValue().fluids().stream().anyMatch(other -> other.fluid().equals(id))) return entry.getKey();
        return find(id.getPath().replaceFirst("^(still_)?molten[_/]", ""));
    }

    public static void addPacks(AddPackFindersEvent event) {
        event.addRepositorySource(packs -> {
            packs.accept(pack("generated", "Slag n' Embers Generated", GeneratedPack::new, Pack.Position.BOTTOM));
            packs.accept(pack("folder", "Slag n' Embers Folder", location -> new PathPackResources(location, SlagFolder.PATH), Pack.Position.TOP));
        });
    }

    private static Pack pack(String id, String title, Function<PackLocationInfo, PackResources> resources, Pack.Position position) {
        var location = new PackLocationInfo(SlagEmbers.MOD_ID + "/" + id, Component.literal(title), PackSource.BUILT_IN, Optional.empty());
        var supplier = new Pack.ResourcesSupplier() {
            @Override public PackResources openPrimary(PackLocationInfo info) { return resources.apply(info); }
            @Override public PackResources openFull(PackLocationInfo info, Pack.Metadata metadata) { return resources.apply(info); }
        };
        return new Pack(location, supplier, new Pack.Metadata(Component.literal(title), PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of(), true), new PackSelectionConfig(true, position, false));
    }
}
