package com.heartstrings.data;

import com.heartstrings.Heartstrings;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Регистрация вложений: данные отношений игрока и маска спавна в мире. */
public final class HeartAttachments {
	/** Данные отношений одного игрока. */
	public static final AttachmentType<HeartData> HEART = AttachmentRegistry.create(
		Heartstrings.id("heart"),
		builder -> builder.persistent(HeartData.CODEC).initializer(HeartData::create)
	);

	/** Битовая маска девушек, уже появившихся в конкретном измерении (чтобы не дублировать спавн). */
	public static final AttachmentType<Integer> WORLD_SPAWNS = AttachmentRegistry.create(
		Heartstrings.id("world_spawns"),
		builder -> builder.persistent(Codec.INT).initializer(() -> 0)
	);

	private HeartAttachments() {
	}

	public static void register() {
	}

	public static HeartData get(ServerPlayer player) {
		return player.getAttachedOrCreate(HEART, HeartData::create);
	}

	public static int getWorldMask(ServerLevel level) {
		return level.getAttachedOrCreate(WORLD_SPAWNS, () -> 0);
	}

	public static void setWorldMask(ServerLevel level, int mask) {
		level.setAttached(WORLD_SPAWNS, mask);
	}
}
