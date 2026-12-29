package dev.jojofr.multicrafter.type.menu;

import arc.Core;
import arc.graphics.Color;
import arc.graphics.g2d.TextureRegion;
import arc.struct.Seq;
import arc.util.Nullable;
import arc.util.Strings;
import dev.jojofr.multicrafter.MultiCrafterMod;
import dev.jojofr.multicrafter.type.IOEntry;
import dev.jojofr.multicrafter.type.Recipe;
import mindustry.core.UI;
import mindustry.ctype.UnlockableContent;
import mindustry.gen.Icon;
import mindustry.graphics.Pal;
import mindustry.type.ItemStack;

import javax.swing.*;

/** One input or output of a recipe, ready to be displayed. */
final class Resource {
    final TextureRegion icon;
    final Color color;
    final String name;
    /** What one craft uses or makes. */
    final String amount;
    /** What one second uses or makes. Empty for heat. */
    final String rate;
    /** The item, liquid, block or unit, or {@code null} for power and heat. */
    final @Nullable UnlockableContent content;
    
    private Resource(TextureRegion icon, Color color, String name, String amount, String rate, @Nullable UnlockableContent content) {
        this.icon = icon;
        this.color = color;
        this.name = name;
        this.amount = amount;
        this.rate = rate;
        this.content = content;
    }
    
    static Seq<Resource> of(Recipe recipe, IOEntry entry) {
        Seq<Resource> resources = new Seq<>();
        float craftsPerSecond = 60f / recipe.craftTime;
        
        if (recipe.randomOutput && entry == recipe.output) {
            float total = 0f;
            for (ItemStack stack : entry.getItems()) total += stack.amount;
            for (ItemStack stack : entry.getItems()) {
                float chance = stack.amount / total;
                resources.add(new Resource(stack.item.uiIcon, Color.white, stack.item.localizedName,
                    format(chance * 100f) + "%", perSecond(chance * craftsPerSecond), stack.item));
            }
            return resources;
        }
        
        for (ItemStack stack : entry.getItems()) resources.add(of(stack.item, stack.amount, craftsPerSecond));
        for (var stack : entry.getLiquids()) resources.add(of(stack.liquid, stack.amount * recipe.craftTime, craftsPerSecond));
        for (var stack : entry.getPayloads()) resources.add(of(stack.item, stack.amount, craftsPerSecond));
        if (entry.hasPower()) resources.add(new Resource(Icon.power.getRegion(), Pal.power, Core.bundle.get("bar.power"), format(entry.power * recipe.craftTime), perSecond(entry.power * 60f), null));
        if (entry.hasHeat()) resources.add(new Resource(Icon.waves.getRegion(), MultiCrafterMod.HEAT_COLOR, Core.bundle.get("bar.heat"), format(entry.heat), "", null));
        return  resources;
    }
    
    private static Resource of(UnlockableContent content, float amount, float craftsPerSecond) {
        return new Resource(content.uiIcon, Color.white, content.localizedName, format(amount), perSecond(amount * craftsPerSecond), content);
    }
    
    static String format(float amount) {
        return amount >= 1000 ? UI.formatAmount((long) amount) : Strings.autoFixed(amount, 2);
    }
    private static String perSecond(float amount) {
        return format(amount) + Core.bundle.get("unit.persecond");
    }
}
