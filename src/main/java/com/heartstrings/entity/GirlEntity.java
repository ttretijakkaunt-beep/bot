package com.heartstrings.entity;

import com.heartstrings.Girls;
import com.heartstrings.ModItems;
import com.heartstrings.net.Dialogues;
import com.heartstrings.relation.Gifts;
import com.heartstrings.entity.goal.FollowPlayerGoal;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Девушка-компаньон. Появляется у игрока через несколько дней выживания,
 * общается по ПКМ, принимает подарки, выполняет вместе с игроком личные
 * квесты и может стать спутницей (следует за игроком) и женой.
 */
public class GirlEntity extends PathfinderMob {
	private static final EntityDataAccessor<Integer> GIRL_INDEX =
		SynchedEntityData.defineId(GirlEntity.class, EntityDataSerializers.INT);

	private boolean following = false;

	public GirlEntity(EntityType<? extends GirlEntity> entityType, Level level) {
		super(entityType, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder entityData) {
		super.defineSynchedData(entityData);
		entityData.define(GIRL_INDEX, 0);
	}

	/** Индекс девушки в {@link Girls#KEYS} (синхронизируется на клиент для выбора скина). */
	public int getGirlIndex() {
		return (Integer) this.entityData.get(GIRL_INDEX);
	}

	public void setGirlIndex(int index) {
		this.entityData.set(GIRL_INDEX, index);
	}

	public boolean isFollowing() {
		return this.following;
	}

	public void setFollowing(boolean following) {
		this.following = following;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
			.add(Attributes.MAX_HEALTH, 40.0)
			.add(Attributes.MOVEMENT_SPEED, 0.3)
			.add(Attributes.FOLLOW_RANGE, 48.0)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new OpenDoorGoal(this, true));
		this.goalSelector.addGoal(2, new FollowPlayerGoal(this, 1.25));
		this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
		this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
		this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
	}

	/** Девушки не деспавнятся и не умирают — они важны для сюжета. */
	@Override
	public boolean requiresCustomPersistence() {
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}

		ItemStack held = player.getItemInHand(hand);
		boolean gift = ModItems.isGift(held);
		boolean ring = held.is(ModItems.RING);
		boolean empty = held.isEmpty();

		if (this.level().isClientSide()) {
			return (gift || ring || empty) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		}

		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}

		if (gift) {
			Gifts.handleGift(this, serverPlayer, held);
			return InteractionResult.SUCCESS;
		}
		if (ring) {
			Dialogues.propose(this, serverPlayer);
			return InteractionResult.SUCCESS;
		}
		if (empty) {
			Dialogues.open(this, serverPlayer);
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("following", this.following);
		// Без этого после перезахода у всех девушек индекс сбрасывался в 0
		// и все выглядели как Алиса.
		output.putInt("girl_index", this.getGirlIndex());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.following = input.getBooleanOr("following", false);
		int index = input.getIntOr("girl_index", -1);
		if (index < 0) {
			// Миграция старых миров: индекс не сохранялся, а CustomName — да.
			index = indexFromCustomName();
		}
		this.setGirlIndex(index < 0 ? 0 : Math.min(index, Girls.COUNT - 1));
	}

	/** Восстанавливает индекс из имени вида {@code girl.heartstrings.<key>}. */
	private int indexFromCustomName() {
		if (this.getCustomName() instanceof Component name
				&& name.getContents() instanceof TranslatableContents tr
				&& tr.getKey().startsWith("girl.heartstrings.")) {
			String suffix = tr.getKey().substring("girl.heartstrings.".length());
			for (int i = 0; i < Girls.COUNT; i++) {
				if (Girls.KEYS[i].equals(suffix)) {
					return i;
				}
			}
		}
		return -1;
	}
}
