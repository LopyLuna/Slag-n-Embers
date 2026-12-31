package dev.lopyluna.slag.content.utils;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import dev.lopyluna.slag.SlagEmbers;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.data.loading.DatagenModLoader;
import net.neoforged.neoforgespi.language.IModFileInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

public class SlagFolder {
    public static final Path PATH = FMLPaths.GAMEDIR.get().resolve(SlagEmbers.MOD_ID);

    public static <T> Map<String, T> load(String name, String kind, Codec<T> codec, Predicate<T> loaded) {
        var all = new TreeMap<String, T>();
        var files = ModList.get().getModFiles().stream().map(IModFileInfo::getFile).toList();
        var own = ModList.get().getModFileById(SlagEmbers.MOD_ID).getFile();
        read(all, own.findResource(SlagEmbers.MOD_ID, name), SlagEmbers.MOD_ID, kind, codec, loaded);
        for (var file : files) if (file != own) read(all, file.findResource(SlagEmbers.MOD_ID, name), file.getFileName(), kind, codec, loaded);
        if (!DatagenModLoader.isRunningDataGen()) {
            var folder = PATH.resolve(name);
            try { Files.createDirectories(folder); }
            catch (IOException e) { SlagEmbers.LOGGER.error("Couldn't create {}", folder, e); }
            read(all, folder, "the " + SlagEmbers.MOD_ID + " folder", kind, codec, loaded);
        }
        SlagEmbers.LOGGER.info("Loaded {} {}s", all.size(), kind);
        return all;
    }

    private static <T> void read(Map<String, T> all, Path folder, String source, String kind, Codec<T> codec, Predicate<T> loaded) {
        if (!Files.isDirectory(folder)) return;
        try (var files = Files.list(folder)) {
            files.filter(file -> file.getFileName().toString().endsWith(".json")).sorted().forEach(file -> {
                var name = file.getFileName().toString().replace(".json", "");
                if (!name.matches("[a-z0-9_]+")) {
                    SlagEmbers.LOGGER.error("Skipped {} {} from {}, the file name can only have a-z, 0-9 and _", kind, name, source);
                    return;
                }
                try (var reader = Files.newBufferedReader(file)) {
                    var value = codec.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
                    if (loaded.test(value)) all.put(name, value);
                } catch (Exception e) {
                    SlagEmbers.LOGGER.error("Skipped {} {} from {}, {}", kind, name, source, e.getMessage());
                }
            });
        } catch (IOException e) {
            SlagEmbers.LOGGER.error("Couldn't list the {}s of {}", kind, source, e);
        }
    }
}
