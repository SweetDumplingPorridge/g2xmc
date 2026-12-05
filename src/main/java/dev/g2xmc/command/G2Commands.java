package dev.g2xmc.command;

import dev.g2xmc.character.Characters;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.skill.SkillExecutor;
import dev.g2xmc.skill.SkillProgression;
import dev.g2xmc.skill.Skills;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

/** Test and administration commands of the slice. */
public final class G2Commands {
	private G2Commands() {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, selection) -> dispatcher.register(
				Commands.literal("g2")
						.then(Commands.literal("character")
								.then(Commands.literal("set")
										.then(Commands.argument("id", StringArgumentType.word())
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													String id = StringArgumentType.getString(ctx, "id");
													if (!Characters.exists(id)) {
														ctx.getSource().sendFailure(Component.literal("未知角色: " + id));
														return 0;
													}
													PlayerProfile profile = Profiles.get(player);
													profile.active = id;
													profile.ensureDefaults();
													Characters.applyPassive(player);
													dev.g2xmc.net.ProfileSync.send(player);
													Characters.applyStats(player);
													ctx.getSource().sendSuccess(() -> Component.literal(
															"当前角色: " + Characters.of(id).display()), false);
													return 1;
												}))))
						.then(Commands.literal("info").executes(ctx -> {
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							PlayerProfile profile = Profiles.get(player);
							CharacterState state = profile.current();
							ctx.getSource().sendSuccess(() -> Component.literal(
									"角色=" + profile.active
											+ " Lv=" + state.level
											+ " 经验=" + (int) state.exp
											+ " 技能点=" + state.skillPoints
											+ " 属性点=" + state.statePoints
											+ " 扬升=" + profile.ascension
											+ " 信用点=" + profile.credits
											+ " 科研点=" + profile.tech), false);
							return 1;
						}))
						.then(Commands.literal("level")
								.then(Commands.literal("add")
										.then(Commands.argument("amount", IntegerArgumentType.integer(1))
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													int amount = IntegerArgumentType.getInteger(ctx, "amount");
													CharacterState state = Profiles.get(player).current();
													state.level = Math.min(100, state.level + amount);
													state.skillPoints += amount;
													ctx.getSource().sendSuccess(() -> Component.literal(
															"等级 → " + state.level), false);
													Characters.applyStats(player);
													return 1;
												}))))
						.then(Commands.literal("state")
								.then(Commands.literal("add")
										.then(Commands.argument("key", StringArgumentType.word())
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													String key = StringArgumentType.getString(ctx, "key").toLowerCase();
													CharacterState state = Profiles.get(player).current();
													state.stats.merge(key, 1, Integer::sum);
													Characters.applyStats(player);
													ctx.getSource().sendSuccess(() -> Component.literal(
															key + " +1（总计 " + state.stat(key) + "）"), false);
													return 1;
												}))))
						.then(Commands.literal("skill")
								.then(Commands.literal("list").executes(ctx -> {
									ServerPlayer player = ctx.getSource().getPlayerOrException();
									PlayerProfile profile = Profiles.get(player);
									Characters.Def character = Characters.of(profile.active);
									ctx.getSource().sendSuccess(() -> Component.literal(
											"技能点：" + profile.current().skillPoints), false);
									for (String id : character.skills()) {
										Skills.Def def = Skills.of(id);
										boolean unlocked = profile.current().skillLevel(id) > 0;
										ctx.getSource().sendSuccess(() -> Component.literal(
												" - " + def.name() + " (" + id + ") "
														+ (unlocked ? "已解锁" : "未解锁，1 点")), false);
									}
									return 1;
								}))
								.then(Commands.literal("unlock")
										.then(Commands.argument("id", StringArgumentType.word())
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													String id = StringArgumentType.getString(ctx, "id");
													SkillProgression.Result result = SkillProgression.unlock(player, id);
													switch (result) {
														case UNLOCKED -> {
															dev.g2xmc.net.ProfileSync.send(player);
															ctx.getSource().sendSuccess(
																	() -> Component.literal("已解锁：" + Skills.of(id).name()), false);
														}
														case UNKNOWN_SKILL -> ctx.getSource().sendFailure(Component.literal("未知技能"));
														case NOT_OWNER -> ctx.getSource().sendFailure(Component.literal("当前角色没有该技能"));
														case ALREADY_UNLOCKED -> ctx.getSource().sendFailure(Component.literal("已经解锁"));
														case NO_POINTS -> ctx.getSource().sendFailure(Component.literal("技能点不足"));
													}
													return result == SkillProgression.Result.UNLOCKED ? 1 : 0;
												})))
								.then(Commands.argument("id", StringArgumentType.word())
										.executes(ctx -> {
											ServerPlayer player = ctx.getSource().getPlayerOrException();
											String id = StringArgumentType.getString(ctx, "id");
											if (Skills.of(id) == null) {
												ctx.getSource().sendFailure(Component.literal("未知技能"));
												return 0;
											}
											return SkillExecutor.cast(player, id) ? 1 : 0;
										})))
						.then(Commands.literal("kit").executes(ctx -> {
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							player.getInventory().add(new ItemStack(G2Items.LIGHT_PISTOL));
							player.getInventory().add(new ItemStack(G2Items.AMMO_LIGHT, 64));
							player.getInventory().add(new ItemStack(G2Items.FIELD_JACKET));
							player.getInventory().add(new ItemStack(G2Items.FIELD_PANTS));
							player.getInventory().add(new ItemStack(G2Items.FIELD_BOOTS));
							player.getInventory().add(new ItemStack(G2Items.LUCKY_CHARM));
							player.getInventory().add(new net.minecraft.world.item.ItemStack(dev.g2xmc.registry.G2Blocks.AMMO_PRESS_ITEM));
							ctx.getSource().sendSuccess(() -> Component.literal("已发放切片测试装备"), false);
							return 1;
						}))
						.then(Commands.literal("spawn").executes(ctx -> {
							ServerLevel level = ctx.getSource().getLevel();
							BlockPos pos = BlockPos.containing(ctx.getSource().getPosition()).offset(2, 0, 0);
							var necro = dev.g2xmc.world.NecromorphSpawner.spawn(level, pos,
									dev.g2xmc.entity.Variant.MELEE, false, false);
							if (necro == null) {
								ctx.getSource().sendFailure(Component.literal("生成失败"));
								return 0;
							}
							ctx.getSource().sendSuccess(() -> Component.literal("已生成尸变体"), false);
							return 1;
						}))
						.then(Commands.literal("marker").executes(ctx -> {
							ServerLevel level = ctx.getSource().getLevel();
							BlockPos pos = BlockPos.containing(ctx.getSource().getPosition());
							dev.g2xmc.world.MarkerStructures.build(level, pos, level.getRandom());
							ctx.getSource().sendSuccess(() -> Component.literal("已在此处生成神印结构"), false);
							return 1;
						}))
						.then(Commands.literal("convert").executes(ctx -> {
							// Debug: kill the nearest non-player mob to test conversion.
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							ServerLevel level = (ServerLevel) player.level();
							var mobs = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
									player.getBoundingBox().inflate(6.0),
									mob -> mob.isAlive() && !(mob instanceof dev.g2xmc.entity.NecromorphEntity));
							if (mobs.isEmpty()) {
								ctx.getSource().sendFailure(Component.literal("附近没有可转化的生物"));
								return 0;
							}
							mobs.get(0).hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
							ctx.getSource().sendSuccess(() -> Component.literal("已测试转化"), false);
							return 1;
						}))
						.then(Commands.literal("locate").executes(ctx -> {
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							ServerLevel level = (ServerLevel) player.level();
							BlockPos origin = player.blockPosition();
							var tag = net.minecraft.tags.TagKey.create(
									net.minecraft.core.registries.Registries.STRUCTURE, dev.g2xmc.G2xmc.id("markers"));
							BlockPos found = level.findNearestMapStructure(tag, origin, 200, false);
							if (found == null) {
								ctx.getSource().sendFailure(Component.literal("附近 200 区块内没有神印结构"));
								return 0;
							}
							int distance = (int) Math.sqrt(found.distSqr(origin));
							ctx.getSource().sendSuccess(() -> Component.literal(
									"最近神印：" + found.getX() + " " + found.getY() + " " + found.getZ()
											+ "（距离 " + distance + " 格）"), false);
							return 1;
						}))
						.then(Commands.literal("noise").executes(ctx -> {
							ctx.getSource().sendSuccess(() -> Component.literal(
									"最近噪音: " + NoiseBus.lastPosition() + " 半径 " + NoiseBus.lastRadius()), false);
							return 1;
						}))));
	}
}
