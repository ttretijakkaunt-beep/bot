package com.heartstrings.client.render;

import com.heartstrings.Heartstrings;
import com.heartstrings.entity.GirlEntity;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.Identifier;

/**
 * Рендерер девушки: модель игрока (тонкие руки), её собственный скин
 * и слой предмета в руке (в подарке она может держать то, что вы ей дали).
 */
public class GirlRenderer extends LivingEntityRenderer<GirlEntity, GirlRenderState, PlayerModel> {
	public GirlRenderer(EntityRendererProvider.Context context) {
		super(context, new PlayerModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true), 0.5F);
		// Как в ванили (AllayRenderer, EvokerRenderer и др.): raw-конструктор.
		this.addLayer(new ItemInHandLayer(this));
	}

	@Override
	public Identifier getTextureLocation(GirlRenderState state) {
		return state.skin;
	}

	@Override
	public GirlRenderState createRenderState() {
		return new GirlRenderState();
	}

	@Override
	public void extractRenderState(GirlEntity entity, GirlRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		// Стандартное «человеческое» состояние: позы рук, предметы, экипировка.
		HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTick, this.itemModelResolver);
		state.skin = SkinTextures.forIndex(entity.getGirlIndex());
	}

	/** Скины девушек: assets/heartstrings/textures/girl/<key>.png */
	public static final class SkinTextures {
		private static final String[] KEYS = {"alisa", "miya", "kira", "nika", "luna"};

		private SkinTextures() {
		}

		public static Identifier forIndex(int index) {
			String key = KEYS[Math.floorMod(index, KEYS.length)];
			return Heartstrings.id("textures/girl/" + key + ".png");
		}
	}
}
