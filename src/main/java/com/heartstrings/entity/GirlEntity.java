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

	/** Прячется (прятки): до какого gameTime. */
	private boolean hiding = false;
	private long hidingUntil = 0L;

	/** Дом, приглашённый женой (координаты точки, куда её возвращать). */
	private boolean hasHome = false;
	private double homeX = 0.0;
	private double homeY = 0.0;
	private double homeZ = 0.0;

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
		output.putBoolean("hiding", this.hiding);
		output.putLong("hide_until", this.hidingUntil);
		output.putBoolean("has_home", this.hasHome);
		output.putDouble("home_x", this.homeX);
		output.putDouble("home_y", this.homeY);
		output.putDouble("home_z", this.homeZ);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.following = input.getBooleanOr("following", false);
		this.hiding = input.getBooleanOr("hiding", false);
		this.hidingUntil = input.getLongOr("hide_until", 0L);
		this.hasHome = input.getBooleanOr("has_home", false);
		this.homeX = input.getDoubleOr("home_x", 0.0);
		this.homeY = input.getDoubleOr("home_y", 0.0);
		this.homeZ = input.getDoubleOr("home_z", 0.0);
		int index = input.getIntOr("girl_index", -1);
		if (index < 0) {
			// Миграция старых миров: индекс не сохранялся, а CustomName — да.
			index = indexFromCustomName();
		}
		this.setGirlIndex(index < 0 ? 0 : Math.min(index, Girls.COUNT - 1));
	}

	// ==================== Прятки ====================

	public boolean isHiding() {
		return this.hiding;
	}

	/** Начинает прятки: прячет имя, перемещается на 20-40 блоков, таймер 2 минуты. */
	public void startHide() {
		this.following = false;
		this.hiding = true;
		this.hidingUntil = this.level().getGameTime() + 2400L;
		this.setCustomNameVisible(false);
		net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create();
		double angle = random.nextDouble() * Math.PI * 2;
		double distance = 20 + random.nextDouble() * 20;
		double x = this.getX() + Math.cos(angle) * distance;
		double z = this.getZ() + Math.sin(angle) * distance;
		int height = this.level().getHeight(
			net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) x, (int) z);
		this.snapTo(x, height, z, this.getYRot(), 0.0F);
	}

	/**
	 * Заканчивает прятки. Если {@code finder} не null — она найдена этим игроком:
	 * +3 близости, настроение «рада» и сообщение всем рядом.
	 */
	public void endHide(ServerPlayer finder) {
		this.hiding = false;
		this.setCustomNameVisible(true);
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		int index = this.getGirlIndex();
		if (finder != null) {
			com.heartstrings.data.HeartData data = com.heartstrings.data.HeartAttachments.get(finder);
			data.addAffinity(index, 3);
			data.setMood(index, 1);
			data.setActDay(index, data.getAge() / 24000);
			level.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART,
				this.getX(), this.getY() + 1.8, this.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
		}
		Component message = finder != null
			? Component.translatable("heartstrings.hide.found", Girls.name(index))
			: Component.translatable("heartstrings.hide.escape", Girls.name(index));
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(this) < 32 * 32) {
				player.displayClientMessage(message, true);
			}
		}
	}

	// ==================== Дом ====================

	public boolean hasHome() {
		return this.hasHome;
	}

	public double[] getHome() {
		return new double[] {this.homeX, this.homeY, this.homeZ};
	}

	public void setHome(double x, double y, double z) {
		this.hasHome = true;
		this.homeX = x;
		this.homeY = y;
		this.homeZ = z;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}

		// Прятки: время вышло или игрок подошёл вплотную.
		if (this.hiding) {
			if (level.getGameTime() >= this.hidingUntil) {
				this.endHide(null);
			} else {
				for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class,
						this.getBoundingBox().inflate(5.5), p -> !p.isSpectator())) {
					this.endHide(player);
					break;
				}
			}
		}

		// Жена вернулась домой: далеко от дома — телепорт обратно (не следует и не прячется).
		if (this.hasHome && !this.following && !this.hiding && this.tickCount % 40 == 0) {
			double dx = this.getX() - this.homeX;
			double dz = this.getZ() - this.homeZ;
			if (dx * dx + dz * dz > 12 * 12) {
				this.snapTo(this.homeX, this.homeY, this.homeZ, this.getYRot(), 0.0F);
			}
		}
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
