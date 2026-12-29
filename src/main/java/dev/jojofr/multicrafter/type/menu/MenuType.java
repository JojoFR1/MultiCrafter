package dev.jojofr.multicrafter.type.menu;

import arc.scene.ui.layout.Table;
import dev.jojofr.multicrafter.MultiCrafterBlock;

/** A menu to chose the recipe of a crafter. See {@link MenuTypes} for the ones provided by the library. */
@FunctionalInterface
public interface MenuType {
    /**
     * Build the menu. Called each time the player opens it.
     *
     * @param table the table shown under the block
     * @param build the crafter, call {@link MultiCrafterBlock.MultiCrafterBuild#configure(Object) configure(index)}
     *              on it to change its recipe.
     */
    void build(Table table, MultiCrafterBlock.MultiCrafterBuild build);
}
