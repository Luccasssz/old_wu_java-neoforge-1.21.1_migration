package functionhook.oldwu.item;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import functionhook.oldwu.component.ModDataComponents;

/**
 * 老吴牌手机。右键打开手机界面（由客户端入口的 RightClickItem 事件 完成），
 * 音频播放/拱火与自定义猫属性均通过界面里的按钮触发。
 */
public class LaowuPhoneItem extends Item {
	public LaowuPhoneItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		// 界面由客户端打开；这里返回 SUCCESS 避免右击继续穿透到方块或副手逻辑。
		return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public boolean isFoil(ItemStack stack) {
		Level level = Minecraft.getInstance().level;
		Long endsAtTick = stack.get(ModDataComponents.PHONE_PLAYING_UNTIL.get());
		return (level != null && endsAtTick != null && level.getGameTime() < endsAtTick) || super.isFoil(stack);
	}
}
