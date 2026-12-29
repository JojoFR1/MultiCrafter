package dev.jojofr.multicrafter.world;

import arc.Core;
import arc.util.Nullable;
import dev.jojofr.multicrafter.MultiCrafterBlock;
import dev.jojofr.multicrafter.type.Recipe;
import mindustry.game.Team;
import mindustry.graphics.Pal;
import mindustry.ui.Bar;
import mindustry.world.Tile;
import mindustry.world.meta.Attribute;
import mindustry.world.meta.Stat;

public class AttributeMultiCrafterBlock extends MultiCrafterBlock {
    public Attribute attribute = Attribute.heat;
    public float baseEfficiency = 1f;
    public float boostScale = 1f;
    public float maxBoost = 1f;
    public float minEfficiency = -1f;
    
    public float displayEfficiencyScale = 1f;
    public boolean displayEfficiency = true;
    public boolean scaleLiquidConsumption = false;
    
    public AttributeMultiCrafterBlock(String name) { super(name); }
    
    /** @return the attribute of the recipe, or the one of this block if the recipe does not override it. */
    public Attribute attributeOf(@Nullable Recipe recipe) { return recipe == null || recipe.attribute == null ? attribute : recipe.attribute; }
    /** @return the base efficiency of the recipe, or the one of this block if the recipe does not override it. */
    public float baseEfficiencyOf(@Nullable Recipe recipe) { return recipe == null || Float.isNaN(recipe.baseEfficiency) ? baseEfficiency : recipe.baseEfficiency; }
    /** @return the boost scale of the recipe, or the one of this block if the recipe does not override it. */
    public float boostScaleOf(@Nullable Recipe recipe) { return recipe == null || Float.isNaN(recipe.boostScale) ? boostScale : recipe.boostScale; }
    /** @return the max boost of the recipe, or the one of this block if the recipe does not override it. */
    public float maxBoostOf(@Nullable Recipe recipe) { return recipe == null || Float.isNaN(recipe.maxBoost) ? maxBoost : recipe.maxBoost; }
    
    public float efficiencyAt(@Nullable Recipe recipe, int x, int y) {
        Attribute attribute = attributeOf(recipe);
        return baseEfficiencyOf(recipe) + Math.min(maxBoostOf(recipe), boostScaleOf(recipe) * sumAttribute(attribute, x, y)) + attribute.env();
    }
    
    @Override
    public void drawPlace(int x, int y, int rotation, boolean valid) {
        super.drawPlace(x, y, rotation, valid);
        
        if (!displayEfficiency) return;
        
        drawPlaceText(Core.bundle.format("bar.efficiency",
            (int) (efficiencyAt(recipeOf(lastConfig), x, y) * 100f)), x, y, valid);
    }
    
    @Override
    public void setBars() {
        super.setBars();
        
        if(!displayEfficiency) return;
        
        addBar("efficiency", (AttributeMultiCrafterBuild entity) ->
            new Bar(
                () -> Core.bundle.format("bar.efficiency", (int) (entity.efficiencyMultiplier() * 100 * displayEfficiencyScale)),
                () -> Pal.lightOrange,
                entity::efficiencyMultiplier));
    }
    
    @Override
    public boolean canPlaceOn(Tile tile, Team team, int rotation) {
        return baseEfficiency + tile.getLinkedTilesAs(this, tempTiles).sumf(other -> other.floor().attributes.get(attribute)) >= minEfficiency;
    }
    
    @Override
    public void setStats() {
        super.setStats();
        
        stats.add(baseEfficiency <= 0.0001f ? Stat.tiles : Stat.affinities, attribute, floating, boostScale * size * size, !displayEfficiency);
    }
    
    public class AttributeMultiCrafterBuild extends MultiCrafterBuild {
        public float attrsum;
        
        @Override
        public float getProgressIncrease(float base) {
            return super.getProgressIncrease(base) * efficiencyMultiplier();
        }
        
        public float efficiencyMultiplier() {
            return baseEfficiencyOf(currentRecipe) + Math.min(maxBoostOf(currentRecipe), boostScaleOf(currentRecipe) * attrsum) + attributeOf(currentRecipe).env();
        }
        
        @Override
        public float efficiencyScale() {
            return scaleLiquidConsumption ? efficiencyMultiplier() : super.efficiencyScale();
        }

        @Override
        public boolean productionValid() {
            return super.productionValid() && efficiencyMultiplier() > 0f;
        }

        @Override
        public void pickedUp() {
            super.pickedUp();
            
            attrsum = 0f;
            warmup = 0f;
        }
        
        @Override
        public void onProximityUpdate() {
            super.onProximityUpdate();
            attrsum = sumAttribute(attributeOf(currentRecipe), tile.x, tile.y);
        }
        
        @Override
        protected void setCurrentRecipe(Recipe recipe, boolean showEffect) {
            super.setCurrentRecipe(recipe, showEffect);
            attrsum = sumAttribute(attributeOf(recipe), tile.x, tile.y);
        }
    }
    
    @Override
    protected boolean hasAttribute() { return true; }
}
