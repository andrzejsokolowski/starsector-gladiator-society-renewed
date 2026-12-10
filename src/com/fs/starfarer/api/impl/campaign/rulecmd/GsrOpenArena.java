package com.fs.starfarer.api.impl.campaign.rulecmd;

import java.util.List;
import java.util.Map;

import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.util.Misc.Token;

import gladiatorrenewed.dialog.ArenaDialog;

/** Rule command (rules.csv): opens the arena menu from the Gladiator Society Arena station's dialog. */
public class GsrOpenArena extends BaseCommandPlugin {

    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Token> params, Map<String, MemoryAPI> memoryMap) {
        if (dialog == null) return false;
        ArenaDialog arena = new ArenaDialog(dialog.getPlugin(), memoryMap);
        dialog.setPlugin(arena);
        arena.init(dialog);
        return true;
    }
}
