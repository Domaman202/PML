package ru.pml.loader.api.version;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/** Эпоха Minecraft — та же группировка, что используется в архитектуре. */
public enum McEpoch {

    LEGACY("I", McVersion.of("1.7.10")),
    FLATTENED("II", McVersion.of("1.13")),
    MOJANG_MAPPINGS("III", McVersion.of("1.17")),
    DATA_DRIVEN("IV", McVersion.of("1.20")),
    COMPONENTS("V", McVersion.of("1.20.5")),
    CALENDAR("VI", McVersion.of("26.1"));

    private final String number;
    private final McVersion threshold;

    McEpoch(String number, McVersion threshold) {
        this.number = number;
        this.threshold = threshold;
    }

    /** @return номер эпохи (римскими цифрами в строке) */
    public @NotNull String number() {
        return number;
    }

    /** @return минимальная версия эпохи */
    public @NotNull McVersion threshold() {
        return threshold;
    }

    /** Эпоха, к которой относится версия: последняя (максимальная), чей порог не выше версии. */
    /** Определяет эпоху по версии Minecraft. @param version версия (не {@code null}) @return эпоха */
    public static @NotNull McEpoch of(@NotNull McVersion version) {
        McEpoch result = LEGACY;
        for (McEpoch epoch : values()) {
            if (version.compareTo(epoch.threshold) >= 0) {
                result = epoch;
            }
        }
        return result;
    }

    /** Все эпохи от LEGACY до {@code epoch} включительно. */
    /** Все эпохи от LEGACY до {@code epoch} включительно. @param epoch конечная эпоха @return список эпох */
    public static @NotNull List<McEpoch> upTo(@NotNull McEpoch epoch) {
        List<McEpoch> result = new ArrayList<McEpoch>();
        for (McEpoch candidate : values()) {
            result.add(candidate);
            if (candidate == epoch) {
                break;
            }
        }
        return result;
    }
}
