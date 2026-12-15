package com.heartstrings.relation;

import com.heartstrings.Girls;
import com.heartstrings.data.HeartAttachments;
import com.heartstrings.data.HeartData;
import com.heartstrings.entity.GirlEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** Обработка подарков девушкам. */
public final class Gifts {
	private Gifts() {
	}

	public static void handleGift(GirlEntity girl, ServerPlayer player, ItemStack held) {
		int index = girl.getGirlIndex();
		HeartData data = HeartAttachments.get(player);

		int delta = GiftPreferences.affinityDelta(index, held.getItem());
		data.addAffinity(index, delta);
		held.shrink(1);

		// Эмоции: нелюбимый подарок обижает, любимый — радует, обычный примиряет.
		int day = data.getAge() / 24000;
		if (delta < 0) {
			data.setMood(index, 3);
		} else if (delta >= 14) {
			data.setMood(index, 1);
		} else {
			int mood = data.updateMood(index, day);
			data.setMood(index, mood == 3 ? 0 : Math.max(mood, 1));
		}
		data.setActDay(index, day);

		String key = delta < 0 ? "heartstrings.gift.hated" : (delta >= 14 ? "heartstrings.gift.loved" : "heartstrings.gift.ok");
		Component message = Component.translatable(key, Girls.name(index), String.valueOf(delta));
		player.displayClientMessage(message, true);

		ServerLevel level = (ServerLevel) girl.level();
		level.playSound(null, girl.getX(), girl.getY(), girl.getZ(),
			delta < 0 ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_TRADE,
			SoundSource.NEUTRAL, 1.0F, 1.0F);
		level.sendParticles(delta < 0 ? ParticleTypes.SMOKE : ParticleTypes.HEART,
			girl.getX(), girl.getY() + 1.8, girl.getZ(), delta < 0 ? 3 : 8, 0.3, 0.3, 0.3, 0.02);

		girl.getLookControl().setLookAt(player.getX(), player.getY() + 1.5, player.getZ());
	}
}
