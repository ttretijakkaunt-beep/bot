package com.heartstrings.net;

import com.heartstrings.Heartstrings;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Все сетевые пакеты мода. */
public final class ModPayloads {
	private ModPayloads() {
	}

	// ============================ типы ============================

	public static final CustomPacketPayload.Type<OpenDialogue> OPEN_DIALOGUE =
		new CustomPacketPayload.Type<>(Heartstrings.id("open_dialogue"));
	public static final CustomPacketPayload.Type<SyncQuest> SYNC_QUEST =
		new CustomPacketPayload.Type<>(Heartstrings.id("sync_quest"));
	public static final CustomPacketPayload.Type<DialogueChoice> DIALOGUE_CHOICE =
		new CustomPacketPayload.Type<>(Heartstrings.id("dialogue_choice"));

	private static final StreamCodec<RegistryFriendlyByteBuf, OpenDialogue> OPEN_DIALOGUE_CODEC =
		StreamCodec.of((buf, payload) -> payload.write(buf), OpenDialogue::read);
	private static final StreamCodec<RegistryFriendlyByteBuf, SyncQuest> SYNC_QUEST_CODEC =
		StreamCodec.of((buf, payload) -> payload.write(buf), SyncQuest::read);
	private static final StreamCodec<RegistryFriendlyByteBuf, DialogueChoice> DIALOGUE_CHOICE_CODEC =
		StreamCodec.of((buf, payload) -> payload.write(buf), DialogueChoice::read);

	/** Регистрация типов пакетов. Вызывается при инициализации мода. */
	public static void register() {
		PayloadTypeRegistry.playS2C().register(OPEN_DIALOGUE, OPEN_DIALOGUE_CODEC);
		PayloadTypeRegistry.playS2C().register(SYNC_QUEST, SYNC_QUEST_CODEC);
		PayloadTypeRegistry.playC2S().register(DIALOGUE_CHOICE, DIALOGUE_CHOICE_CODEC);
	}

	// ============================ флаги диалога ============================

	public static final int FLAG_FOLLOWING = 1;
	public static final int FLAG_MARRIED = 2;
	public static final int FLAG_CAN_PROPOSE = 4;
	public static final int FLAG_QUEST_ACTIVE = 8;
	public static final int FLAG_QUEST_READY = 16;
	public static final int FLAG_QUEST_AVAILABLE = 32;

	/**
	 * S2C: открытие/обновление экрана диалога.
	 *
	 * @param girlId      id сущности девушки
	 * @param girlIndex   индекс девушки (для имени и скина)
	 * @param affinity    близость 0..100
	 * @param tier        уровень отношений 0..4
	 * @param flags       битовые флаги (FLAG_*)
	 * @param messageKey  ключ перевода сообщения
	 * @param messageArgs аргументы сообщения (строки; "lang:ключ" — локализованный аргумент)
	 * @param options     идентификаторы доступных кнопок
	 * @param mood        настроение девушки: 0 спокойно, 1 рада, 2 грустит, 3 обижена
	 */
	public record OpenDialogue(int girlId, int girlIndex, int affinity, int tier, int flags,
							   String messageKey, String[] messageArgs, String[] options, int mood)
		implements CustomPacketPayload {

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return OPEN_DIALOGUE;
		}

		private void write(RegistryFriendlyByteBuf buf) {
			buf.writeVarInt(girlId);
			buf.writeVarInt(girlIndex);
			buf.writeVarInt(affinity);
			buf.writeVarInt(tier);
			buf.writeVarInt(flags);
			buf.writeUtf(messageKey);
			writeStrings(buf, messageArgs);
			writeStrings(buf, options);
			buf.writeVarInt(mood);
		}

		private static OpenDialogue read(RegistryFriendlyByteBuf buf) {
			return new OpenDialogue(
				buf.readVarInt(),
				buf.readVarInt(),
				buf.readVarInt(),
				buf.readVarInt(),
				buf.readVarInt(),
				buf.readUtf(),
				readStrings(buf),
				readStrings(buf),
				buf.readVarInt()
			);
		}
	}

	/**
	 * S2C: состояние квеста для HUD.
	 * Пустой titleKey означает «квеста нет».
	 */
	public record SyncQuest(String titleKey, String stepKey, String argKey, int progress, int target)
		implements CustomPacketPayload {

		public static SyncQuest empty() {
			return new SyncQuest("", "", "", 0, 0);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return SYNC_QUEST;
		}

		private void write(RegistryFriendlyByteBuf buf) {
			buf.writeUtf(titleKey);
			buf.writeUtf(stepKey);
			buf.writeUtf(argKey);
			buf.writeVarInt(progress);
			buf.writeVarInt(target);
		}

		private static SyncQuest read(RegistryFriendlyByteBuf buf) {
			return new SyncQuest(buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readVarInt(), buf.readVarInt());
		}
	}

	/** C2S: игрок нажал кнопку в диалоге. */
	public record DialogueChoice(int girlId, String choice) implements CustomPacketPayload {
		@Override
		public Type<? extends CustomPacketPayload> type() {
			return DIALOGUE_CHOICE;
		}

		private void write(RegistryFriendlyByteBuf buf) {
			buf.writeVarInt(girlId);
			buf.writeUtf(choice);
		}

		private static DialogueChoice read(RegistryFriendlyByteBuf buf) {
			return new DialogueChoice(buf.readVarInt(), buf.readUtf());
		}
	}

	// ============================ хелперы ============================

	private static void writeStrings(RegistryFriendlyByteBuf buf, String[] values) {
		buf.writeVarInt(values.length);
		for (String value : values) {
			buf.writeUtf(value);
		}
	}

	private static String[] readStrings(RegistryFriendlyByteBuf buf) {
		int length = buf.readVarInt();
		String[] values = new String[length];
		for (int i = 0; i < length; i++) {
			values[i] = buf.readUtf();
		}
		return values;
	}
}
