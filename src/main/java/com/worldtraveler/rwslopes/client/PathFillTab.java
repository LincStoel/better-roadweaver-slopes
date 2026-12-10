package com.worldtraveler.rwslopes.client;

import com.worldtraveler.rwslopes.SlopeConfig;
import com.worldtraveler.rwslopes.SlopeConfig.Mode;
import com.worldtraveler.rwslopes.SlopeConfig.Stored;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.api.Requirement;
import me.shedaniel.clothconfig2.gui.entries.EnumListEntry;
import me.shedaniel.clothconfig2.gui.entries.SubCategoryListEntry;
import me.shedaniel.clothconfig2.impl.builders.SubCategoryBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * The "Path Fill Type" tab added at the far right of RoadWeaver's config screen, the one
 * its button on the Create World screen opens. It edits this addon's own config file,
 * not RoadWeaver's, and is saved by the same Save button.
 */
public final class PathFillTab {
    private static final String KEY = "config.better_roadweaver_slopes.";

    private PathFillTab() {
    }

    /** Called right before RoadWeaver builds its screen, so the tab ends up last. */
    public static void addTo(ConfigBuilder builder) {
        Stored stored = SlopeConfig.stored();
        Pending pending = new Pending(stored);

        // Cloth saves every entry, then runs the saving runnable: write the file after RoadWeaver's.
        Runnable roadWeaverSave = builder.getSavingRunnable();
        builder.setSavingRunnable(() -> {
            if (roadWeaverSave != null) {
                roadWeaverSave.run();
            }
            SlopeConfig.store(pending.toStored());
        });

        ConfigEntryBuilder eb = builder.entryBuilder();
        ConfigCategory tab = builder.getOrCreateCategory(Component.translatable(KEY + "tab"));

        tab.addEntry(eb.startTextDescription(
                        Component.translatable(KEY + "disclaimer").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC))
                .build());
        tab.addEntry(eb.startTextDescription(
                        Component.translatable(KEY + "applies").withStyle(ChatFormatting.GRAY))
                .build());

        EnumListEntry<Mode> mode = eb.startEnumSelector(Component.translatable(KEY + "mode"), Mode.class, stored.mode())
                .setDefaultValue(Stored.DEFAULTS.mode())
                .setEnumNameProvider(e -> Component.translatable(KEY + "mode." + lower(e)))
                .setTooltipSupplier(m -> Optional.of(new Component[]{
                        Component.translatable(KEY + "mode." + lower(m) + ".tooltip")}))
                .setSaveConsumer(v -> pending.mode = v)
                .build();
        tab.addEntry(mode);

        tab.addEntry(eb.startBooleanToggle(Component.translatable(KEY + "disableBridges"), stored.disableBridges())
                .setDefaultValue(Stored.DEFAULTS.disableBridges())
                .setTooltip(Component.translatable(KEY + "disableBridges.tooltip"))
                .setSaveConsumer(v -> pending.disableBridges = v)
                .build());

        tab.addEntry(eb.startBooleanToggle(Component.translatable(KEY + "integratedApiCompat"), stored.integratedApiCompat())
                .setDefaultValue(Stored.DEFAULTS.integratedApiCompat())
                .setTooltip(Component.translatable(KEY + "integratedApiCompat.tooltip"))
                .setSaveConsumer(v -> pending.integratedApiCompat = v)
                .build());

        tab.addEntry(section(eb, "fill", Requirement.isValue(mode, Mode.FILL, Mode.WIDE_FILL),
                eb.startIntSlider(Component.translatable(KEY + "fillMaxDepth"), stored.fillMaxDepth(), 1, 256)
                        .setDefaultValue(Stored.DEFAULTS.fillMaxDepth())
                        .setTooltip(Component.translatable(KEY + "fillMaxDepth.tooltip"))
                        .setSaveConsumer(v -> pending.fillMaxDepth = v)
                        .build(),
                eb.startBooleanToggle(Component.translatable(KEY + "cliffOverWater"), stored.cliffOverWater())
                        .setDefaultValue(Stored.DEFAULTS.cliffOverWater())
                        .setTooltip(Component.translatable(KEY + "cliffOverWater.tooltip"))
                        .setDisplayRequirement(Requirement.isValue(mode, Mode.WIDE_FILL))
                        .setSaveConsumer(v -> pending.cliffOverWater = v)
                        .build(),
                eb.startIntSlider(Component.translatable(KEY + "wideFillMaxSpread"), stored.wideFillMaxSpread(), 0, 256)
                        .setDefaultValue(Stored.DEFAULTS.wideFillMaxSpread())
                        .setTooltip(Component.translatable(KEY + "wideFillMaxSpread.tooltip"))
                        .setDisplayRequirement(Requirement.isValue(mode, Mode.WIDE_FILL))
                        .setSaveConsumer(v -> pending.wideFillMaxSpread = v)
                        .build(),
                eb.startBooleanToggle(Component.translatable(KEY + "cliffOverDrops"), stored.cliffOverDrops())
                        .setDefaultValue(Stored.DEFAULTS.cliffOverDrops())
                        .setTooltip(Component.translatable(KEY + "cliffOverDrops.tooltip"))
                        .setDisplayRequirement(Requirement.isValue(mode, Mode.WIDE_FILL))
                        .setSaveConsumer(v -> pending.cliffOverDrops = v)
                        .build(),
                eb.startBooleanToggle(Component.translatable(KEY + "cliffGradient"), stored.cliffGradient())
                        .setDefaultValue(Stored.DEFAULTS.cliffGradient())
                        .setTooltip(Component.translatable(KEY + "cliffGradient.tooltip"))
                        .setDisplayRequirement(Requirement.isValue(mode, Mode.WIDE_FILL))
                        .setSaveConsumer(v -> pending.cliffGradient = v)
                        .build()));
    }

    /** A titled, expanded group of entries, shown only while {@code shown} holds. */
    private static SubCategoryListEntry section(ConfigEntryBuilder eb, String key, Requirement shown,
                                                AbstractConfigListEntry<?>... entries) {
        SubCategoryBuilder group = eb.startSubCategory(Component.translatable(KEY + key))
                .setExpanded(true)
                .setDisplayRequirement(shown);
        group.addAll(List.of(entries));
        return group.build();
    }

    private static String lower(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    /** What the entries hand over on Save, collected before the file is written once. */
    private static final class Pending {
        Mode mode;
        int fillMaxDepth;
        boolean disableBridges;
        boolean cliffOverWater;
        int wideFillMaxSpread;
        boolean cliffOverDrops;
        boolean cliffGradient;
        boolean integratedApiCompat;

        Pending(Stored s) {
            mode = s.mode();
            fillMaxDepth = s.fillMaxDepth();
            disableBridges = s.disableBridges();
            cliffOverWater = s.cliffOverWater();
            wideFillMaxSpread = s.wideFillMaxSpread();
            cliffOverDrops = s.cliffOverDrops();
            cliffGradient = s.cliffGradient();
            integratedApiCompat = s.integratedApiCompat();
        }

        Stored toStored() {
            return new Stored(mode, fillMaxDepth, disableBridges, cliffOverWater, wideFillMaxSpread, cliffOverDrops, cliffGradient,
                    integratedApiCompat);
        }
    }
}
