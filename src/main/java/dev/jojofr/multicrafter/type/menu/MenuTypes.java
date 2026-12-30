package dev.jojofr.multicrafter.type.menu;

import arc.scene.Element;
import arc.scene.ui.Button;
import arc.scene.ui.ButtonGroup;
import arc.scene.ui.ScrollPane;
import arc.scene.ui.Tooltip;
import arc.scene.ui.layout.Table;
import arc.util.Log;
import arc.util.Nullable;
import dev.jojofr.multicrafter.MultiCrafterBlock;
import dev.jojofr.multicrafter.type.Recipe;
import dev.jojofr.multicrafter.world.AttributeMultiCrafterBlock;
import mindustry.Vars;
import mindustry.gen.Icon;
import mindustry.ui.Styles;
import mindustry.world.meta.Stat;
import mindustry.world.meta.StatValue;
import mindustry.world.meta.StatValues;

/** The menus provided by the library.*/
public enum MenuTypes implements MenuType {
    /** One card per recipe with everything it uses and makes, in a 2-columns layout. */
    DEFAULT("default", (table, build) -> CardMenu.build(table, build, 2)),
    /** One card per recipe with everything it uses and makes, in a 4-columns layout. */
    DEFAULT_LARGE("defaultLarge", (table, build) -> CardMenu.build(table, build, 4)),
    /** A small grid of icons, one per recipe, with a tooltip showing the recipe when hovered. */
    ICONS("icons", IconMenu::build),
    /** A list of recipes with their icon, name, and what they produce. */
    LIST("list", ListMenu::build),
    /** A fullscreen dialog with a list of recipes on one side, and everything about the selected recipe on the other side. */
    FULLSCREEN("fullScreen", RecipeDialog::addButton);
    
    /** Name used in JSON, and to save the choice of the player. */
    public final String name;
    public final MenuType menu;
    
    MenuTypes(String name, MenuType menu) {
        this.name = name;
        this.menu = menu;
    }
    
    @Override
    public void build(Table table, MultiCrafterBlock.MultiCrafterBuild build) {
        menu.build(table, build);
    }
    
    /** @return the menu with this name, or {@code null} if not found. */
    public static @Nullable MenuTypes find(String name) {
        for (MenuTypes type : values()) if (type.name.equals(name)) return type;
        return null;
    }
    
    /** @return the menu with this name, or {@link #DEFAULT} if not found. */
    public static MenuTypes get(String blockName, String name) {
        MenuTypes type = find(name);
        if (type != null) return type;
        
        Log.warn("[@] MenuType with name '@' not found, using default.", blockName, name);
        return DEFAULT;
    }
}
