package com.heartstrings.client.render;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

/**
 * Состояние рендера девушки: сюда подкладывается её скин.
 *
 * <p>Наследуем именно {@link HumanoidRenderState}, а не AvatarRenderState:
 * иначе EntityRenderDispatcher считает состояние «состоянием игрока» и
 * рендерит сущность ваническим AvatarRenderer со стандартным скином Стива.
 */
public class GirlRenderState extends HumanoidRenderState {
	public Identifier skin = Identifier.withDefaultNamespace("textures/entity/steve.png");
}
