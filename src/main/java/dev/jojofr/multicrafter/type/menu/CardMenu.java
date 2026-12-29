package dev.jojofr.multicrafter.type.menu;

import arc.scene.ui.layout.Table;
import arc.struct.Seq;
import dev.jojofr.multicrafter.MultiCrafterBlock;
import dev.jojofr.multicrafter.type.Recipe;
import dev.jojofr.multicrafter.world.AttributeMultiCrafterBlock;
import mindustry.gen.Icon;
import mindustry.world.meta.Stat;
import mindustry.world.meta.StatValue;
import mindustry.world.meta.StatValues;

import javax.swing.*;

/** One card per recipe, with everything it uses and makes. */
final class CardMenu {
    private CardMenu() {}
    
    static void build(Table table, MultiCrafterBlock.MultiCrafterBuild build, int columns) {
        MultiCrafterBlock block = (MultiCrafterBlock) build.block;
        Seq<Recipe> recipes = block.recipes;
        
        Table cards = new Table();
        cards.defaults().pad(1.5f).grow();
        for (int i = 0; i < recipes.size; i++) {
            Recipe recipe = recipes.get(i);
            cards.add(RecipeUI.button(build, i, button -> buildCard(button, block, recipe)));
            if ((i + 1) % columns == 0) cards.row();
        }
        
        RecipeUI.addPane(table, cards, build.currentRecipeIndex, 300f);
    }
    
    private static void buildCard(Table card, MultiCrafterBlock block, Recipe recipe) {
        card.margin(12f);
        card.table(line -> {
            line.add(recipe.input.buildTable(false, false, recipe.craftTime)).growX().right();
            line.image(Icon.right).pad(4f);
            line.add(recipe.output.buildTable(false, false, recipe.craftTime, recipe.randomOutput)).growX().left();
        }).growX();
        
        if (recipe.attribute != null && block instanceof AttributeMultiCrafterBlock attributeBlock) {
            card.row();
            card.table(line -> {
                line.add("[lightgray] " + (attributeBlock.baseEfficiencyOf(recipe) <= 0.0001f ? Stat.tiles : Stat.affinities).localized() + ": []");
                StatValues.blocks(recipe.attribute, block.floating, attributeBlock.boostScaleOf(recipe) * block.size * block.size, !attributeBlock.displayEfficiency).display(line);
            }).growX().padTop(4f);
        }
    }
}
