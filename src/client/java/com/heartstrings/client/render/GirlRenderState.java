package com.heartstrings.client.render;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;

/** Состояние рендера девушки: сюда подкладывается её скин. */
public class GirlRenderState extends AvatarRenderState {
	public Identifier skin = Identifier.withDefaultNamespace("textures/entity/steve.png");
}
