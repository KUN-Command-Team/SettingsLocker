package slke2e;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod("settingslocker_e2e")
public class NeoForgeEntry {
    public NeoForgeEntry() {
        if (FMLEnvironment.getDist() == Dist.CLIENT) Scenario.start();
    }
}
