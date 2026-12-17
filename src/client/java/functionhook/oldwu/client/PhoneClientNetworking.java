package functionhook.oldwu.client;

import functionhook.oldwu.Old_Wu_java;
import functionhook.oldwu.client.render.PhonePlaybackHud;
import functionhook.oldwu.client.screen.LaowuPhoneScreen;
import functionhook.oldwu.item.ModItems;
import functionhook.oldwu.network.PhoneNetworking;
import functionhook.oldwu.sound.ModSounds;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Old_Wu_java.MOD_ID, value = Dist.CLIENT)
public final class PhoneClientNetworking {
    private static int playingSongIndex = -1;

    private PhoneClientNetworking() {}

    @SubscribeEvent
    public static void openPhone(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide() && event.getItemStack().is(ModItems.LAOWU_PHONE.get())) {
            Minecraft.getInstance().setScreen(new LaowuPhoneScreen());
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        playingSongIndex = -1;
    }

    @SubscribeEvent
    public static void renderPlayback(RenderGuiEvent.Post event) {
        PhonePlaybackHud.render(event.getGuiGraphics());
    }

    public static void receiveSnapshot(PhoneNetworking.SnapshotPayload payload) {
        if (Minecraft.getInstance().screen instanceof LaowuPhoneScreen screen) {
            screen.onSnapshot(payload);
        }
    }

    public static void receivePlayback(PhoneNetworking.PlaybackPayload payload) {
        int index = payload.soundIndex();
        playingSongIndex = payload.playing() && index >= 0 && index < ModSounds.phoneAudioCount() ? index : -1;
        if (Minecraft.getInstance().screen instanceof LaowuPhoneScreen screen) {
            screen.onPlaybackState(payload);
        }
    }

    public static boolean isPhoneAudioPlaying() {
        return playingSongIndex >= 0;
    }

    public static int getPlayingSongIndex() {
        return playingSongIndex;
    }

    public static void requestSnapshot() {
        PacketDistributor.sendToServer(new PhoneNetworking.RequestPayload());
    }

    public static void playSong(int soundIndex) {
        PacketDistributor.sendToServer(new PhoneNetworking.SongPayload(soundIndex));
    }

    public static void saveCat(UUID catId, String name, int level, int goodValue, boolean tamed, String ownerId) {
        PacketDistributor.sendToServer(new PhoneNetworking.EditCatPayload(catId, name, level, goodValue, tamed, ownerId));
    }
}
