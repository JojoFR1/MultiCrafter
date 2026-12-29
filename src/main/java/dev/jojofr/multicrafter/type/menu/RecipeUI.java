package dev.jojofr.multicrafter.type.menu;

import arc.Core;
import arc.func.Cons;
import arc.scene.Element;
import arc.scene.ui.Button;
import arc.scene.ui.ScrollPane;
import arc.scene.ui.Tooltip;
import arc.scene.ui.layout.Table;
import dev.jojofr.multicrafter.MultiCrafterBlock;
import dev.jojofr.multicrafter.type.Recipe;
import mindustry.gen.Icon;
import mindustry.ui.Styles;

/** Shared pieces for the recipes menus. */
final class RecipeUI {
    private RecipeUI() {}
    
    /** Creates a button that selects a recipe, unless the recipe is locked which case it will be disabled and show a lock icon. */
    static Button button(MultiCrafterBlock.MultiCrafterBuild build, int index, Cons<Button> content) {
        Recipe recipe = ((MultiCrafterBlock) build.block).recipes.get(index);
        Button button = new Button(Styles.clearTogglet);
        
        if (!recipe.unlockedNow()) {
            button.image(Icon.lock);
            button.setDisabled(true);
            button.addListener(Tooltip.Tooltips.getInstance().create("@locked", true));
            return button;
        }
        
        content.get(button);
        button.clicked(() -> build.configure(index));
        button.update(() -> button.setChecked(build.currentRecipe == recipe));
        return button;
    }
    
    /** Adds the buttons of the recipes in a pane that scrolls once it is too high, and shows the selected recipe. */
    static void addPane(Table table, Table buttons, int selected, float maxHeight) {
        ScrollPane pane = new ScrollPane(buttons, Styles.smallPane);
        pane.setScrollingDisabled(true, false);
        pane.setFadeScrollBars(false);
        pane.exited(() -> { if (pane.hasScroll()) Core.scene.setScrollFocus(null); });
        
        table.add(pane).maxHeight(maxHeight);
        table.pack();
        
        Element button = buttons.getChildren().get(selected);
        pane.scrollTo(button.x, button.y, button.getWidth(), button.getHeight(), false, true);
        pane.updateVisualScroll();
    }
}
