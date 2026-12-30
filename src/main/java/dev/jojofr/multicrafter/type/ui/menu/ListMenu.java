package dev.jojofr.multicrafter.type.ui.menu;

import arc.scene.ui.layout.Table;
import arc.struct.Seq;
import dev.jojofr.multicrafter.MultiCrafterBlock;
import dev.jojofr.multicrafter.type.Recipe;

/** One line per recipe: icon, name, and what it produces. */
public final class ListMenu {
    private static final float WIDTH = 340f, HEIGHT = 40f;
    
    private ListMenu() {}
    
    public static void build(Table table, MultiCrafterBlock.MultiCrafterBuild build) {
        Seq<Recipe> recipes = ((MultiCrafterBlock) build.block).recipes;
        
        Table lines = new Table();
        lines.defaults().size(WIDTH, HEIGHT);
        for (int i = 0; i < recipes.size; i++) {
            Recipe recipe = recipes.get(i);
            lines.add(RecipeUI.button(build, i, button -> {
                button.addListener(new RecipeUI.RecipeTooltip(recipe));
                RecipeUI.addTitle(button, recipe);
                RecipeUI.addResources(button.marginRight(6f), Resource.of(recipe, recipe.input));
            })).row();
        }
        
        RecipeUI.addPane(table, lines, build.currentRecipeIndex, HEIGHT * 6);
    }
}
