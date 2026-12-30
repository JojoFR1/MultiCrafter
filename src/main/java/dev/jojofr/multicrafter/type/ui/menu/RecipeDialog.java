package dev.jojofr.multicrafter.type.ui.menu;

import arc.Core;
import arc.graphics.Color;
import arc.scene.ui.layout.Table;
import arc.struct.Seq;
import arc.util.Nullable;
import arc.util.Scaling;
import dev.jojofr.multicrafter.MultiCrafterBlock;
import dev.jojofr.multicrafter.type.IOEntry;
import dev.jojofr.multicrafter.type.Recipe;
import dev.jojofr.multicrafter.world.AttributeMultiCrafterBlock;
import mindustry.Vars;
import mindustry.ctype.UnlockableContent;
import mindustry.gen.Icon;
import mindustry.gen.Tex;
import mindustry.graphics.Pal;
import mindustry.type.Item;
import mindustry.type.Liquid;
import mindustry.ui.Bar;
import mindustry.ui.Styles;
import mindustry.ui.dialogs.BaseDialog;

import java.util.Locale;

/** Detailed fullscreen dialog. A list on one side, and everything about the selected recipe on the other side. */
public class RecipeDialog extends BaseDialog {
    private static final int MIN_RECIPES_TO_SEARCH = 8;
    private static final float LIST_WIDTH = 360f;
    
    /** Created the first time it is needed, and reused afterwards. */
    private static @Nullable RecipeDialog instance;
    
    private final Table list = new Table();
    private final Table details = new Table();
    private String search = "";
    /** The crafter being configured, or {@code null} while the dialog is closed. */
    private @Nullable MultiCrafterBlock.MultiCrafterBuild build;
    /** The recipe being shown. */
    private int shown;
    
    private RecipeDialog() {
        super("");
        
        addCloseButton(160f);
        buttons.button("@sectors.select", Icon.ok, this::select).size(160f, 64f)
            .disabled(b -> build == null || build.currentRecipeIndex == shown);
        
        resized(this::rebuild);
        update(() -> { if (build != null && !build.isValid()) hide(); });
        hidden(() -> {
            build = null;
            cont.clear();
            list.clear();
            details.clear();
        });
    }
    
    /** Adds the small button that opens the dialog, with the curren recipe on it */
    public static void addButton(Table table, MultiCrafterBlock.MultiCrafterBuild build) {
        table.button(button -> {
            RecipeUI.addTitle(button, build.currentRecipe);
            button.image(Icon.pencil).size(24f).scaling(Scaling.fit).padRight(8f);
        }, Styles.clearTogglet, () -> {
            Vars.control.input.config.hideConfig();
            if (instance == null) instance = new RecipeDialog();
            instance.show(build);
        }).size(240f, 48f);
    }
    
    private void show(MultiCrafterBlock.MultiCrafterBuild build) {
        this.build = build;
        this.shown = build.currentRecipeIndex;
        this.search = "";
        
        title.setText(build.block.localizedName);
        rebuild();
        show();
    }
    
    private void select() {
        build.configure(shown);
        hide();
    }
    
    private Seq<Recipe> recipes() {
        return ((MultiCrafterBlock) build.block).recipes;
    }
    
    private void rebuild() {
        if (build == null) return;
        boolean portrait = Core.graphics.isPortrait();
        
        cont.clear();
        cont.table(side -> {
            if (recipes().size >= MIN_RECIPES_TO_SEARCH) {
                side.table(bar -> {
                    bar.image(Icon.zoom).padRight(8f);
                    bar.field(search, text -> {
                        search = text;
                        rebuildList();
                    }).growX().get().setMessageText("@players.search");
                }).growX().padBottom(8f).row();
            }
            side.pane(Styles.smallPane, list).scrollX(false).width(LIST_WIDTH + 24f);
        }).maxHeight(portrait ? 260f : Float.MAX_VALUE).top().pad(8f);
        
        if (portrait) cont.row();
        cont.pane(Styles.smallPane, details).scrollX(false).width(portrait ? LIST_WIDTH + 24f : 440f).growY().top().pad(8f);
        
        rebuildList();
        rebuildDetails();
    }
    
    private void rebuildList() {
        list.clear();
        list.top().defaults().size(LIST_WIDTH, 44f);
        
        Seq<Recipe> recipes = recipes();
        for (int i = 0; i < recipes.size; i++) {
            Recipe recipe = recipes.get(i);
            int index = i;
            if (!recipe.unlockedNow()) {
                if (search.isEmpty()) list.button("@locked", Icon.lock, Styles.clearTogglet, () -> {}).disabled(true).row();
                continue;
            }
            if (!matchesSearch(recipe)) continue;
            
            list.button(button -> {
                RecipeUI.addTitle(button, recipe);
                RecipeUI.addResources(button, Resource.of(recipe, recipe.input));
                button.image(Icon.okSmall).color(Pal.accent).padRight(6f).visible(() -> build != null && build.currentRecipeIndex == index);
            }, Styles.clearTogglet, () -> {
                shown = index;
                rebuildDetails();
            }).checked(b -> shown == index).row();
        }
    }
    
    /** @return whether the recipe makes or needs what the player is searching for. */
    private boolean matchesSearch(Recipe recipe) {
        String text = search.toLowerCase(Locale.ROOT);
        return recipe.localizedName.toLowerCase(Locale.ROOT).contains(text)
            || Resource.of(recipe, recipe.input).contains(input -> input.name.toLowerCase(Locale.ROOT).contains(text));
    }
    
    private void rebuildDetails() {
        Recipe recipe = recipes().get(shown);
        
        details.clear();
        details.background(Styles.black5).margin(12f).top().left();
        details.defaults().growX().left();
        
        details.table(header -> {
            header.image(recipe.displayIcon()).size(48f).scaling(Scaling.fit).padRight(12f);
            header.add(recipe.localizedName).color(Pal.accent).wrap().growX();
            header.add(Resource.format(recipe.craftTime / 60f) + " " + Core.bundle.get("unit.seconds")).padLeft(8f);
        }).row();
        if (recipe.description != null) details.add(recipe.description).color(Color.lightGray).wrap().padTop(8f).row();
        
        if (build.currentRecipeIndex == shown) {
            details.add(new Bar(
                () -> Core.bundle.get("bar.loadprogress"),
                () -> Pal.accent,
                () -> build == null ? 0f : build.progress
            )).height(20f).padTop(12f).row();
        }
        
        addSection("@stat.input", recipe, recipe.input);
        addSection("@stat.output", recipe, recipe.output);
        
        if (build.block instanceof AttributeMultiCrafterBlock block) {
            int efficiency = (int) (block.efficiencyAt(recipe, build.tile.x, build.tile.y) * 100f);
            details.add(Core.bundle.format("bar.efficiency", efficiency)).color(Pal.lightOrange).padTop(12f).row();
        }
    }
    
    /** Adds a title, then one line per resource: name, amount per craft, per second. */
    private void addSection(String title, Recipe recipe, IOEntry entry) {
        Seq<Resource> resources = Resource.of(recipe, entry);
        if (resources.isEmpty()) return;
        
        details.add(title).color(Color.lightGray).padTop(12f).row();
        details.image(Tex.whiteui).color(Pal.gray).height(3f).padTop(2f).padBottom(4f).row();
        details.table(lines -> {
            for (Resource resource : resources) {
                lines.image(resource.icon).color(resource.color).size(28f).scaling(Scaling.fit).pad(3f, 0f, 3f, 8f);
                lines.add(resource.name).growX().left();
                lines.add(resource.amount).right().padLeft(8f);
                lines.add(resource.rate).color(Color.lightGray).right().padLeft(20f);
                if (resource.content == null) lines.add();
                else lines.label(() -> stored(resource.content)).color(Color.gray).right().padLeft(20f);
                lines.row();
            }
        }).row();
    }
    
    /** @return how much of this content the crafter has, compared to what it can hold. */
    private String stored(UnlockableContent content) {
        if (build == null) return "";
        if (content instanceof Item item) return build.items.get(item) + "/" + build.block.itemCapacity;
        if (content instanceof Liquid liquid) return Resource.format((int) build.liquids.get(liquid)) + "/" + Resource.format((int) build.block.liquidCapacity);
        return String.valueOf(build.payloadInput.get(content));
    }
}
