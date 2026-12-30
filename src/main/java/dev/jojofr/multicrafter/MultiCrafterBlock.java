package dev.jojofr.multicrafter;

import arc.Core;
import arc.func.Func;
import arc.graphics.g2d.Draw;
import arc.graphics.g2d.TextureRegion;
import arc.math.Angles;
import arc.math.Mathf;
import arc.math.geom.Geometry;
import arc.math.geom.Vec2;
import arc.scene.ui.layout.Table;
import arc.struct.EnumSet;
import arc.struct.Seq;
import arc.util.*;
import arc.util.io.Reads;
import arc.util.io.Writes;
import dev.jojofr.multicrafter.type.IOEntry;
import dev.jojofr.multicrafter.type.JsonRecipe;
import dev.jojofr.multicrafter.type.Recipe;
import dev.jojofr.multicrafter.type.menu.MenuType;
import dev.jojofr.multicrafter.type.menu.MenuTypes;
import mindustry.Vars;
import mindustry.content.Fx;
import mindustry.core.UI;
import mindustry.entities.Effect;
import mindustry.entities.units.BuildPlan;
import mindustry.gen.Building;
import mindustry.gen.Groups;
import mindustry.gen.Sounds;
import mindustry.gen.Unit;
import mindustry.graphics.Layer;
import mindustry.graphics.Pal;
import mindustry.io.TypeIO;
import mindustry.logic.LAccess;
import mindustry.type.*;
import mindustry.ui.Bar;
import mindustry.world.Block;
import mindustry.world.Tile;
import mindustry.world.blocks.heat.HeatBlock;
import mindustry.world.blocks.heat.HeatConsumer;
import mindustry.world.blocks.liquid.Conduit.ConduitBuild;
import mindustry.world.blocks.payloads.BuildPayload;
import mindustry.world.blocks.payloads.Payload;
import mindustry.world.blocks.payloads.PayloadBlock;
import mindustry.world.blocks.payloads.UnitPayload;
import mindustry.world.consumers.ConsumeItemDynamic;
import mindustry.world.consumers.ConsumeLiquidsDynamic;
import mindustry.world.consumers.ConsumePayloadDynamic;
import mindustry.world.consumers.ConsumePowerDynamic;
import mindustry.world.draw.DrawBlock;
import mindustry.world.draw.DrawDefault;
import mindustry.world.meta.BlockFlag;
import mindustry.world.meta.Stat;

// TODO multiple liquids outputs is weird, if a pipe goes empty any fluid can be outputted
public class MultiCrafterBlock extends Block {
    /** Shared by every crafter whose block has no payload recipes. Must stay empty. */
    private static final PayloadSeq NO_PAYLOADS = new PayloadSeq();
    /** Payload requirements of the recipes that have none. It must stay empty. */
    private static final Seq<PayloadStack> NO_PAYLOADS_SEQ = new Seq<>(0);
    
    /** <code>public</code> for backwards compatibility, but should not be used directly. Use {@link #addRecipe(Recipe, Recipe...)} instead. */
    public transient Seq<Recipe> recipes = new Seq<>();
    /** Internal use only, for JSON parsing. Use {@link #recipes} or {@link #addRecipe(Recipe, Recipe...)} instead. */
    public Seq<JsonRecipe> jsonRecipes;
    public boolean autoSelectRecipe = false;
    
    /**
     * Output sides for each recipe liquid, indexed by output order. All recipes share this array, and only use as many
     * entries as they have liquid outputs. Missing entries default to all sides.
     * <p>
     * Values: {@code 0} = right, {@code 1} = up, {@code 2} = left, {@code 3} = down (relative to block rotation),
     * {@code -1} = all sides. Same behavior as {@link mindustry.world.blocks.production.GenericCrafter#liquidOutputDirections GenericCrafter#liquidOutputDirections}.
     */
    public int[] liquidOutputDirections = {-1};
    public boolean dumpExtraLiquid = true;
    public boolean ignoreLiquidFullness = false;
    /**
     * Whether a full output item is destroyed instead of stopping the recipe, the same way {@link #dumpExtraLiquid} works for liquids.
     * The recipe only stops once none of its outputs has room left.
     * <p>
     * To only destroy some items, use {@link Recipe#byproducts} instead.
     */
    public boolean dumpExtraItems = false;
    
    public float payloadSpeed = 0.7f;
    public float payloadRotateSpeed = 5f;
    
    public String regionSuffix = "";
    public TextureRegion topRegion, outRegion, inRegion;
    
    public boolean hasHeat = false;
    public boolean hasRandomOutputRecipes = false;
    
    public DrawBlock drawer = new DrawDefault();
    /** The menu to choose a recipe. The player can replace it by another one of {@link MenuTypes} in the settings. */
    public transient MenuType menuType = MenuTypes.LIST;
    /** Internal use only, for JSON parsing. Use {@link #menuType} instead. */
    @Nullable public String menu = null;
    
    public MultiCrafterBlock(String name) {
        super(name);
        
        update = true;
        solid = true;
        sync = true;
        configurable = true;
        saveConfig = true;
        
        consumesPower = false;
        outputsPower = false;
        
        ambientSound = Sounds.loopMachine;
        ambientSoundVolume = 0.03f;
        
        flags = EnumSet.of(BlockFlag.factory);
        
        config(Integer.class, (build, value) -> ((MultiCrafterBuild) build).setCurrentRecipe(value));
    }
    
    @Override
    public void load() {
        super.load();
        drawer.load(this);
        
        topRegion = findFactoryRegion("-top");
        outRegion =  findFactoryRegion("-out");
        inRegion =  findFactoryRegion("-in");
    }
    
    @Override
    public void init() {
        if (jsonRecipes != null) {
            for (JsonRecipe jsonRecipe : jsonRecipes) recipes.add(jsonRecipe.build(this));
            jsonRecipes = null;
        }
        
        if (menu != null) {
            menuType = MenuTypes.get(this.name, menu);
            menu = null;
        }
        
        if (recipes.isEmpty())
            throw new IllegalStateException("The block "+ name +" does not have recipes! It must have at least one recipe.");
        
        configurable = !autoSelectRecipe;
        
        for (Recipe recipe : recipes) {
            warnIfPossible(recipe);
            
            if (!hasItems && recipe.hasItems()) hasItems = true;
            if (!hasLiquids && recipe.hasLiquids()) hasLiquids = true;
            if (!hasPower && recipe.hasPower()) hasPower = true;
            
            if (!consumesPower && recipe.input.hasPower()) consumesPower = true;
            if (!acceptsPayload && recipe.input.hasPayloads()) acceptsPayload = true;
            
            if (!outputsLiquid && recipe.output.hasLiquids()) outputsLiquid = true;
            if (!outputsPower && recipe.output.hasPower()) outputsPower = true;
            if (!outputsPayload && recipe.output.hasPayloads()) outputsPayload = true;
            if (!commandable && recipe.output.hasPayloadsUnit()) commandable = true;
            
            if (!hasHeat && recipe.input.hasHeat()) hasHeat = true;
            if (!hasRandomOutputRecipes && recipe.randomOutput) hasRandomOutputRecipes = true;
            
            drawArrow = rotate = rotate || (recipe.output.hasHeat() || recipe.output.hasPayloads());
            rotateDraw = !rotate;
        }
        
        if (outputsPower) flags = flags.with(BlockFlag.generator);
        
        setupConsumers();
        
        super.init();
    }
    
    private void warnIfPossible(Recipe recipe) {
        if (recipe.craftTime <= 0f) Log.warn("[MultiCrafter] '@': recipe '@' has a craft time of @, it must be above 0.", this.name, recipe.name, recipe.craftTime);
        
        warnIfTooMuch(recipe, recipe.input.getItems());
        warnIfTooMuch(recipe, recipe.input.getLiquids());
        
        for (Item item : recipe.byproducts) {
            if (!recipe.output.acceptItem(item))
                Log.warn("[MultiCrafter] '@': recipe '@' has '@' as a byproduct, but does not output it.", name, recipe.name, item.name);
        }
    }
    
    private void warnIfTooMuch(Recipe recipe, ItemStack[] stacks) {
        for (ItemStack stack : stacks) {
            if (stack.amount > itemCapacity)
                Log.warn("[MultiCrafter] '@': recipe '@' can never run, it has @ '@' but the 'itemCapacity' of the block is @.", this.name, recipe.name, stack.amount, stack.item.name, itemCapacity);
        }
    }
    private void warnIfTooMuch(Recipe recipe, LiquidStack[] stacks) {
        for (LiquidStack stack : stacks) {
            if (stack.amount > liquidCapacity)
                Log.warn("[MultiCrafter] '@': recipe '@' can never run, it has @ '@' but the 'liquidCapacity' of the block is @.", this.name, recipe.name, stack.amount, stack.liquid.name, liquidCapacity);
        }
    }
    
    /** @return the recipe that a config (a schematic for example) points to, or the first one if the config is invalid. */
    public Recipe recipeOf(@Nullable Object config) {
        return config instanceof Integer index && index >= 0 && index < recipes.size ? recipes.get(index) : recipes.first();
    }
    
    public int getLiquidOutputDirection(int index) {
        return liquidOutputDirections != null && index >= 0 && index < liquidOutputDirections.length ? liquidOutputDirections[index] : -1;
    }
    
    @Override
    public void drawOverlay(float x, float y, int rotation) {
        if (!outputsLiquid || recipes.isEmpty()) return;
        
        // Each recipe can output different liquids, so cycle through them.
        LiquidStack[] outputs = recipes.get((int) (Time.time / 90f) % recipes.size).output.getLiquids();
        
        for (int i = 0; i < outputs.length; i++) {
            int direction = getLiquidOutputDirection(i);
            if (direction == -1) continue;
            
            int side = Mathf.mod(direction + rotation, 4);
            Draw.rect(
                outputs[i].liquid.fullIcon,
                x + Geometry.d4x(side) * (size * Vars.tilesize / 2f + 4),
                y + Geometry.d4y(side) * (size * Vars.tilesize / 2f + 4),
                8f, 8f
            );
        }
    }
    
    @Override
    public boolean rotatedOutput(int fromX, int fromY, Tile destination) {
        if (!outputsLiquid || !(destination.build instanceof ConduitBuild)) return super.rotatedOutput(fromX, fromY, destination);
        
        Building crafter = Vars.world.build(fromX, fromY);
        if (!(crafter instanceof MultiCrafterBuild multiCrafter) || multiCrafter.currentRecipe == null) return super.rotatedOutput(fromX, fromY, destination);
        
        int liquidCount = multiCrafter.currentRecipe.output.getLiquids().length;
        if (liquidCount == 0) return super.rotatedOutput(fromX, fromY, destination);
        
        int relative = Mathf.mod(crafter.relativeTo(destination) - crafter.rotation, 4);
        for (int i = 0; i < liquidCount; i++) {
            int direction = getLiquidOutputDirection(i);
            if (direction == -1 || direction == relative) return false;
        }
        
        return true;
    }
    
    protected void setupConsumers() {
        boolean consumeItems = false;
        boolean consumeLiquids = false;
        boolean consumePower = false;
        boolean consumePayloads = false;
        
        for (Recipe recipe : recipes) {
            if (recipe.input.hasItems()) consumeItems = true;
            if (recipe.input.hasLiquids()) consumeLiquids = true;
            if (recipe.input.hasPower()) consumePower = true;
            if (recipe.input.hasPayloads()) consumePayloads = true;
            
            if (consumeItems && consumeLiquids && consumePower && consumePayloads) break;
        }
        
        if (consumeItems) {
            consume(new ConsumeItemDynamic(
                (MultiCrafterBuild build) -> build.currentRecipe == null ? ItemStack.empty : build.currentRecipe.input.getItems()
            ));
        }
        
        if (consumeLiquids) {
            consume(new ConsumeLiquidsDynamic(
                (MultiCrafterBuild build) -> build.currentRecipe == null ? LiquidStack.empty : build.currentRecipe.input.getLiquids()
            ));
        }
        
        if (consumePower) {
            consume(new ConsumePowerDynamic(build -> {
                MultiCrafterBuild crafter = (MultiCrafterBuild) build;
                return crafter.currentRecipe == null || !crafter.shouldConsume() ? 0f : crafter.currentRecipe.input.power;
            }) {
                @Override
                public float efficiency(Building build) {
                    MultiCrafterBuild multiCrafterBuild = (MultiCrafterBuild) build;
                    if (multiCrafterBuild.currentRecipe == null || multiCrafterBuild.currentRecipe.input.power <= 0f) {
                        return 1f;
                    }
                    
                    return super.efficiency(build);
                }
            });
        }
        
        if (consumePayloads) {
            consume(new ConsumePayloadDynamic((MultiCrafterBuild build) -> build.currentRecipe == null ? NO_PAYLOADS_SEQ : build.currentRecipe.input.getPayloads()));
        }
    }
    
    public static void pushOutput(Payload payload, float progress){
        float thresh = 0.55f;
        if(progress >= thresh){
            boolean legStep = payload instanceof UnitPayload u && u.unit.type.allowLegStep;
            float size = payload.size(), radius = size/2f, x = payload.x(), y = payload.y(), scl = Mathf.clamp(((progress - thresh) / (1f - thresh)) * 1.1f);
            
            Groups.unit.intersect(x - size/2f, y - size/2f, size, size, u -> {
                float dst = u.dst(payload);
                float rs = radius + u.hitSize/2f;
                if(u.isGrounded() && u.type.allowLegStep == legStep && dst < rs){
                    u.vel.add(Tmp.v1.set(u.x - x, u.y - y).setLength(Math.min(rs - dst, 1f)).scl(scl));
                }
            });
        }
    }
    
    @Override public void drawPlanRegion(BuildPlan plan, Eachable<BuildPlan> list) { drawer.drawPlan(this, plan, list); }
    @Override public void getRegionsToOutline(Seq<TextureRegion> out) { drawer.getRegionsToOutline(this, out); }
    @Override protected TextureRegion[] icons() { return drawer.finalIcons(this); }
    
    public void addRecipe(Recipe recipe, Recipe... recipes) {
        this.recipes.add(recipe);
        this.recipes.addAll(recipes);
    }
    
    // From Mindustry PayloadBlock
    protected TextureRegion findFactoryRegion(String suf){
        TextureRegion region = Core.atlas.find(name + suf);
        
        if(!region.found() && minfo.mod != null) region = Core.atlas.find(minfo.mod.name + "-factory" + suf + "-" + size + regionSuffix);
        if(!region.found()) region = Core.atlas.find("factory" + suf + "-" + size + regionSuffix);
        
        return region;
    }
    
    public class MultiCrafterBuild extends Building implements HeatBlock, HeatConsumer {
        public Recipe currentRecipe;
        public int currentRecipeIndex;
        
        public float progress;
        public float totalProgress;
        public float warmup;
        
        public float heat;
        public float outputHeat;
        public float[] sideHeat = new float[4];
        
        public @Nullable Payload payload;
        public PayloadSeq payloadInput = acceptsPayload || outputsPayload ? new PayloadSeq() : NO_PAYLOADS;
        public PayloadSeq payloadOutput = acceptsPayload || outputsPayload ? new PayloadSeq() : NO_PAYLOADS;
        public @Nullable Vec2 commandPos;
        public boolean payloadOutgoing;
        
        public Vec2 payVector = new Vec2();
        public float payRotation;
        public boolean carried;
        
        public Effect changeRecipeEffect = Fx.placeBlock;
        
        public int seed;
        
        @Override
        public void created() {
            if (currentRecipe != null) return;
            
            this.currentRecipeIndex = 0;
            this.currentRecipe = recipes.get(0);
            
            if (hasRandomOutputRecipes) this.seed = Mathf.randomSeed(tile.pos(), 0, Integer.MAX_VALUE - 1);
        }

        @Override
        public Object config() {
            return currentRecipeIndex;
        }
        
        @Override
        public void updateTile() {
            if (autoSelectRecipe && (efficiency <= 0f || progress <= 0f)) updateAutoRecipe();
            
            if (payload != null) {
                if (payloadOutgoing) moveOutPayload();
                else if (moveInPayload()) {
                    payloadInput.add(payload.content(), 1);
                    payload = null;
                }
            } else if (currentRecipe != null && currentRecipe.output.hasPayloads() && payloadOutput.any()) {
                spawnOutputPayload();
            }
            
            if (currentRecipe == null) return;
            
            if (currentRecipe.input.hasHeat() || (autoSelectRecipe && hasHeat)) heat = calculateHeat(sideHeat);
            else heat = Mathf.approachDelta(heat, 0f, currentRecipe.warmupRate * delta());
            
            if (currentRecipe.output.hasHeat()) outputHeat = Mathf.approachDelta(outputHeat, currentRecipe.output.heat * efficiency, currentRecipe.warmupRate * delta());
            else outputHeat = Mathf.approachDelta(outputHeat, 0f, currentRecipe.warmupRate * delta());
            
            if (efficiency > 0) {
                progress += getProgressIncrease(currentRecipe.craftTime);
                warmup = Mathf.approachDelta(warmup, warmupTarget(), currentRecipe.warmupSpeed);
                
                if (currentRecipe.output.hasLiquids()) {
                    float increase = getProgressIncrease(1f);
                    for (LiquidStack liquid : currentRecipe.output.getLiquids()) {
                        handleLiquid(this, liquid.liquid, Math.min(liquid.amount * increase, liquidCapacity - liquids.get(liquid.liquid)));
                    }
                }
                
                if (wasVisible && Mathf.chance(currentRecipe.updateEffectChance)) {
                    currentRecipe.updateEffect.at(x + Mathf.range(size * currentRecipe.updateEffectSpread), y + Mathf.range(size * currentRecipe.updateEffectSpread));
                }
                
            } else warmup = Mathf.approachDelta(warmup, 0f, currentRecipe.warmupSpeed);
            
            totalProgress += warmup * Time.delta;
            if (progress >= 1f) {
                craft();
                if (autoSelectRecipe) updateAutoRecipe();
            }
            
            dumpOutputs();
        }
        
        public void craft() {
            consume();
            
            if (currentRecipe.randomOutput) {
                Item item = randomOutputItem();
                if (item != null) produce(item, 1);
            } else {
                for (ItemStack output : currentRecipe.output.getItems())
                    produce(output.item, output.amount);
            }
            
            if (currentRecipe.output.hasPayloads())
                for (PayloadStack stack : currentRecipe.output.getPayloads()) {
                    payloadOutput.add(stack.item, stack.amount);
                }
            
            if (wasVisible) {
                currentRecipe.craftEffect.at(x, y);
            }
            
            progress %= 1f;
        }
        
        /** Gives an output item to a neighbor, or store it. What does not fit is destroyed if {@link #canDestroy(Item)} allows it. */
        protected void produce(Item item, int amount) {
            for (int i = 0; i < amount; i++) {
                if (items.get(item) >= itemCapacity && canDestroy(item) && !dump(item)) return;
                offload(item);
            }
        }
        
        /** @return whether the excess of this output item is destroyed when the block is full of it. */
        public boolean canDestroy(Item item) {
            return dumpExtraItems || (currentRecipe != null && Structs.contains(currentRecipe.byproducts, item));
        }
        
        protected @Nullable Item randomOutputItem() {
            int sum = 0;
            for (ItemStack item : currentRecipe.output.getItems()) sum += item.amount;
            if (sum <= 0) return null;
            
            int roll = Mathf.randomSeed(seed++, 0, sum - 1);
            for (ItemStack stack : currentRecipe.output.getItems()) {
                roll -= stack.amount;
                if (roll < 0) return stack.item;
            }
            return null;
        }
        
        public void dumpOutputs() {
            if (currentRecipe == null) return;
            
            if (currentRecipe.output.hasItems() && timer(timerDump, dumpTime / timeScale)) {
                for (ItemStack output : currentRecipe.output.getItems()) {
                    dump(output.item);
                }
            }
            
            if (currentRecipe.output.hasLiquids()) {
                LiquidStack[] outputLiquids = currentRecipe.output.getLiquids();
                for (int i = 0; i < outputLiquids.length; i++) {
                    dumpLiquid(outputLiquids[i].liquid, 2f, getLiquidOutputDirection(i));
                }
            }
        }
        
        public float getProgressIncrease(float baseTime) {
            if (currentRecipe == null) return 0f;
            if (ignoreLiquidFullness || (dumpExtraItems && dumpExtraLiquid)) return super.getProgressIncrease(baseTime);
            
            float max = 1f;
            float scaling = 1f;
            if (currentRecipe.output.hasLiquids()) {
                max = 0f;
                for (LiquidStack liquid : currentRecipe.output.getLiquids()) {
                    float value = (liquidCapacity - liquids.get(liquid.liquid)) / (liquid.amount * edelta());
                    scaling = Math.min(scaling, value);
                    max = Math.max(max, value);
                }
            }
            
            return super.getProgressIncrease(baseTime) * (dumpExtraLiquid ? Math.min(max, 1f) : scaling);
        }
        
        @Override
        public float efficiencyScale() {
            if (currentRecipe == null) return 0f;
            if (!currentRecipe.input.hasHeat()) return super.efficiencyScale();
            
            float over = Math.max(heat - currentRecipe.input.heat, 0f);
            return Math.min(Mathf.clamp(heat / currentRecipe.input.heat) + over / currentRecipe.input.heat * currentRecipe.overheatScale, currentRecipe.maxEfficiency);
        }
        
        @Override
        public boolean shouldConsume() {
            if (currentRecipe == null || !hasOutputSpace()) return false;
            if (currentRecipe.input.hasHeat() && heat <= 0f) return false;
            
            return enabled;
        }
        
        /** @return whether the current recipe has room for the outputs of one more craft. */
        public boolean hasOutputSpace() {
            IOEntry output = currentRecipe.output;
            if (output.hasPayloads() && payloadOutput.any()) return false;
            
            boolean hasSpace = output.hasPower() || output.hasHeat() || output.hasPayloads();
            for (ItemStack stack : output.getItems()) {
                int amount = currentRecipe.randomOutput ? 1 : stack.amount;
                if (items.get(stack.item) + amount <= itemCapacity) hasSpace = true;
                else if (!canDestroy(stack.item)) return false;
            }
            
            if (!output.hasLiquids()) return hasSpace || output.hasItems();
            if (ignoreLiquidFullness) return true;
            
            boolean hasLiquidSpace = false;
            for (LiquidStack stack : output.getLiquids()) {
                if (liquids.get(stack.liquid) < liquidCapacity - 0.001f) hasLiquidSpace = true;
                else if (!dumpExtraLiquid) return false;
            }
            return hasLiquidSpace || (dumpExtraItems && hasSpace);
        }
        
        @Override
        public boolean shouldAmbientSound() {
             return efficiency > 0f;
        }
        
        @Override
        public void pickedUp() {
            carried = true;
        }
        
        @Override
        public void drawTeamTop() {
            carried = false;
        }
        
        @Override
        public Payload takePayload() {
            Payload t = payload;
            payload = null;
            return t;
        }
        
        @Override
        public void onRemoved() {
            super.onRemoved();
            if (payload != null && !carried) payload.dump();
        }
        
        @Override
        public void onDestroyed() {
            if (payload != null) payload.destroyed();
            super.onDestroyed();
        }
        
        protected void updateAutoRecipe() {
            Recipe best = currentAutoRecipe();
            if (best == null || best == currentRecipe) return;
            if (efficiency > 0f && best.weight <= currentRecipe.weight) return;
            
            setCurrentRecipe(recipes.indexOf(best), true);
        }
        
        public Recipe currentAutoRecipe() {
            Recipe bestRecipe = null;
            float bestWeight = Float.NEGATIVE_INFINITY;
            
            outer:
            for (Recipe recipe : recipes) {
                if (!recipe.unlockedNow()) continue;
                
                if (recipe.input.hasItems()) for (ItemStack item : recipe.input.getItems())
                    if (items.get(item.item) < item.amount) continue outer;
                
                if (recipe.input.hasLiquids()) for (LiquidStack liquid : recipe.input.getLiquids())
                    if (liquids.get(liquid.liquid) < liquid.amount) continue outer;
                
                if (recipe.input.hasPower() && power.status < 0.99f) continue;
                if (recipe.input.hasHeat() && heat < recipe.input.heat) continue;
                if (recipe.input.hasPayloads() && !payloadInput.contains(recipe.input.getPayloads())) continue;
                
                if (recipe.weight > bestWeight) {
                    bestRecipe = recipe;
                    bestWeight = recipe.weight;
                }
            }
            
            return bestRecipe;
        }
        
        @Override
        public float calculateHeat(float[] sideHeat) {
            return super.calculateHeat(sideHeat);
        }
        
        @Override
        public void handlePayload(Building source, Payload payload) {
            this.payload = payload;
            this.payloadOutgoing = false;
            this.payVector.set(source).sub(this).clamp(-size * Vars.tilesize / 2f, -size * Vars.tilesize / 2f, size * Vars.tilesize / 2f, size * Vars.tilesize / 2f);
            this.payRotation = payload.rotation();
            
            updatePayload();
        }
        
        @Override
        public boolean canControlSelect(Unit unit) {
            return !unit.spawnedByCore && unit.type.allowedInPayloads && this.payload == null && acceptUnitPayload(unit) && unit.tileOn() != null && unit.tileOn().build == this;
        }
        
        @Override
        public void onControlSelect(Unit player) {
            float x = player.x;
            float y = player.y;
            handleUnitPayload(player, p -> payload = p);
            this.payVector.set(x, y).sub(this).clamp(-size * Vars.tilesize / 2f, -size * Vars.tilesize / 2f, size * Vars.tilesize / 2f, size * Vars.tilesize / 2f);
            this.payRotation = player.rotation();
        }
        
        @Override
        public boolean acceptItem(Building source, Item item) {
            if (!hasItems || items.get(item) >= itemCapacity) return false;
            if (!autoSelectRecipe) return currentRecipe != null && currentRecipe.input.acceptItem(item);
            
            for (Recipe recipe : recipes)
                if (recipe.unlockedNow() && recipe.input.acceptItem(item)) return true;
            return false;
        }
        
        @Override
        public boolean acceptLiquid(Building source, Liquid liquid) {
            if (!hasLiquids || liquids.get(liquid) >= liquidCapacity) return false;
            if (!autoSelectRecipe) return currentRecipe != null && currentRecipe.input.acceptLiquid(liquid);
            
            for (Recipe recipe : recipes)
                if (recipe.unlockedNow() && recipe.input.hasLiquids() && recipe.input.acceptLiquid(liquid)) return true;
            return false;
        }
        
        @Override
        public boolean acceptPayload(Building source, Payload payload) {
            if (this.payload != null) return false;
            
            int stored = payloadInput.get(payload.content());
            if (!autoSelectRecipe) return currentRecipe != null && stored < currentRecipe.input.getPayloadRequirements(payload);
            
            for (Recipe recipe : recipes) {
                if (stored < recipe.input.getPayloadRequirements(payload) && recipe.unlockedNow()) return true;
            }
            
            return false;
        }
        
        // TODO handle? give user choice?
        public boolean acceptUnitPayload(Unit unit) {
            return false;
        }
        
        @Override
        public int getMaximumAccepted(Item item) {
            return itemCapacity;
        }
        
        @Override
        public Vec2 getCommandPosition() { return commandPos; }
        
        @Override
        public void onCommand(Vec2 target) { commandPos = target; }
        
        @Override
        public void draw() {
            drawer.draw(this);
            
            // Draw payload input conveyors
            if (currentRecipe != null && currentRecipe.hasPayloads()) {
                if (currentRecipe.input.hasPayloads()) {
                    for (int i = 0; i < 4; i++) {
                        if (blends(i) && i != rotation) Draw.rect(inRegion, x, y, (i * 90) - 180);
                    }
                }
                if (currentRecipe.output.hasPayloads()) Draw.rect(outRegion, x, y, rotdeg());
                
                Draw.z(Layer.blockOver);
                drawPayload();
                
                Draw.z(Layer.blockOver + 0.1f);
                
                Draw.rect(topRegion, x, y);
            }
        }
        
        @Override
        public void drawLight() {
            super.drawLight();
            drawer.drawLight(this);
        }
        
        protected void setCurrentRecipe(int index) { setCurrentRecipe(index, true); }
        protected void setCurrentRecipe(int index, boolean showEffect) {
            if (index < 0 || index >= recipes.size) return;
            if (index == currentRecipeIndex && currentRecipe != null) return;
            
            currentRecipeIndex = index;
            setCurrentRecipe(recipes.get(index), showEffect);
        }
        protected void setCurrentRecipe(Recipe recipe, boolean showEffect) {
            currentRecipe = recipe;
            
            progress = 0f;
            if (showEffect) changeRecipeEffect.at(x, y, block.size, block);
        }
        
        @Override
        public float progress() {
            return Mathf.clamp(progress);
        }
        
        @Override
        public float totalProgress() { return totalProgress; }
        
        @Override
        public float warmup() { return warmup; }
        
        @Override
        public float heat() { return outputHeat; }
        
        @Override
        public float heatFrac() { return currentRecipe != null ? heat / Math.max(currentRecipe.input.heat, 0.01f) : 0f; }
        public float heatOutputFrac() { return currentRecipe != null ? outputHeat / Math.max(currentRecipe.output.heat, 0.01f) : 0f; }
        
        @Override
        public float[] sideHeat() { return sideHeat; }
        
        @Override
        public float heatRequirement() { return currentRecipe != null ? currentRecipe.input.heat : 0f; }
        
        public float warmupTarget() {
            if (currentRecipe == null) return 0f;
            if (!currentRecipe.input.hasHeat()) return 1f;
            
            return Mathf.clamp(heat / currentRecipe.input.heat);
        }
        
        @Override
        public PayloadSeq getPayloads() {
            return payloadInput;
        }
        
        public boolean blends(int direction){
            return PayloadBlock.blends(this, direction);
        }
        
        public void updatePayload(){
            if(payload != null){
                payload.set(x + payVector.x, y + payVector.y, payRotation);
            }
        }
        
        /** @return true if the payload is in position. */
        public boolean moveInPayload() {
            return moveInPayload(true);
        }
        /** @return true if the payload is in position. */
        public boolean moveInPayload(boolean rotate) {
            if(payload == null) return false;
            
            updatePayload();
            
            if(rotate) payRotation = Angles.moveToward(payRotation, block.rotate ? rotdeg() : 90f, payloadRotateSpeed * delta());
            payVector.approach(Vec2.ZERO, payloadSpeed * delta());
            
            return hasArrived();
        }
        
        public void moveOutPayload() {
            if(payload == null) return;
            
            updatePayload();
            
            Vec2 dest = Tmp.v1.trns(rotdeg(), size * Vars.tilesize/2f);
            
            payRotation = Angles.moveToward(payRotation, rotdeg(), payloadRotateSpeed * delta());
            payVector.approach(dest, payloadSpeed * delta());
            
            Building front = front();
            boolean canDump = front == null || !front.tile.solid();
            boolean canMove = front != null && (front.block.outputsPayload || front.block.acceptsPayload);
            
            if(canDump && !canMove) pushOutput(payload, 1f - (payVector.dst(dest) / (size * Vars.tilesize / 2f)));
            
            if(payVector.within(dest, 0.001f)) {
                payVector.clamp(-size * Vars.tilesize / 2f, -size * Vars.tilesize / 2f, size * Vars.tilesize / 2f, size * Vars.tilesize / 2f);
                
                if(canMove) {
                    if (movePayload(payload)) payload = null;
                } else if(canDump) dumpPayload();
            }
        }
        
        public void spawnOutputPayload() {
            for (PayloadStack stack : currentRecipe.output.getPayloads()) {
                if (payloadOutput.get(stack.item) > 0) {
                    Payload created = null;
                    if (stack.item instanceof Block b) created = new BuildPayload(b, team);
                    else if (stack.item instanceof UnitType u) {
                        created = new UnitPayload(u.create(team));
                        
                        Unit un = ((UnitPayload) created).unit;
                        if (commandPos != null && un.isCommandable()) un.command().commandPosition(commandPos);
                    }
                    if (created == null) continue;
                    
                    created.set(x, y, rotdeg());
                    this.payload = created;
                    this.payloadOutgoing = true;
                    this.payVector.set(0f, 0f);
                    this.payRotation = rotdeg();
                    payloadOutput.remove(stack.item, 1);
                    break;
                }
            }
        }
        
        public void dumpPayload(){
            //translate payload forward slightly
            float tx = Angles.trnsx(payload.rotation(), 0.1f), ty = Angles.trnsy(payload.rotation(), 0.1f);
            payload.set(payload.x() + tx, payload.y() + ty, payload.rotation());
            
            if(payload.dump()){
                payload = null;
            }else{
                payload.set(payload.x() - tx, payload.y() - ty, payload.rotation());
            }
        }
        
        public boolean hasArrived(){
            return payVector.isZero(0.01f);
        }
        
        public void drawPayload(){
            if(payload != null){
                updatePayload();
                
                Draw.z(Layer.blockOver);
                payload.draw();
            }
        }
        
        @Override
        public float getPowerProduction() {
            if (currentRecipe == null || !currentRecipe.output.hasPower()) return 0f;
            return currentRecipe.output.power * efficiency;
        }
        
        @Override
        public void buildConfiguration(Table table) {
            if (autoSelectRecipe) return;
            
            MenuTypes.forPlayer(menuType).build(table, this);
        }
        
        @Override
        public void displayBars(Table table) {
            Recipe shownRecipe = currentRecipe;
            table.update(() -> {
                if (currentRecipe == shownRecipe) return;
                table.clearChildren();
                displayBars(table);
            });
            if (currentRecipe == null) return;
            
            var liquidBarPos = barMap.get("liquid");
            boolean liquidAdded = false;
            for (Func<Building, Bar> bar : this.block.listBars()) {
                if (currentRecipe.hasLiquids() && !liquidAdded && bar == liquidBarPos) {
                    Seq<Liquid> shown = new Seq<>();
                    for (LiquidStack liquid : currentRecipe.input.getLiquids())
                        if (!shown.contains(liquid.liquid)) shown.add(liquid.liquid);
                    for (LiquidStack liquid : currentRecipe.output.getLiquids())
                        if (!shown.contains(liquid.liquid)) shown.add(liquid.liquid);
                    
                    for (Liquid liquid : shown)  {
                        table.add(new Bar(
                            () -> liquid.localizedName,
                            liquid::barColor,
                            () -> this.liquids.get(liquid) / liquidCapacity
                        )).growX();
                        table.row();
                    }
                    
                    liquidAdded = true;
                    continue;
                }
                
                Bar result = bar.get(this);
                if (result != null) {
                    table.add(result).growX();
                    table.row();
                }
            }
        }
        
        @Override
        public double sense(LAccess sensor) {
            if (sensor == LAccess.progress) return progress;
            return super.sense(sensor);
        }
        
        @Override
        public void write(Writes write) {
            super.write(write);
            write.f(progress);
            write.f(warmup);
            write.f(heat);
            write.f(outputHeat);
            
            Payload.write(payload, write);
            payloadInput.write(write);
            payloadOutput.write(write);
            write.bool(payloadOutgoing);
            write.f(payVector.x);
            write.f(payVector.y);
            write.f(payRotation);
            TypeIO.writeVecNullable(write, commandPos);
            
            write.i(seed);
            
            write.i(currentRecipeIndex);
        }
        
        @Override
        public void read(Reads read, byte revision) {
            super.read(read, revision);
            progress = read.f();
            warmup = read.f();
            heat = read.f();
            outputHeat = read.f();
            
            if (revision >= 1) {
                payload = Payload.read(read);
                payloadInput.read(read);
                payloadOutput.read(read);
                if (payloadInput == NO_PAYLOADS) {
                    // The save can still have payloads if the modder removed the last payload recipe.
                    NO_PAYLOADS.clear();
                    payload = null;
                }
                payloadOutgoing = read.bool();
                payVector.set(read.f(), read.f());
                payRotation = read.f();
                if (revision >= 2) commandPos = TypeIO.readVecNullable(read);
                
                seed = read.i();
            }
            
            int index = read.i();
            if (index < 0 || index >= recipes.size) {
                Log.warn("[MultiCrafter] '@' at (@, @) received recipe index @, but it only has @ recipes. Using the closest one.",
                    block.name, tile.x, tile.y, index, recipes.size);
                index = Mathf.clamp(index, 0, recipes.size - 1);
            }
            
            float savedProgress = progress;
            setCurrentRecipe(index, false);
            progress = savedProgress;
        }
        
        @Override
        public byte version() { return 2; }
    }
    
    @Override
    public void setBars() {
        super.setBars();
        
        removeBar("power");
        removeBar("liquid");
        
        addBar("liquid", b -> null);
        
        addBar("power", (MultiCrafterBuild b) -> {
            if (b.currentRecipe == null || !b.currentRecipe.input.hasPower() || consPower == null) {
                return null;
            }
            
            return new Bar(
                consPower.buffered ? Core.bundle.format("bar.poweramount", Float.isNaN(b.power.status * consPower.capacity) ? "<ERROR>" : UI.formatAmount((int) (b.power.status * consPower.capacity))) :
                    "bar.power",
                Pal.powerBar,
                () -> b.efficiency
            );
        });
        addBar("power-output", (MultiCrafterBuild b) -> {
            if (b.currentRecipe == null || !b.currentRecipe.output.hasPower()) {
                return null;
            }
            
            return new Bar(
                () -> Core.bundle.format("bar.poweroutput", Strings.fixed(b.getPowerProduction() * 60f * b.timeScale(), 1)),
                () -> Pal.powerBar,
                () -> b.efficiency
            );
        });
        addBar("heat", (MultiCrafterBuild b) -> {
            if (b.currentRecipe == null || !b.currentRecipe.input.hasHeat()) {
                return null;
            }
            
            return new Bar(
                () -> Core.bundle.format("bar.heatpercent", (int) (b.heat + 0.01f), (int) (b.efficiencyScale() * 100 + 0.01f)),
                () -> Pal.lightOrange,
                b::heatFrac
            );
        });
        addBar("heat-output", (MultiCrafterBuild b) -> {
            if (b.currentRecipe == null || !b.currentRecipe.output.hasHeat()) {
                return null;
            }
            
            return new Bar(
                "bar.heat",
                Pal.lightOrange,
                b::heatOutputFrac
            );
        });
        
        addBar("progress", b -> new Bar(
            "bar.loadprogress",
            Pal.accent,
            b::progress
        ));
    }
    
    @Override
    public void setStats() {
        super.setStats();
        
        stats.add(Stat.output, table -> {
            // Add a toggle to show in per second or total amount
            table.row();
            boolean perSecond = Core.settings.getBool("multicrafter.show-per-second");
            table.check("@ui.show-per-second", perSecond, b -> {
                Core.settings.put("multicrafter.show-per-second", b);
                Vars.ui.content.show(this);
            });
            table.row();
            
            for (Recipe recipe : recipes) {
                table.add(recipe.buildTable(this, hasAttribute(), perSecond)).pad(4f).grow();
                table.row();
            }
            
            table.row();
            table.defaults().grow();
        });
    }
    
    protected boolean hasAttribute() { return false; }
}
