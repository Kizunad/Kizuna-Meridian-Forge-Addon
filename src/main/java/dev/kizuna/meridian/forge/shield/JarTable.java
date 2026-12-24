package dev.kizuna.meridian.forge.shield;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import dev.kizuna.meridian.forge.ForgeMod;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;

/** 从模组 JAR 里读一张「一件一份 json」的登记表。登记物品时数据包还没读，所以 /reload 不生效；写错一项就拒绝启动。 */
final class JarTable {
    private static final String SUFFIX = ".json";

    private JarTable() { }

    public static <T> List<T> read(String table, Function<Row, T> parser) {
        Path directory = FabricLoader.getInstance().getModContainer(ForgeMod.MOD_ID).orElseThrow()
                .findPath("data/" + ForgeMod.MOD_ID + "/" + table)
                .orElseThrow(() -> new IllegalStateException("JAR 里没有 " + table));
        try (var files = Files.list(directory)) {
            return files.filter(file -> file.getFileName().toString().endsWith(SUFFIX))
                    .sorted(Comparator.comparing(file -> file.getFileName().toString()))
                    .map(file -> parser.apply(row(table, file))).toList();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static Row row(String table, Path file) {
        try {
            return new Row(table + "/" + file.getFileName(), Files.readString(file));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    /** 一份登记数据；取字段时顺手核对，报错带文件名和字段名。 */
    public static final class Row {
        private final String file;
        private final JsonObject root;

        public Row(String file, String text) {
            this.file = file;
            try {
                root = JsonParser.parseString(text).getAsJsonObject();
            } catch (JsonParseException | IllegalStateException failure) {
                throw invalid("不是一个 JSON 对象");
            }
        }

        public Row only(Set<String> keys) {
            for (String key : root.keySet()) {
                check(keys.contains(key), "不认识的字段 " + key);
            }
            return this;
        }

        /** id 只许小写字母、数字、下划线，还要和文件名对得上。 */
        public String id() {
            String id = text("id");
            check(id.matches("[a-z][a-z0-9_]*"), "id 只许小写字母、数字、下划线：" + id);
            check(file.endsWith("/" + id + SUFFIX), "id 和文件名对不上：" + id);
            return id;
        }

        public String text(String key) {
            check(root.has(key) && root.get(key).isJsonPrimitive() && root.getAsJsonPrimitive(key).isString(),
                    "缺 " + key + "，或者不是字符串");
            return root.get(key).getAsString();
        }

        /** 形如 命名空间:名字。 */
        public String fullId(String key) {
            String id = text(key);
            check(id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"), key + " 要写成 命名空间:名字：" + id);
            return id;
        }

        public <E extends Enum<E>> E one(String key, Class<E> type) {
            String name = text(key);
            for (E value : type.getEnumConstants()) {
                if (value.name().equalsIgnoreCase(name)) {
                    return value;
                }
            }
            throw invalid("不认识的 " + key + "：" + name);
        }

        public double number(String key, double minimum, double maximum) {
            check(root.has(key) && root.get(key).isJsonPrimitive() && root.getAsJsonPrimitive(key).isNumber(),
                    "缺 " + key + "，或者不是数");
            double value = root.get(key).getAsDouble();
            check(value >= minimum && value <= maximum, key + " 要在 " + minimum + " 到 " + maximum + " 之间：" + value);
            return value;
        }

        public int whole(String key, int minimum, int maximum) {
            double value = number(key, minimum, maximum);
            check(value == Math.rint(value), key + " 要是整数：" + value);
            return (int) value;
        }

        public boolean flag(String key) {
            check(root.has(key) && root.get(key).isJsonPrimitive() && root.getAsJsonPrimitive(key).isBoolean(),
                    "缺 " + key + "，或者不是 true、false");
            return root.get(key).getAsBoolean();
        }

        private void check(boolean fine, String problem) {
            if (!fine) {
                throw invalid(problem);
            }
        }

        private IllegalArgumentException invalid(String problem) {
            return new IllegalArgumentException(file + "：" + problem);
        }
    }
}
