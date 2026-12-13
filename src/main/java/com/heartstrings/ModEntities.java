package com.heartstrings;

import com.heartstrings.entity.GirlEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Реестр сущностей мода. */
public final class ModEntities {
	public static final EntityType<GirlEntity> GIRL = registerGirl();

	private ModEntities() {
	}

	@SuppressWarnings("unchecked")
	private static EntityType<GirlEntity> registerGirl() {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Heartstrings.id("girl"));
		return (EntityType<GirlEntity>) Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			key,
			EntityType.Builder.of(GirlEntity::new, MobCategory.CREATURE)
				.sized(0.6F, 1.8F)
				.eyeHeight(1.62F)
				.clientTrackingRange(10)
				.updateInterval(3)
				.build(key)
		);
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(GIRL, GirlEntity.createAttributes());
	}
}
