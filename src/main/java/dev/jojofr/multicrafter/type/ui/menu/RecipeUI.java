package dev.jojofr.multicrafter.type.ui.menu;

import arc.Core;
import arc.func.Cons;
import arc.graphics.Color;
import arc.scene.Element;
import arc.scene.ui.*;
import arc.scene.ui.layout.Table;
import arc.struct.Seq;
import arc.util.Scaling;
import dev.jojofr.multicrafter.MultiCrafterBlock;
import dev.jojofr.multicrafter.type.Recipe;
import mindustry.gen.Icon;
import mindustry.graphics.Pal;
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
    
    /** Adds the icon and name of a recipe. */
    static void addTitle(Table table, Recipe recipe) {
        Label name = new Label(recipe.localizedName);
        name.setEllipsis(true);
        
        table.image(recipe.displayIcon()).size(28f).scaling(Scaling.fit).pad(0f, 8f, 0f, 6f);
        table.add(name).minWidth(0f).growX().left().padRight(8f);
    }
    
    /** Adds the resources next to each other, with their icon and amount. */
    static void addResources(Table table, Seq<Resource> resources) {
        for (Resource resource : resources) {
            Image icon = new Image(resource.icon).setScaling(Scaling.fit);
            icon.setColor(resource.color);
            table.stack(
                new Table(image -> image.left().add(icon).size(28f)),
                new Table(text -> text.bottom().left().add(resource.amount).style(Styles.outlineLabel).fontScale(0.85f))
            ).height(28f).padRight(6f);
        }
    }
    
    /** Shows a whole recipe while the mouse is over a button, or while it is held on mobile. */
    static final class RecipeTooltip extends Tooltip {
        private final Recipe recipe;
        
        RecipeTooltip(Recipe recipe) {
            super(container -> {});
            this.recipe = recipe;
            this.allowMobile = true;
        }
        
        @Override
        public void show(Element element, float x, float y) {
            if (!container.hasChildren()) build();
            super.show(element, x, y);
        }
        
        private void build() {
            container.background(Styles.black8).margin(8f);
            container.add(recipe.localizedName).color(Pal.accent).left().row();
            container.table(line -> {
                addResources(line, Resource.of(recipe, recipe.input));
                line.image(Icon.rightSmall).padRight(6f);
                addResources(line, Resource.of(recipe, recipe.output));
                line.add(Resource.format(recipe.craftTime / 60f) + " " + Core.bundle.get("unit.seconds")).color(Color.lightGray).padLeft(6f);
            }).left().padTop(4f);
        }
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
