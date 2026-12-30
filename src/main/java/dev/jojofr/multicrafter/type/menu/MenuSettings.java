package dev.jojofr.multicrafter.type.menu;

import arc.Core;
import arc.graphics.Color;
import arc.scene.ui.layout.Table;
import mindustry.ui.Styles;
import mindustry.ui.dialogs.SettingsMenuDialog.SettingsTable;

public final class MenuSettings extends SettingsTable.Setting {
    public MenuSettings() { super(MenuTypes.SETTING); }
    
    @Override
    public void add(SettingsTable table) {
        table.add(title).left().padTop(8f).row();
        table.add(description).color(Color.lightGray).wrap().width(420f).left().padBottom(8f).row();
        
        table.table(choices -> {
            choices.defaults().size(420f, 48f);
            addChoice(choices, "auto", "");
            for (MenuTypes types : MenuTypes.values()) addChoice(choices, types.name, types.name);
        }).left().row();
    }
    
    private void addChoice(Table choices, String key, String value) {
        choices.button("@multicrafter.menu." + key, Styles.flatTogglet, () -> Core.settings.put(name, value))
            .checked(button -> Core.settings.getString(name, "").equals(value)).row();
    }
}
