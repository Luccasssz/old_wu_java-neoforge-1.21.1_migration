package functionhook.oldwu.component;

import functionhook.oldwu.Old_Wu_java;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS =
        DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Old_Wu_java.MOD_ID);

    // The marker expires even if the phone was dropped or put in a container.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> PHONE_PLAYING_UNTIL =
        COMPONENTS.register("phone_playing_until", () -> DataComponentType.<Long>builder()
            .networkSynchronized(ByteBufCodecs.VAR_LONG).build());

    private ModDataComponents() {}
}
