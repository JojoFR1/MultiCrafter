package dev.jojofr.multicrafter;

import arc.graphics.Color;
import arc.util.Log;
import dev.jojofr.multicrafter.type.DrawRecipe;
import dev.jojofr.multicrafter.type.menu.MenuSettings;
import dev.jojofr.multicrafter.world.AttributeMultiCrafterBlock;
import mindustry.Vars;
import mindustry.gen.Icon;
import mindustry.mod.ClassMap;
import mindustry.mod.Mod;

public class MultiCrafterMod extends Mod {
    public static final Color HEAT_COLOR = new Color(1f, 0.22f, 0.22f, 0.8f);

    public MultiCrafterMod() {
        ClassMap.classes.put("MultiCrafter", MultiCrafterBlock.class);
        ClassMap.classes.put("AttributeMultiCrafter", AttributeMultiCrafterBlock.class);
        ClassMap.classes.put("DrawRecipe", DrawRecipe.class);
        
        Log.info("[MultiCrafter] Library successfully loaded!");
    }
    
    @Override
    public void init() {
        if (Vars.headless) return;
        
        Vars.ui.settings.addCategory("MultiCrafter", Icon.crafting, table -> table.pref(new MenuSettings()));
    }
}
