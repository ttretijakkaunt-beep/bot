package com.heartstrings.client.render;

import com.heartstrings.Heartstrings;
import com.heartstrings.entity.GirlEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.Identifier;

/**
 * Рендерер девушки: гуманоидная модель со слоем PLAYER_SLIM (тонкие руки),
 * её собственный скин и слой предмета в руке (в подарке она может держать
 * то, что вы ей дали).
 *
 * <p>Модель — обычная {@link HumanoidModel}, а НЕ PlayerModel: PlayerModel
 * жёстко привязан к AvatarRenderState, а состояние, наследующее
 * AvatarRenderState, EntityRenderDispatcher перехватывает и рендерит
 * ваническим рендерером игрока со стандартным скином Стива.
 */
public class GirlRenderer extends LivingEntityRenderer<GirlEntity, GirlRenderState, HumanoidModel<GirlRenderState>> {
	public GirlRenderer(EntityRendererProvider.Context context) {
		super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM)), 0.5F);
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
