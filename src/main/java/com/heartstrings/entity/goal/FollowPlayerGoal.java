package com.heartstrings.entity.goal;

import com.heartstrings.entity.GirlEntity;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

/**
 * Девушка следует за игроком, если включён режим «следовать».
 * Ищет ближайшего не-спектатора в радиусе 32 блоков.
 */
public class FollowPlayerGoal extends Goal {
	private static final double FOLLOW_DISTANCE = 32.0;
	private static final double START_DISTANCE_SQR = 16.0; // не дёргаемся, если игрок вплотную

	private final PathfinderMob mob;
	private final double speed;
	private Player target;
	private int repathCooldown;

	public FollowPlayerGoal(PathfinderMob mob, double speed) {
		this.mob = mob;
		this.speed = speed;
		this.setFlags(EnumSet.of(Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		if (!(this.mob instanceof GirlEntity girl) || !girl.isFollowing() || girl.isHiding()) {
			return false;
		}
		if (!(this.mob.level() instanceof ServerLevel serverLevel)) {
			return false;
		}

		Player nearest = null;
		double best = FOLLOW_DISTANCE * FOLLOW_DISTANCE;
		for (ServerPlayer player : serverLevel.players()) {
			if (player.isSpectator()) {
				continue;
			}
			double distSq = player.distanceToSqr(this.mob);
			if (distSq < best) {
				best = distSq;
				nearest = player;
			}
		}

		if (nearest == null || best < START_DISTANCE_SQR) {
			this.target = null;
			return false;
		}
		this.target = nearest;
		return true;
	}

	@Override
	public boolean canContinueToUse() {
		if (this.target == null || !this.target.isAlive()) {
			return false;
		}
		if (!(this.mob instanceof GirlEntity girl) || !girl.isFollowing() || girl.isHiding()) {
			return false;
		}
		return this.target.distanceToSqr(this.mob) < FOLLOW_DISTANCE * FOLLOW_DISTANCE;
	}

	@Override
	public void stop() {
		this.target = null;
		this.mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		if (--this.repathCooldown <= 0) {
			this.repathCooldown = 10;
			if (this.target != null) {
				this.mob.getNavigation().moveTo(this.target, this.speed);
			}
		}
	}
}
