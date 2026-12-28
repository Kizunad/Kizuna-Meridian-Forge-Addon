package dev.kizuna.meridian.forge.sheath;

import dev.kizuna.backpack3d.api.AccessoryAppearance;
import dev.kizuna.meridian.forge.ForgeMod;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** 按 {@code data/meridian_forge/sheaths/*.json} 登记每只鞘画哪几组。和兵器登记表一样从 JAR 里直接读，/reload 不生效。 */
public final class SheathTable {
    private static final String DIRECTORY = "data/" + ForgeMod.MOD_ID + "/sheaths";
    private static final String JSON_SUFFIX = ".json";

    private SheathTable() { }

    public static void initialize() {
        for (SheathSpec spec : read()) {
            AccessoryAppearance.register(Identifier.fromNamespaceAndPath(ForgeMod.MOD_ID, spec.id()),
                    contents -> spec.segments(blade(contents)));
        }
    }

    private static String blade(List<ItemStack> contents) {
        var stack = contents.isEmpty() ? ItemStack.EMPTY : contents.getFirst();
        return stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    static List<SheathSpec> read() {
        Path directory = FabricLoader.getInstance().getModContainer(ForgeMod.MOD_ID).orElseThrow().findPath(DIRECTORY)
                .orElseThrow(() -> new IllegalStateException("JAR 里没有 " + DIRECTORY));
        try (var files = Files.list(directory)) {
            return files.filter(file -> file.getFileName().toString().endsWith(JSON_SUFFIX)).map(SheathTable::parse)
                    .sorted(Comparator.comparing(SheathSpec::id)).toList();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static SheathSpec parse(Path file) {
        try {
            return SheathSpec.parse(file.getFileName().toString(), Files.readString(file));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
