package functionhook.oldwu.network;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import functionhook.oldwu.client.PhoneClientNetworking;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Cat;

import functionhook.oldwu.Old_Wu_java;
import functionhook.oldwu.audio.PhoneAudioPlayback;
import functionhook.oldwu.cat.CatLeveling;
import functionhook.oldwu.cat.CatMatingLogic;
import functionhook.oldwu.cat.GoodCatLogic;
import functionhook.oldwu.item.ModItems;
import functionhook.oldwu.sound.ModSounds;

/**
 * “老吴牌手机”的网络协议与服务端处理。
 *
 * <p>全部判定、寻猫、播放音频、修改猫属性都在服务端完成；客户端只发请求并展示服务端快照。
 */
public final class PhoneNetworking {
	/** 手机主界面最多列出的猫数量（按离玩家从近到远）。 */
	public static final int MAX_SNAPSHOT_CATS = 64;
	/** 手机能读取/修改的猫的最大距离（格）。 */
	public static final double MAX_CAT_RANGE = 64.0;
	/** 名字输入框/服务端允许的自定义名字最大长度。 */
	public static final int MAX_NAME_LENGTH = 32;

	private PhoneNetworking() {
	}

	public static void register(RegisterPayloadHandlersEvent event) {
		var registrar = event.registrar("1");
		registrar.playToServer(SongPayload.TYPE, SongPayload.CODEC, (payload, context) -> {
			if (context.player() instanceof ServerPlayer player) {
				handleSong(player, payload.soundIndex());
			}
		});
		registrar.playToServer(RequestPayload.TYPE, RequestPayload.CODEC, (payload, context) -> {
			if (context.player() instanceof ServerPlayer player) {
				sendSnapshot(player);
			}
		});
		registrar.playToServer(EditCatPayload.TYPE, EditCatPayload.CODEC, (payload, context) -> {
			if (context.player() instanceof ServerPlayer player) {
				handleEdit(player, payload);
			}
		});
		registrar.playToClient(SnapshotPayload.TYPE, SnapshotPayload.CODEC,
			(payload, context) -> PhoneClientNetworking.receiveSnapshot(payload));
		registrar.playToClient(PlaybackPayload.TYPE, PlaybackPayload.CODEC,
			(payload, context) -> PhoneClientNetworking.receivePlayback(payload));
	}

	// ------------------------------------------------------------------
	// C2S：客户端 -> 服务端
	// ------------------------------------------------------------------

	public record SongPayload(int soundIndex) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<SongPayload> TYPE =
			new CustomPacketPayload.Type<>(Old_Wu_java.id("phone_song"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SongPayload> CODEC = StreamCodec.of(
			(buf, payload) -> buf.writeVarInt(payload.soundIndex()),
			buf -> new SongPayload(buf.readVarInt())
		);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record RequestPayload() implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<RequestPayload> TYPE =
			new CustomPacketPayload.Type<>(Old_Wu_java.id("phone_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, RequestPayload> CODEC = StreamCodec.of(
			(buf, payload) -> {
			},
			buf -> new RequestPayload()
		);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * 服务端通知客户端手机音频的播放状态。{@code playing=false} 时 {@code soundIndex} 为 -1。
	 */
	public record PlaybackPayload(boolean playing, int soundIndex) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<PlaybackPayload> TYPE =
			new CustomPacketPayload.Type<>(Old_Wu_java.id("phone_playback"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PlaybackPayload> CODEC = StreamCodec.of(
			(buf, payload) -> {
				buf.writeBoolean(payload.playing());
				buf.writeVarInt(payload.soundIndex());
			},
			buf -> new PlaybackPayload(buf.readBoolean(), buf.readVarInt())
		);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * 保存一只猫的自定义属性。{@code ownerId} 为空串表示无主；{@code name} 为空串表示恢复默认名。
	 */
	public record EditCatPayload(UUID catId, String name, int level, int goodValue, boolean tamed, String ownerId)
		implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<EditCatPayload> TYPE =
			new CustomPacketPayload.Type<>(Old_Wu_java.id("phone_edit_cat"));
		public static final StreamCodec<RegistryFriendlyByteBuf, EditCatPayload> CODEC = StreamCodec.of(
			(buf, payload) -> {
				buf.writeUUID(payload.catId());
				buf.writeUtf(payload.name(), MAX_NAME_LENGTH);
				buf.writeVarInt(payload.level());
				buf.writeVarInt(payload.goodValue());
				buf.writeBoolean(payload.tamed());
				buf.writeUtf(payload.ownerId(), 40);
			},
			buf -> new EditCatPayload(buf.readUUID(), buf.readUtf(MAX_NAME_LENGTH), buf.readVarInt(),
				buf.readVarInt(), buf.readBoolean(), buf.readUtf(40))
		);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	// ------------------------------------------------------------------
	// S2C：服务端 -> 客户端快照
	// ------------------------------------------------------------------

	public record CatEntry(
		UUID id,
		String displayName,
		String customName,
		int level,
		int goodValue,
		boolean tamed,
		String ownerId,
		String ownerName,
		int distance
	) {
	}

	public record PlayerEntry(UUID id, String name) {
	}

	public record SnapshotPayload(List<CatEntry> cats, List<PlayerEntry> players) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<SnapshotPayload> TYPE =
			new CustomPacketPayload.Type<>(Old_Wu_java.id("phone_snapshot"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SnapshotPayload> CODEC = StreamCodec.of(
			(buf, payload) -> {
				buf.writeVarInt(payload.cats().size());
				for (CatEntry cat : payload.cats()) {
					buf.writeUUID(cat.id());
					buf.writeUtf(truncate(cat.displayName(), 256), 256);
					buf.writeUtf(truncate(cat.customName(), MAX_NAME_LENGTH), MAX_NAME_LENGTH);
					buf.writeVarInt(cat.level());
					buf.writeVarInt(cat.goodValue());
					buf.writeBoolean(cat.tamed());
					buf.writeUtf(cat.ownerId(), 40);
					buf.writeUtf(truncate(cat.ownerName(), 256), 256);
					buf.writeVarInt(cat.distance());
				}
				buf.writeVarInt(payload.players().size());
				for (PlayerEntry player : payload.players()) {
					buf.writeUUID(player.id());
					buf.writeUtf(player.name(), 256);
				}
			},
			buf -> {
				int catCount = buf.readVarInt();
				if (catCount < 0 || catCount > MAX_SNAPSHOT_CATS) {
					throw new IllegalArgumentException("Invalid phone cat count: " + catCount);
				}
				List<CatEntry> cats = new ArrayList<>(catCount);
				for (int i = 0; i < catCount; i++) {
					cats.add(new CatEntry(
						buf.readUUID(),
						buf.readUtf(256),
						buf.readUtf(MAX_NAME_LENGTH),
						buf.readVarInt(),
						buf.readVarInt(),
						buf.readBoolean(),
						buf.readUtf(40),
						buf.readUtf(256),
						buf.readVarInt()
					));
				}
				int playerCount = buf.readVarInt();
				if (playerCount < 0 || playerCount > buf.readableBytes() / 17) {
					throw new IllegalArgumentException("Invalid phone player count: " + playerCount);
				}
				List<PlayerEntry> players = new ArrayList<>(playerCount);
				for (int i = 0; i < playerCount; i++) {
					players.add(new PlayerEntry(buf.readUUID(), buf.readUtf(256)));
				}
				return new SnapshotPayload(List.copyOf(cats), List.copyOf(players));
			}
		);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	// ------------------------------------------------------------------
	// 服务端处理
	// ------------------------------------------------------------------

	private static boolean holdsPhone(ServerPlayer player) {
		return player.getMainHandItem().is(ModItems.LAOWU_PHONE.get())
			|| player.getOffhandItem().is(ModItems.LAOWU_PHONE.get());
	}

	private static void handleSong(ServerPlayer player, int soundIndex) {
		if (!holdsPhone(player) || !(player.level() instanceof ServerLevel level)) {
			return;
		}
		if (soundIndex < 0 || soundIndex >= ModSounds.phoneAudioCount()) {
			return;
		}

		if (!PhoneAudioPlayback.start(player, level, soundIndex)) {
			player.displayClientMessage(Component.literal("正在播放音频，请等待当前音频播放结束。"), true);
			return;
		}

		int affected = CatMatingLogic.provokeByPhone(level, player);
		String result;
		if (affected == 2) {
			result = "拱火成功：两只猫开始对峙！";
		} else if (affected == 1) {
			result = "拱火成功：它单独进入了对峙。";
		} else {
			result = "附近没有能被拱火的猫。";
		}
		String songLabel = "老吴音频 " + (soundIndex + 1) + " / " + ModSounds.phoneAudioCount();
		player.displayClientMessage(Component.literal("正在播放音频：" + songLabel + " · " + result), true);
	}

	public static void sendPlaybackState(ServerPlayer player, boolean playing, int soundIndex) {
		PacketDistributor.sendToPlayer(player, new PlaybackPayload(playing, soundIndex));
	}

	private static void sendSnapshot(ServerPlayer player) {
		if (!holdsPhone(player) || !(player.level() instanceof ServerLevel level)) {
			return;
		}

		List<Cat> nearby = new ArrayList<>(level.getEntitiesOfClass(Cat.class,
			player.getBoundingBox().inflate(MAX_CAT_RANGE),
			cat -> cat.isAlive() && !cat.isRemoved() && cat.distanceToSqr(player) <= MAX_CAT_RANGE * MAX_CAT_RANGE));
		nearby.sort(Comparator.comparingDouble(cat -> cat.distanceToSqr(player)));
		if (nearby.size() > MAX_SNAPSHOT_CATS) {
			nearby = nearby.subList(0, MAX_SNAPSHOT_CATS);
		}

		MinecraftServer server = level.getServer();
		List<CatEntry> cats = new ArrayList<>(nearby.size());
		for (Cat cat : nearby) {
			cats.add(toCatEntry(server, player, cat));
		}
		List<PlayerEntry> players = new ArrayList<>();
		for (ServerPlayer online : server.getPlayerList().getPlayers()) {
			players.add(new PlayerEntry(online.getUUID(), online.getName().getString()));
		}
		PacketDistributor.sendToPlayer(player, new SnapshotPayload(List.copyOf(cats), List.copyOf(players)));
		PhoneAudioPlayback.sendCurrentState(player);
	}

	private static CatEntry toCatEntry(MinecraftServer server, ServerPlayer viewer, Cat cat) {
		String customName = cat.getCustomName() == null ? "" : cat.getCustomName().getString();
		String ownerId = "";
		String ownerName = "";
		UUID ownerUuid = cat.getOwnerUUID();
		if (ownerUuid != null) {
			ownerId = ownerUuid.toString();
			ServerPlayer online = server.getPlayerList().getPlayer(ownerUuid);
			var owner = cat.getOwner();
			if (online != null) {
				ownerName = online.getName().getString();
			} else if (owner != null) {
				ownerName = owner.getName().getString();
			} else {
				ownerName = "离线:" + ownerId.substring(0, 8);
			}
		}

		int goodValue = Math.max(0, GoodCatLogic.getGoodValue(cat));
		int distance = (int) Math.round(Math.sqrt(cat.distanceToSqr(viewer)));
		return new CatEntry(cat.getUUID(), cat.getName().getString(), customName,
			CatLeveling.getLevel(cat), goodValue, cat.isTame(), ownerId, ownerName, distance);
	}

	private static void handleEdit(ServerPlayer player, EditCatPayload payload) {
		if (!holdsPhone(player) || !(player.level() instanceof ServerLevel level)) {
			return;
		}
		if (!(level.getEntity(payload.catId()) instanceof Cat cat)
				|| !cat.isAlive()
				|| cat.distanceToSqr(player) > MAX_CAT_RANGE * MAX_CAT_RANGE) {
			player.displayClientMessage(Component.literal("手机：找不到这只猫，或它已经离得太远。"), true);
			return;
		}

		String newName = payload.name() == null ? "" : payload.name().strip();
		if (newName.length() > MAX_NAME_LENGTH) {
			newName = newName.substring(0, MAX_NAME_LENGTH);
		}
		if (newName.isEmpty()) {
			cat.setCustomName(null);
		} else {
			cat.setCustomName(Component.literal(newName));
		}

		CatLeveling.setLevel(cat, payload.level());
		int newLevel = CatLeveling.getLevel(cat);
		int maxExp = newLevel >= CatLeveling.MAX_LEVEL ? 0 : Math.max(0, CatLeveling.expToNext(newLevel) - 1);
		CatLeveling.setExp(cat, Math.min(CatLeveling.getExp(cat), maxExp));
		GoodCatLogic.setGoodValue(cat, payload.goodValue());

		if (cat.isTame() != payload.tamed()) {
			cat.setTame(payload.tamed(), true);
		}
		cat.setOwnerUUID(payload.tamed() ? parseUuid(payload.ownerId()) : null);

		// 立即按新数值刷新血量/防御上限（下一 tick 的常规逻辑也会保持幂等）。
		GoodCatLogic.applyKeycapBonuses(cat);
		CatLeveling.applyStatBonuses(cat);

		player.displayClientMessage(Component.literal("已保存对这只猫的修改。"), true);
		sendSnapshot(player);
	}

	private static String truncate(String value, int length) {
		return value.substring(0, Math.min(value.length(), length));
	}

	private static UUID parseUuid(String value) {
		if (value == null || value.isEmpty()) {
			return null;
		}
		try {
			return UUID.fromString(value);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}
}
