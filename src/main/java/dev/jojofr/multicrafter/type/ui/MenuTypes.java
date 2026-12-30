package dev.jojofr.multicrafter.type.ui;

import arc.Core;
import arc.scene.ui.layout.Table;
import arc.util.Log;
import arc.util.Nullable;
import dev.jojofr.multicrafter.MultiCrafterBlock;
import dev.jojofr.multicrafter.type.ui.menu.CardMenu;
import dev.jojofr.multicrafter.type.ui.menu.IconMenu;
import dev.jojofr.multicrafter.type.ui.menu.ListMenu;
import dev.jojofr.multicrafter.type.ui.menu.RecipeDialog;

/** The menus provided by the library.*/
public enum MenuTypes implements MenuType {
    /** One card per recipe with everything it uses and makes, in a 2-columns layout. */
    CARDS("cards", (table, build) -> CardMenu.build(table, build, 2)),
    /** One card per recipe with everything it uses and makes, in a 4-columns layout. */
    CARDS_WIDE("cardsWide", (table, build) -> CardMenu.build(table, build, 4)),
    /** A small grid of icons, one per recipe, with a tooltip showing the recipe when hovered. */
    ICONS("icons", IconMenu::build),
    /** A list of recipes with their icon, name, and what they produce. Default. */
    LIST("list", ListMenu::build),
    /** A fullscreen dialog with a list of recipes on one side, and everything about the selected recipe on the other side. */
    FULLSCREEN("fullScreen", RecipeDialog::addButton);
    
    /** Key of the setting with the {@link #name} if the menu chosen by the player. Empty means the block choses the menu. */
    static final String SETTING = "multicrafter.menu";
    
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
    
    /** @return the menu chosen by the player, or the menu of the block. */
    public static MenuType forPlayer(MenuType menu) {
        // Custom menu written by the modder, never replace it
        if (!(menu instanceof MenuTypes)) return menu;
        
        MenuTypes chosen = find(Core.settings.getString(SETTING, ""));
        return chosen != null ? chosen : menu;
    }
    
    /** @return the menu with this name, or {@code null} if not found. */
    public static @Nullable MenuTypes find(String name) {
        for (MenuTypes type : values()) if (type.name.equals(name)) return type;
        return null;
    }
    
    /** @return the menu with this name, or {@link #LIST} if not found. */
    public static MenuTypes get(String blockName, String name) {
        MenuTypes type = find(name);
        if (type != null) return type;
        
        Log.warn("[@] MenuType with name '@' not found, using list.", blockName, name);
        return LIST;
    }
}
