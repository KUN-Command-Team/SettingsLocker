package slke2e;

import net.fabricmc.api.ClientModInitializer;

public class FabricEntry implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Scenario.start();
    }
}
