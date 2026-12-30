package slke2e;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod("settingslocker_e2e")
public class ForgeEntry {
    public ForgeEntry() {
        if (FMLEnvironment.dist == Dist.CLIENT) Scenario.start();
    }
}
