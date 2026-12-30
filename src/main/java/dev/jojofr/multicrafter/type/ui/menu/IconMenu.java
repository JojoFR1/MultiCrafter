package dev.jojofr.multicrafter.type.ui.menu;

import arc.graphics.g2d.TextureRegion;
import arc.scene.ui.Image;
import arc.scene.ui.layout.Table;
import arc.struct.Seq;
import arc.util.Nullable;
import arc.util.Scaling;
import dev.jojofr.multicrafter.MultiCrafterBlock;
import dev.jojofr.multicrafter.type.Recipe;
import mindustry.ui.Styles;

/** A grid of icons, like the item selection of a sorter. Smallest menu, details are in the tooltips. */
public final class IconMenu {
    private static final int COLUMNS = 5;
    private static final float SIZE = 48f;
    
    private IconMenu() {}
    
    public static void build(Table table, MultiCrafterBlock.MultiCrafterBuild build) {
        Seq<Recipe> recipes = ((MultiCrafterBlock) build.block).recipes;
        
        Table icons = new Table();
        icons.background(Styles.black6);
        icons.defaults().size(SIZE);
        for (int i = 0; i < recipes.size; i++) {
            Recipe recipe = recipes.get(i);
            icons.add(RecipeUI.button(build, i, button -> {
                button.addListener(new RecipeUI.RecipeTooltip(recipe));
                button.stack(
                    new Image(recipe.displayIcon()).setScaling(Scaling.fit),
                    new Table(corner -> {
                        TextureRegion badge = findBadge(recipes, recipe);
                        if (badge != null) corner.bottom().right().image(badge).size(18f).scaling(Scaling.fit);
                    })
                ).size(36f);
            }));
            if ((i + 1) % COLUMNS == 0) icons.row();
        }
        
        RecipeUI.addPane(table, icons, build.currentRecipeIndex, SIZE * 4);
    }
    
    /** @return the icon of an input that tells this recipe apart from the ones with the same output, or {@code null} if no other recipe has the same output. */
    private static @Nullable TextureRegion findBadge(Seq<Recipe> recipes, Recipe recipe) {
        TextureRegion icon = recipe.displayIcon();
        Seq<Recipe> lookalikes = recipes.select(other -> other != recipe && other.displayIcon() == icon);
        if (lookalikes.isEmpty()) return null;
        
        Seq<Resource> inputs = Resource.of(recipe, recipe.input);
        Resource unique = inputs.find(input -> !lookalikes.contains(other -> Resource.of(other, other.input).contains(r -> r.icon == input.icon)));
        return unique != null ? unique.icon : inputs.any() ? inputs.first().icon : null;
    }
}
