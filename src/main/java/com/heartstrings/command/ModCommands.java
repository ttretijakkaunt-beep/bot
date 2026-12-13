package com.heartstrings.command;

import com.heartstrings.Girls;
import com.heartstrings.data.HeartAttachments;
import com.heartstrings.quest.QuestManager;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Команды мода:
 * <ul>
 *   <li>{@code /heartstrings summon <alisa|miya|kira|nika|luna|all>} — призвать
 *       девушку(ей) рядом с собой (доступна всем, удобно для теста).</li>
 * </ul>
 */
public final class ModCommands {
	/** Подсказки для аргумента: все девушки + all. */
	private static final java.util.List<String> SUGGESTIONS = Stream
		.concat(Stream.of("all"), java.util.Arrays.stream(Girls.KEYS))
		.toList();

	private ModCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(Commands.literal("heartstrings")
				.then(Commands.literal("summon")
					.then(Commands.argument("girl", StringArgumentType.word())
						.suggests((context, builder) ->
							SharedSuggestionProvider.suggest(SUGGESTIONS, builder))
						.executes(context ->
							summon(context.getSource(), StringArgumentType.getString(context, "girl")))))));
	}

	private static int summon(CommandSourceStack source, String girlKey) {
		ServerPlayer player;
		try {
			player = source.getPlayerOrException();
		} catch (CommandSyntaxException e) {
			source.sendFailure(Component.translatable("heartstrings.command.need_player"));
			return 0;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			source.sendFailure(Component.translatable("heartstrings.command.need_player"));
			return 0;
		}

		if ("all".equals(girlKey)) {
			for (int i = 0; i < Girls.COUNT; i++) {
				summonOne(level, player, i);
			}
			source.sendSuccess(() -> Component.translatable("heartstrings.command.summoned_all"), false);
			return Girls.COUNT;
		}

		for (int i = 0; i < Girls.COUNT; i++) {
			if (Girls.key(i).equals(girlKey)) {
				final int index = i;
				summonOne(level, player, index);
				source.sendSuccess(
					() -> Component.translatable("heartstrings.command.summoned", Girls.name(index)), false);
				return 1;
			}
		}

		source.sendFailure(Component.translatable("heartstrings.command.unknown", girlKey));
		return 0;
	}

	/** Призыв + пометка, чтобы естественное появление не задублировало девушку. */
	private static void summonOne(ServerLevel level, ServerPlayer player, int index) {
		QuestManager.spawnGirl(level, player, index);
		HeartAttachments.setWorldMask(level, HeartAttachments.getWorldMask(level) | (1 << index));
		HeartAttachments.get(player).setSpawned(index);
	}
}
