package botamochi129.bte.mod;

import botamochi129.bte.mod.data.ManualReverserAccess;
import botamochi129.bte.mod.packet.PacketSetManualReverser;
import botamochi129.bte.mod.registry.BTERegistryClient;
import org.mtr.mapping.holder.KeyBinding;

/** Client key bindings for the four cab reverser positions. */
public final class ManualReverserKeyBindings {
    private ManualReverserKeyBindings() {
    }

    public static void register() {
        KeyBinding cut = BTERegistryClient.REGISTRY_CLIENT.registerKeyBinding("key.bte.reverser.cut", 90, "key.categories.bte.manual");       // Z
        KeyBinding neutral = BTERegistryClient.REGISTRY_CLIENT.registerKeyBinding("key.bte.reverser.neutral", 88, "key.categories.bte.manual"); // X
        KeyBinding forward = BTERegistryClient.REGISTRY_CLIENT.registerKeyBinding("key.bte.reverser.forward", 67, "key.categories.bte.manual"); // C
        KeyBinding reverse = BTERegistryClient.REGISTRY_CLIENT.registerKeyBinding("key.bte.reverser.reverse", 86, "key.categories.bte.manual"); // V

        BTERegistryClient.REGISTRY_CLIENT.eventRegistryClient.registerEndClientTick(() -> {
            while (cut.wasPressed()) send(ManualReverserAccess.BTE_REVERSER_CUT);
            while (neutral.wasPressed()) send(ManualReverserAccess.BTE_REVERSER_NEUTRAL);
            while (forward.wasPressed()) send(ManualReverserAccess.BTE_REVERSER_FORWARD);
            while (reverse.wasPressed()) send(ManualReverserAccess.BTE_REVERSER_REVERSE);
        });
    }

    private static void send(int position) {
        BTERegistryClient.sendPacketToServer(new PacketSetManualReverser(position));
    }
}
