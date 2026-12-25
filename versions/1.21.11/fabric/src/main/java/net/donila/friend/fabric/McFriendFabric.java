package net.donila.friend.fabric;

import net.donila.friend.McFriend;
import net.donila.friend.module.emotecraft.EmotecraftBridge;
import net.donila.friend.platform.Platform;
import net.fabricmc.api.ModInitializer;

/**
 * Fabric entrypoint. Installs the loader services and then runs the shared initialisation,
 * so nothing under {@code common/} has to know which loader it is running on.
 */
public final class McFriendFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        Platform.install(new FabricPlatform());
        McFriend.init(EmotecraftBridge::register);
        net.donila.friend.module.exposure.ExposureModule.register(null, "fabric");
        // The class itself is made of classes of that mod, so it may not even be touched without it.
        if (Platform.get().isModLoaded("plasmovoice")) {
            net.donila.friend.module.voice.PlasmoVoice.register();
        }
    }
}
