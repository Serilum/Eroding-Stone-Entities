package com.serilum.erodingstoneentities.events;

import com.serilum.erodingstoneentities.config.ConfigHandler;
import com.serilum.erodingstoneentities.util.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;
import java.util.HashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class ErodingEvent {
	private static final HashMap<Level, Integer> levelTickCount = new HashMap<>();
	private static final HashMap<Level, CopyOnWriteArrayList<ItemEntity>> perLevelItemEntities = new HashMap<>();
	private static final HashMap<ItemEntity, Integer> secondsLeftPerItemEntity = new HashMap<>();

	public static void onLevelTick(ServerLevel level) {
		if (!levelTickCount.containsKey(level)) {
			levelTickCount.put(level, 1);
			return;
		}

		int currentTick = levelTickCount.get(level);
		if (currentTick % 20 != 0) {
			levelTickCount.put(level, currentTick+1);
			return;
		}
		levelTickCount.put(level, 1);

		if (!perLevelItemEntities.containsKey(level)) {
			return;
		}

		if (perLevelItemEntities.get(level).size() > 0) {
			for (ItemEntity itemEntity : perLevelItemEntities.get(level)) {
				if (!itemEntity.isAlive()) {
					perLevelItemEntities.get(level).remove(itemEntity);
					secondsLeftPerItemEntity.remove(itemEntity);
					continue;
				}

				int secondsLeft = secondsLeftPerItemEntity.get(itemEntity);
				BlockPos itemEntityPos = itemEntity.blockPosition();
				BlockState itemEntityPosState = level.getBlockState(itemEntityPos);
				if (itemEntityPosState.getBlock().equals(Blocks.WATER)) {
					int waterLevel = itemEntityPosState.getValue(LiquidBlock.LEVEL);
					if (waterLevel > 0) { // flowing
						if (ConfigHandler.preventErosionIfAboveIceBlock) {
							Block blockBelow = level.getBlockState(itemEntityPos.below()).getBlock();
							if (Util.isIceBlock(blockBelow)) {
								continue;
							}
						}

						secondsLeft-=1;
						if (secondsLeft == 0) {
							perLevelItemEntities.get(level).remove(itemEntity);
							secondsLeftPerItemEntity.remove(itemEntity);
							Util.transformItemEntity(itemEntity);
							continue;
						}

						secondsLeftPerItemEntity.put(itemEntity, secondsLeft);
					}
				}
			}
		}
	}

	public static void onEntityJoin(Level level, Entity entity) {
		if (level.isClientSide()) {
			return;
		}

		if (!(entity instanceof ItemEntity)) {
			return;
		}

		ItemEntity itemEntity = (ItemEntity)entity;
		ItemStack stack = itemEntity.getItem();
		if (Util.getErodeIntoItem(level, stack.getItem()) == null) {
			return;
		}

		if (!perLevelItemEntities.containsKey(level)) {
			perLevelItemEntities.put(level, new CopyOnWriteArrayList<>(Arrays.asList(itemEntity)));
		}
		else {
			perLevelItemEntities.get(level).add(itemEntity);
		}

		secondsLeftPerItemEntity.put(itemEntity, ConfigHandler.durationInSecondsStoneErodes);
	}
}
