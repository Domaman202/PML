package ru.pml.api.display.v1;

import org.jetbrains.annotations.NotNull;
import ru.pml.api.base.Stable;
import ru.pml.api.display.v1.LiveSidebar;
import ru.pml.api.display.v1.Sidebar;
import ru.pml.api.text.v1.Text;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Состояние scoreboard/sidebar с обновлением по ключу (state sync).
 */
@Stable
public final class ScoreboardState {
    private final LiveSidebar sidebar;
    private final Map<String, Integer> keys = new LinkedHashMap<String, Integer>();

    public ScoreboardState(@NotNull LiveSidebar sidebar) {
        this.sidebar = Objects.requireNonNull(sidebar, "sidebar");
    }

    public static @NotNull ScoreboardState create(@NotNull LiveSidebar sidebar) {
        return new ScoreboardState(sidebar);
    }

    public @NotNull LiveSidebar sidebar() { return sidebar; }

    /** Установить/создать строку по ключу. */
    public synchronized @NotNull ScoreboardState set(@NotNull String key, @NotNull Text value) {
        Objects.requireNonNull(key, "key");
        Integer idx = keys.get(key);
        if (idx == null) {
            keys.put(key, Integer.valueOf(sidebar.lines().size()));
            sidebar.addLine(value == null ? Text.empty() : value);
        } else {
            sidebar.setLine(idx.intValue(), value == null ? Text.empty() : value);
        }
        return this;
    }

    /** Удалить строку по ключу (с пересборкой индексов). */
    public synchronized @NotNull ScoreboardState remove(@NotNull String key) {
        Integer idx = keys.remove(key);
        if (idx == null) return this;
        // Rebuild sidebar from remaining key order.
        List<Map.Entry<String, Integer>> entries = new ArrayList<Map.Entry<String, Integer>>(keys.entrySet());
        // snapshot current lines in key order
        List<Text> ordered = new ArrayList<Text>();
        List<String> keyOrder = new ArrayList<String>();
        for (Map.Entry<String, Integer> e : keys.entrySet()) {
            keyOrder.add(e.getKey());
            int i = e.getValue().intValue();
            List<Text> lines = sidebar.lines();
            ordered.add(i >= 0 && i < lines.size() ? lines.get(i) : Text.empty());
        }
        // rebuild
        keys.clear();
        // easiest: clear by replacing with empty and rebuilding via sidebar API not available; use removeLine from end
        List<Text> current = new ArrayList<Text>(sidebar.lines());
        for (int i = current.size() - 1; i >= 0; i--) sidebar.removeLine(i);
        for (int i = 0; i < keyOrder.size(); i++) {
            keys.put(keyOrder.get(i), Integer.valueOf(i));
            sidebar.addLine(ordered.get(i));
        }
        return this;
    }

    public synchronized void clear() {
        List<Text> current = new ArrayList<Text>(sidebar.lines());
        for (int i = current.size() - 1; i >= 0; i--) sidebar.removeLine(i);
        keys.clear();
    }

    public synchronized @NotNull Map<String, Text> snapshot() {
        Map<String, Text> out = new LinkedHashMap<String, Text>();
        List<Text> lines = sidebar.lines();
        for (Map.Entry<String, Integer> e : keys.entrySet()) {
            int i = e.getValue().intValue();
            out.put(e.getKey(), (i >= 0 && i < lines.size()) ? lines.get(i) : Text.empty());
        }
        return out;
    }
}
