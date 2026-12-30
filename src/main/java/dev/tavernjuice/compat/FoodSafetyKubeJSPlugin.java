package dev.tavernjuice.compat;

import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.latvian.mods.kubejs.script.ScriptManager;

public final class FoodSafetyKubeJSPlugin implements KubeJSPlugin {
    @Override
    public void registerBindings(BindingRegistry bindings) {
        if (bindings.type().isServer()) bindings.add("FoodSafety", FoodSafetyScripts.API);
    }

    @Override
    public void beforeScriptsLoaded(ScriptManager manager) {
        if (manager.scriptType.isServer()) FoodSafetyScripts.API.beforeScriptsLoaded();
    }

    @Override
    public void afterScriptsLoaded(ScriptManager manager) {
        if (manager.scriptType.isServer()) FoodSafetyScripts.API.afterScriptsLoaded();
    }
}
