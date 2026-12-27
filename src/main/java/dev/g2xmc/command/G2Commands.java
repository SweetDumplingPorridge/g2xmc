package dev.g2xmc.command;

import dev.g2xmc.character.Characters;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.Progression;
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

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

/** Test and administration commands of the slice. */
public final class G2Commands {
	/**
	 * The six attributes {@code stats.json} defines. The debug {@code state add}
	 * command only accepts these (security audit SEC-01): any other key would be
	 * written into the profile and never read, so the command would report success
	 * while doing nothing.
	 */
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> spawnCommand() {
		var spawn = Commands.literal("spawn").requires(G2Permissions::debug)
				.executes(ctx -> spawnBody(ctx.getSource(), dev.g2xmc.entity.Variant.MELEE, false));
		for (var role : dev.g2xmc.entity.Variant.values()) {
			spawn.then(Commands.literal(role.id()).executes(ctx -> spawnBody(ctx.getSource(), role, false))
					.then(Commands.literal("elite").executes(ctx -> spawnBody(ctx.getSource(), role, true))));
		}
		return spawn;
	}

	private static int spawnBody(CommandSourceStack source, dev.g2xmc.entity.Variant role, boolean elite) {
		BlockPos pos = BlockPos.containing(source.getPosition()).offset(2, 0, 0);
		var body = dev.g2xmc.world.NecromorphSpawner.spawn(source.getLevel(), pos, role, elite, false);
		if (body == null) {
			source.sendFailure(Component.literal("生成失败"));
			return 0;
		}
		source.sendSuccess(() -> Component.literal(elite ? "已生成精英 " : "已生成 ").append(body.getName()), false);
		return 1;
	}

	private static final java.util.List<String> SIX_STATS =
			java.util.List.of("str", "vit", "dex", "agi", "int", "pow");

	private G2Commands() {
	}

	/** Fixed-admin test supply; writes GOOD quality to all four anchor pieces (jacket keeps VIT+2). */
	static void grantKit(ServerPlayer player) {
		var pistolDef = dev.g2xmc.data.GameplayData.weapon("light_pistol");
		var pistol = dev.g2xmc.combat.GunState.create("light_pistol");
		pistol.setMagazine(pistolDef.mc().magazine());
		pistol.setReserve(dev.g2xmc.combat.AmmoReserve.EMPTY.withCount(
				dev.g2xmc.combat.AmmoKind.DEF,
				dev.g2xmc.data.GameplayData.economyRules()
						.reserveCapacity(pistolDef.mc().magazine())));
		dev.g2xmc.player.Economy.add(Profiles.get(player),
				dev.g2xmc.data.EconomyRules.Currency.SCRAP, 64);
		ItemStack qualityJacket = new ItemStack(G2Items.FIELD_JACKET);
		dev.g2xmc.equipment.EquipmentQuality.GOOD.setOn(qualityJacket);
		new dev.g2xmc.equipment.EquipmentAffix(2).setOn(qualityJacket);
		player.getInventory().add(qualityJacket);
		ItemStack qualityPants = new ItemStack(G2Items.FIELD_PANTS);
		dev.g2xmc.equipment.EquipmentQuality.GOOD.setOn(qualityPants);
		player.getInventory().add(qualityPants);
		ItemStack qualityBoots = new ItemStack(G2Items.FIELD_BOOTS);
		dev.g2xmc.equipment.EquipmentQuality.GOOD.setOn(qualityBoots);
		player.getInventory().add(qualityBoots);
		ItemStack qualityCharm = new ItemStack(G2Items.LUCKY_CHARM);
		dev.g2xmc.equipment.EquipmentQuality.GOOD.setOn(qualityCharm);
		player.getInventory().add(qualityCharm);
		player.getInventory().add(new net.minecraft.world.item.ItemStack(dev.g2xmc.registry.G2Blocks.AMMO_PRESS_ITEM));
		player.getInventory().add(new net.minecraft.world.item.ItemStack(dev.g2xmc.registry.G2Blocks.DISASSEMBLY_MACHINE_ITEM));
		ItemStack recyclableFixture = new ItemStack(G2Items.AMMO_RECYCLABLE, 3);
		new dev.g2xmc.player.RecycleAmount(5).setOn(recyclableFixture);
		player.getInventory().add(recyclableFixture);
		player.getInventory().add(new ItemStack(G2Items.JUNK_VALUABLE, 2));
		// Seed the combat-mode weapon slots so the module is testable
		// without a second manual step.
		dev.g2xmc.combat.WeaponSlots.assign(player, 0, pistol);
	}

	/** Only suggest the active character’s current actions. */
	private static com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack> skillIds() {
		return (ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
				Characters.of(Profiles.get(ctx.getSource().getPlayerOrException()).active).skills(), builder);
	}

	private static com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack> statKeys() {
		return (ctx, builder) -> {
			for (String id : SIX_STATS) {
				builder.suggest(id);
			}
			return builder.buildFuture();
		};
	}

	/** Tab completion for {@code character set}: the registered character ids. */
	private static com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack> characterIds() {
		return (ctx, builder) -> {
			for (String id : Characters.ids()) {
				builder.suggest(id);
			}
			return builder.buildFuture();
		};
	}

	/** Tab completion for {@code attachment …}: the modelled slots. */
	private static com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack> attachmentSlots() {
		return (ctx, builder) -> {
			for (dev.g2xmc.attachment.AttachmentSlot slot : dev.g2xmc.attachment.AttachmentSlot.values()) {
				builder.suggest(slot.name().toLowerCase(java.util.Locale.ROOT));
			}
			return builder.buildFuture();
		};
	}

	/** Maps any of the eight slot names to the enum, or {@code null} for anything else. */
	private static dev.g2xmc.attachment.AttachmentSlot attachmentSlot(String value) {
		for (dev.g2xmc.attachment.AttachmentSlot slot : dev.g2xmc.attachment.AttachmentSlot.values()) {
			if (slot.name().equalsIgnoreCase(value)) {
				return slot;
			}
		}
		return null;
	}

	/** One line for the operator running the debug entry. */
	private static String describeAttachment(dev.g2xmc.attachment.AttachmentInstall.Result result) {
		return switch (result.outcome()) {
			case INSTALLED -> "已安装 " + result.attachment().id();
			case REMOVED -> "已卸下 " + result.attachment().id();
			case NOT_A_GUN -> "主手不是本模组的枪";
			case EMPTY_ATTACHMENT -> "副手为空：安装时把配件拿在副手";
			case UNKNOWN_ATTACHMENT -> "该物品不是已知配件";
			case WRONG_SLOT -> "该配件只能装在 " + result.attachment().slot();
			case MODIFIED_ATTACHMENT -> "该配件带有自定义组件（名称/附魔/数据），只接受默认配件；原栈未动";
			case SLOT_OCCUPIED -> "该槽位已有配件，先 remove 再装";
			case NO_ATTACHMENT -> "该槽位没有配件";
			case INVENTORY_FULL -> "背包已满，配件仍留在枪上";
			case INCOMPATIBLE_GUN -> "该配件不适配这把枪；原配件未消耗";
		};
	}

	/**
	 * One read-only line for the operator running the debug entry.
	 *
	 * <p>S5 (D94): the readout prints the event the bus resolved — kind, dimension,
	 * position, base loudness, attachment factor, final loudness and radius, plus the
	 * source — because the event is the whole point of the framework. A radius alone
	 * could not tell a suppressed shot from a quiet one, or either from an explosion.
	 */
	private static String describeNoise() {
		return NoiseBus.last()
				.map(snapshot -> "最近噪音: " + snapshot.kind()
						+ " 维度 " + snapshot.event().dimension()
						+ " 位置 " + snapshot.event().position()
						+ " 响度 " + snapshot.event().baseLoudness()
						+ " x" + snapshot.event().multiplier() + " = " + snapshot.loudness()
						+ " 半径 " + snapshot.radius()
						+ snapshot.event().source().map(id -> " 来源 " + id).orElse(" 无来源"))
				.orElse("最近噪音: 无记录");
	}

	/**
	 * One line per remembered noise, oldest first (S5-2, D96).
	 *
	 * <p>Split out of the command so the format is testable without a server: a line
	 * is a pure function of the entry it describes. Every line carries the five facts
	 * a reader needs to tell one noise from another — kind, position, radius, source
	 * and time — because any one of them missing makes the readout ambiguous: a
	 * radius alone cannot tell a suppressed shot from a reload, and a kind alone
	 * cannot tell which of two shots was the loud one.
	 *
	 * <p>Both counters are printed. {@code #sequence} is the order, and it is the only
	 * one that works in a GameTest level, where {@code gameTime} is frozen; {@code t=}
	 * is the level's own tick, which is what an operator correlates with a log line.
	 */
	static java.util.List<String> describeNoiseHistory(java.util.List<NoiseBus.HistoryEntry> entries) {
		java.util.List<String> lines = new java.util.ArrayList<>(entries.size());
		for (NoiseBus.HistoryEntry entry : entries) {
			dev.g2xmc.noise.NoiseSnapshot snapshot = entry.snapshot();
			lines.add("#" + entry.sequence() + " t=" + entry.gameTime() + " " + snapshot.kind()
					+ " 位置 " + snapshot.event().position()
					+ " 半径 " + snapshot.radius()
					+ " 响度 " + snapshot.loudness()
					+ snapshot.event().source().map(id -> " 来源 " + id).orElse(" 无来源"));
		}
		return lines;
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, selection) -> dispatcher.register(
				Commands.literal("g2")
						.executes(ctx -> G2Help.index(ctx.getSource()))
						.then(G2Help.command())
						.then(dev.g2xmc.world.HordeStorm.command())
						.then(dev.g2xmc.world.HordeDebug.command())
						.then(Commands.literal("character").requires(G2Permissions::admin)
								.then(Commands.literal("set")
										.then(Commands.argument("id", StringArgumentType.word())
												.suggests(characterIds())
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													String id = StringArgumentType.getString(ctx, "id");
													// Admin/test path: an operator may switch even in
													// combat mode (the HUD button goes through the
													// same transaction with allowInCombat = false).
													dev.g2xmc.character.CharacterSwitch.Result result =
															dev.g2xmc.character.CharacterSwitch.switchTo(player, id, true);
													switch (result) {
														case SWITCHED -> ctx.getSource().sendSuccess(
																() -> Component.literal(
																		"当前角色: " + Characters.of(id).display()),
																false);
														case UNKNOWN_CHARACTER -> ctx.getSource().sendFailure(
																Component.literal("未知角色: " + id));
														case ALREADY_ACTIVE -> ctx.getSource().sendFailure(
																Component.literal("已经是该角色"));
														case IN_COMBAT -> ctx.getSource().sendFailure(
																Component.literal("战斗中无法切换角色"));
														case BUSY -> ctx.getSource().sendFailure(
																Component.literal("请先收好手中和合成栏中的物品并关闭容器"));
														case SIDEARM_NO_SPACE -> ctx.getSource().sendFailure(
																Component.literal("背包已满，无法收回当前副武器；"
																		+ "先腾出一格再切换角色"));
													}
													return result == dev.g2xmc.character.CharacterSwitch.Result.SWITCHED
															? 1 : 0;
												}))))
						.then(Commands.literal("debug").requires(G2Permissions::debug)
								.then(Commands.literal("anywhereSwitch")
										.then(Commands.argument("enabled", BoolArgumentType.bool())
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource()
															.getPlayerOrException();
													boolean enabled = BoolArgumentType.getBool(ctx, "enabled");
													if (!dev.g2xmc.player.MemberSwitchDebug.set(player, enabled)) {
														ctx.getSource().sendFailure(Component.literal(
																"只有管理员可以开启该调试开关"));
														return 0;
													}
													ctx.getSource().sendSuccess(() -> Component.literal(
															"K 任意地点切换: " + (enabled ? "开" : "关")), false);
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
											+ " 废料=" + profile.scrap
											+ " 信用点=" + profile.credits
											+ " 科研点=" + profile.tech), false);
							return 1;
						}))
						.then(G2DebugCommands.level())
						.then(G2DebugCommands.cooldown())
						.then(G2DebugCommands.loot())
						.then(Commands.literal("state").requires(G2Permissions::debug)
								.then(Commands.literal("add")
										.then(Commands.argument("key", StringArgumentType.word())
												.suggests(statKeys())
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													String key = StringArgumentType.getString(ctx, "key").toLowerCase();
													// Whitelist: an arbitrary key would write a name the stat
													// system never reads, silently doing nothing while
													// reporting success (security audit SEC-01).
													if (!SIX_STATS.contains(key)) {
														ctx.getSource().sendFailure(Component.literal(
																"未知属性: " + key + "（可选 " + SIX_STATS + "）"));
														return 0;
													}
													CharacterState state = Profiles.get(player).current();
													if (state.statePoints < 1 || Progression.allocatedStats(state)
															>= dev.g2xmc.progression.LevelCurve.statsAt(state.level)
															|| state.stat(key) >= dev.g2xmc.data.GameplayData.statCaps().perStat()) {
														ctx.getSource().sendFailure(Component.literal("无可用属性点或该属性已达上限"));
														return 0;
													}
													state.stats.merge(key, 1, Integer::sum);
													state.statePoints--;
													Progression.publish(player);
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
										int level = SkillProgression.level(player, id);
										int maxLevel = SkillProgression.maxLevel(id);
										String status = "Lv." + level + "/" + maxLevel;
										if (level >= maxLevel) status += " 已满级";
										else if (!profile.campVisited) status += "，请先打开营地终端";
										else status += "，前 " + (level + 1) * 3 + " 层投入 " + SkillProgression.tierPoints(level + 1) + " 点自动升档";
										String line = " - " + def.name() + " (" + id + ") " + status;
										ctx.getSource().sendSuccess(() -> Component.literal(line), false);
									}
									return 1;
								}))
								.then(Commands.literal("unlock").requires(G2Permissions::admin)
										.then(Commands.argument("id", StringArgumentType.word())
												.suggests(skillIds())
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													String id = StringArgumentType.getString(ctx, "id");
													SkillProgression.Result result = SkillProgression.unlock(player, id);
													switch (result) {
														case UNLOCKED -> ctx.getSource().sendSuccess(
																() -> Component.literal("已解锁：" + Skills.of(id).name()
																		+ " Lv." + SkillProgression.level(player, id) + "/"
																		+ SkillProgression.maxLevel(id)), false);
														case UNKNOWN_SKILL -> ctx.getSource().sendFailure(Component.literal("未知技能"));
														case NOT_OWNER -> ctx.getSource().sendFailure(Component.literal("当前角色没有该技能"));
														case ALREADY_UNLOCKED -> ctx.getSource().sendFailure(Component.literal("已经解锁"));
														case MAX_LEVEL -> ctx.getSource().sendFailure(Component.literal("技能已满级"));
														case NO_POINTS -> ctx.getSource().sendFailure(Component.literal("技能点不足"));
														case CAMP_AUTO -> ctx.getSource().sendFailure(Component.literal("已随营地访问自动解锁，无需加点"));
													}
													return result == SkillProgression.Result.UNLOCKED ? 1 : 0;
												})))
								.then(Commands.argument("id", StringArgumentType.word())
										.suggests(skillIds())
										.executes(ctx -> {
											ServerPlayer player = ctx.getSource().getPlayerOrException();
											String id = StringArgumentType.getString(ctx, "id");
											if (Skills.of(id) == null) {
												ctx.getSource().sendFailure(Component.literal("未知技能"));
												return 0;
											}
											return SkillExecutor.cast(player, id) ? 1 : 0;
										})))
						.then(Commands.literal("kit").requires(G2Permissions::admin).executes(ctx -> {
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							grantKit(player);
							ctx.getSource().sendSuccess(() -> Component.literal(
									"已发放切片测试装备（枪械已放入武器槽）"), false);
							return 1;
						}))
						.then(spawnCommand())
						.then(Commands.literal("marker").requires(G2Permissions::debug).executes(ctx -> {
							ServerLevel level = ctx.getSource().getLevel();
							BlockPos pos = BlockPos.containing(ctx.getSource().getPosition());
							// Keep the command caller outside the solid plinth.
							if (!dev.g2xmc.world.MarkerStructures.build(level, pos.offset(0, 0, 16))) {
								ctx.getSource().sendFailure(Component.literal("神印结构生成失败"));
								return 0;
							}
							ctx.getSource().sendSuccess(() -> Component.literal("已在南侧 16 格生成神印结构"), false);
							return 1;
						}))
						.then(Commands.literal("convert").requires(G2Permissions::debug).executes(ctx -> {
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
						.then(Commands.literal("locate").requires(G2Permissions::debug).executes(ctx -> {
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
						.then(Commands.literal("noise").requires(G2Permissions::debug)
								.executes(ctx -> {
									ctx.getSource().sendSuccess(() -> Component.literal(describeNoise()), false);
									return 1;
								})
								.then(Commands.literal("ecology").executes(ctx -> {
									var source = ctx.getSource();
									source.sendSuccess(() -> Component.literal(dev.g2xmc.world.HordeField.describe(
											source.getLevel(), BlockPos.containing(source.getPosition()))), false);
									return 1;
								}))
								// S5-2 (D96): the bounded history, oldest first, so the last
								// line is the same record the plain `noise` branch prints.
								// Still behind the debug gate, like every other probe.
								.then(Commands.literal("history").executes(ctx -> {
									java.util.List<NoiseBus.HistoryEntry> entries = NoiseBus.history();
									if (entries.isEmpty()) {
										ctx.getSource().sendSuccess(
												() -> Component.literal("噪音历史: 无记录"), false);
										return 1;
									}
									ctx.getSource().sendSuccess(() -> Component.literal(
											"噪音历史 " + entries.size() + "/" + NoiseBus.HISTORY_LIMIT
													+ " 条（旧→新）"), false);
									for (String line : describeNoiseHistory(entries)) {
										ctx.getSource().sendSuccess(() -> Component.literal(line), false);
									}
									return 1;
								})))
						// S4-4a test entry only. The player-facing install path (screen,
						// network intent, recipes, loot) is S4-4b and stays closed, so this
						// branch sits behind the debug gate: an operator can exercise the
						// server API on purpose through a gate a modified client cannot talk
						// past, an ordinary player cannot reach it at all.
						// Install reads the gun from the main hand and the part from the off
						// hand; remove reads the gun from the main hand.
						.then(Commands.literal("attachment").requires(G2Permissions::debug)
								.then(Commands.literal("install")
										.then(Commands.argument("slot", StringArgumentType.word())
												.suggests(attachmentSlots())
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													dev.g2xmc.attachment.AttachmentSlot slot =
															attachmentSlot(StringArgumentType.getString(ctx, "slot"));
													if (slot == null) {
														ctx.getSource().sendFailure(Component.literal(
																"未知槽位，可选 laser / grip / knife / butt / mag / optic / muzzle / tripod"));
														return 0;
													}
													int weaponSlot = attachmentTarget(player);
													if (weaponSlot < 0) {
														ctx.getSource().sendFailure(Component.literal(
																"武器槽没有枪械"));
														return 0;
													}
													PlayerProfile profile = Profiles.get(player);
													dev.g2xmc.combat.GunState gun =
															profile.loadout.get(weaponSlot);
													dev.g2xmc.attachment.AttachmentInstall.Result result =
															dev.g2xmc.attachment.AttachmentInstall.install(player,
																	gun, player.getOffhandItem(), slot);
													if (result.changed()) {
														dev.g2xmc.net.CombatSyncPayload.send(player);
													}
													ctx.getSource().sendSuccess(
															() -> Component.literal(describeAttachment(result)), false);
													return result.changed() ? 1 : 0;
												})))
								.then(Commands.literal("remove")
										.then(Commands.argument("slot", StringArgumentType.word())
												.suggests(attachmentSlots())
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													dev.g2xmc.attachment.AttachmentSlot slot =
															attachmentSlot(StringArgumentType.getString(ctx, "slot"));
													if (slot == null) {
														ctx.getSource().sendFailure(Component.literal(
																"未知槽位，可选 laser / grip / knife / butt / mag / optic / muzzle / tripod"));
														return 0;
													}
													int weaponSlot = attachmentTarget(player);
													if (weaponSlot < 0) {
														ctx.getSource().sendFailure(Component.literal(
																"武器槽没有枪械"));
														return 0;
													}
													PlayerProfile profile = Profiles.get(player);
													dev.g2xmc.combat.GunState gun =
															profile.loadout.get(weaponSlot);
													dev.g2xmc.attachment.AttachmentInstall.Result result =
															dev.g2xmc.attachment.AttachmentInstall.remove(player,
																	gun, slot);
													if (result.changed()) {
														dev.g2xmc.net.CombatSyncPayload.send(player);
													}
													ctx.getSource().sendSuccess(
															() -> Component.literal(describeAttachment(result)), false);
													return result.changed() ? 1 : 0;
												}))))
						.then(Commands.literal("talent").requires(G2Permissions::admin)
								.then(Commands.literal("list")
										.then(Commands.argument("category", StringArgumentType.word())
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													String category = StringArgumentType.getString(ctx, "category");
													dev.g2xmc.player.CharacterState state = Profiles.get(player).current();
													ctx.getSource().sendSuccess(() -> Component.literal(
															"天赋点：" + state.skillPoints + "  类别：" + category
																	+ "  已投入：" + dev.g2xmc.talent.TalentProgression
																			.categoryPoints(state, category)),
															false);
													java.util.List<dev.g2xmc.data.TalentDefinition> nodes = new java.util.ArrayList<>();
													for (dev.g2xmc.data.TalentDefinition def : dev.g2xmc.data.GameplayData
															.talents().values()) {
														if (def.category().equals(category)) {
															nodes.add(def);
														}
													}
													nodes.sort(java.util.Comparator.comparingInt(
															dev.g2xmc.data.TalentDefinition::number));
													for (dev.g2xmc.data.TalentDefinition def : nodes) {
														int level = state.talentLevel(def.id());
														dev.g2xmc.talent.TalentRules.Refusal refusal =
																dev.g2xmc.talent.TalentProgression.refusal(state, def);
														ctx.getSource().sendSuccess(() -> Component.literal(
																" L" + def.layer() + " " + def.name()
																		+ " (" + def.id() + ") " + level + "/"
																		+ def.maxLevel() + "  "
																		+ dev.g2xmc.talent.TalentProgression
																				.describeRefusal(refusal)), false);
													}
													return 1;
												})))
								.then(Commands.literal("spend")
										.then(Commands.argument("id", StringArgumentType.word())
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													String id = StringArgumentType.getString(ctx, "id");
													dev.g2xmc.data.TalentDefinition def = dev.g2xmc.data.GameplayData
															.talent(id);
													if (def == null) {
														ctx.getSource().sendFailure(Component.literal("未知天赋: " + id));
														return 0;
													}
													dev.g2xmc.talent.TalentProgression.Result result =
															dev.g2xmc.talent.TalentProgression.spend(player, id);
													if (result == dev.g2xmc.talent.TalentProgression.Result.SPENT) {
														ctx.getSource().sendSuccess(() -> Component.literal(
																dev.g2xmc.talent.TalentProgression.describe(result,
																		def.name())), false);
														return 1;
													}
													ctx.getSource().sendFailure(Component.literal(
															dev.g2xmc.talent.TalentProgression.describe(result,
																	def.name())));
													return 0;
												}))))
						.then(Commands.literal("gear").requires(G2Permissions::admin)
								.then(Commands.literal("open").executes(ctx -> {
									ServerPlayer player = ctx.getSource().getPlayerOrException();
									if (!dev.g2xmc.equipment.GearMenu.openFor(player)) {
										ctx.getSource().sendFailure(Component.translatable(
												"menu.g2xmc.gear.unavailable"));
										return 0;
									}
									ctx.getSource().sendSuccess(() -> Component.translatable(
											"menu.g2xmc.gear.opened"), false);
									return 1;
								})))
						.then(Commands.literal("combat")
								.executes(ctx -> {
									ServerPlayer player = ctx.getSource().getPlayerOrException();
									boolean desired = !dev.g2xmc.combat.CombatState.isActive(player.getUUID());
									if (!dev.g2xmc.combat.WeaponSlots.setCombat(player, desired)) {
										ctx.getSource().sendFailure(combatRefusal(player));
										return 0;
									}
									boolean active = dev.g2xmc.combat.CombatState.isActive(player.getUUID());
									ctx.getSource().sendSuccess(() -> Component.literal(
											"战斗模式: " + (active ? "开" : "关")), false);
									return 1;
								})
								.then(Commands.literal("on").executes(ctx -> {
									ServerPlayer player = ctx.getSource().getPlayerOrException();
									if (!dev.g2xmc.combat.WeaponSlots.setCombat(player, true)) {
										ctx.getSource().sendFailure(combatRefusal(player));
										return 0;
									}
									ctx.getSource().sendSuccess(() -> Component.literal("战斗模式: 开"), false);
									return 1;
								}))
								.then(Commands.literal("off").executes(ctx -> {
									ServerPlayer player = ctx.getSource().getPlayerOrException();
									if (!dev.g2xmc.combat.WeaponSlots.setCombat(player, false)) {
										ctx.getSource().sendFailure(combatRefusal(player));
										return 0;
									}
									ctx.getSource().sendSuccess(() -> Component.literal("战斗模式: 关"), false);
									return 1;
								}))
								.then(Commands.literal("assign").requires(G2Permissions::admin)
										.then(Commands.argument("slot",
												IntegerArgumentType.integer(0,
														dev.g2xmc.combat.WeaponLoadout.SIDEARM))
												.then(Commands.argument("weapon",
														StringArgumentType.word())
														.suggests(weaponIds())
														.executes(ctx -> {
															ServerPlayer player = ctx.getSource()
																	.getPlayerOrException();
															int slot = IntegerArgumentType.getInteger(ctx, "slot");
															String id = StringArgumentType.getString(
																	ctx, "weapon");
															if (dev.g2xmc.data.GameplayData.weapon(id) == null) {
																ctx.getSource().sendFailure(
																		Component.literal("未知枪型: " + id));
																return 0;
															}
															boolean changed = dev.g2xmc.combat.WeaponSlots
																	.assign(player, slot,
																			dev.g2xmc.combat.GunState
																					.create(id));
															if (!changed) {
																ctx.getSource().sendFailure(
																		Component.literal(
																				"无法放入武器槽 " + slot));
																return 0;
															}
															ctx.getSource().sendSuccess(() -> Component.literal(
																	"已把 " + id + " 放入武器槽 " + slot),
																	false);
															return 1;
														}))))
								.then(Commands.literal("fire")
										.then(Commands.argument("slot", IntegerArgumentType.integer(0, 3))
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													int slot = IntegerArgumentType.getInteger(ctx, "slot");
													return dev.g2xmc.combat.WeaponSlots.fire(player, slot) ? 1 : 0;
												})))
								.then(Commands.literal("reload")
										.then(Commands.argument("slot", IntegerArgumentType.integer(0, 3))
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													int slot = IntegerArgumentType.getInteger(ctx, "slot");
													if (!dev.g2xmc.combat.CombatState.isActive(player.getUUID())) return 0;
													return dev.g2xmc.combat.WeaponSwap.beginReload(player, slot) ? 1 : 0;
												})))
								// S3a test entry only: the player-facing backpack entry is
								// S3c. Debug-gated for the same reason as the other probes.
								.then(Commands.literal("eat").requires(G2Permissions::debug)
										.then(Commands.argument("slot",
												IntegerArgumentType.integer(0, dev.g2xmc.combat.CombatEating.MAX_SLOT))
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													int slot = IntegerArgumentType.getInteger(ctx, "slot");
													dev.g2xmc.combat.CombatEating.Start result =
															dev.g2xmc.combat.CombatEating.start(player, slot, "");
													switch (result) {
														case STARTED -> ctx.getSource().sendSuccess(
																() -> Component.literal("开始进食，物品栏槽 " + slot), false);
														case BUSY -> ctx.getSource().sendFailure(
																Component.literal("已经在进食"));
														case NO_BACKPACK -> ctx.getSource().sendFailure(
																Component.literal("先 /g2 backpack open"));
														case DUPLICATE -> ctx.getSource().sendFailure(
																Component.literal("重复的请求 id"));
														case INVALID_HINT -> ctx.getSource().sendFailure(
																Component.literal("请求格式无效"));
														case NOT_IN_COMBAT -> ctx.getSource().sendFailure(
																Component.literal("不在战斗模式"));
														case DOWNED -> ctx.getSource().sendFailure(
																Component.literal("倒地中不能进食"));
														case SLOT_INVALID -> ctx.getSource().sendFailure(
																Component.literal("无效物品栏槽"));
														case NO_ITEM -> ctx.getSource().sendFailure(
																Component.literal("该槽为空"));
														case NOT_FOOD -> ctx.getSource().sendFailure(
																Component.literal("该物品不是食物"));
														case COOLDOWN -> ctx.getSource().sendFailure(
																Component.literal("该物品正在冷却"));
														case HAND_BUSY -> ctx.getSource().sendFailure(
																Component.literal("正在使用其他物品"));
														case REFUSED_FULL -> ctx.getSource().sendFailure(
																Component.literal("饱食度已满"));
													}
													return result == dev.g2xmc.combat.CombatEating.Start.STARTED
															? 1 : 0;
												})))
								.then(Commands.literal("backpack").requires(G2Permissions::debug)
										.then(Commands.literal("open").executes(ctx -> {
											ServerPlayer player = ctx.getSource().getPlayerOrException();
											boolean opened = dev.g2xmc.combat.CombatBackpack.open(player);
											if (!opened) {
												ctx.getSource().sendFailure(Component.literal(
														"不在战斗模式或倒地中，不能打开背包会话"));
												return 0;
											}
											ctx.getSource().sendSuccess(() -> Component.literal(
													"背包会话已打开"), false);
											return 1;
										}))
										.then(Commands.literal("close").executes(ctx -> {
											ServerPlayer player = ctx.getSource().getPlayerOrException();
											dev.g2xmc.combat.CombatBackpack.close(player);
											ctx.getSource().sendSuccess(() -> Component.literal(
													"背包会话已关闭"), false);
											return 1;
										})))
								.then(Commands.literal("roll").executes(ctx -> {
									ServerPlayer player = ctx.getSource().getPlayerOrException();
									return dev.g2xmc.combat.CombatRoll.act(player, player.isSprinting())
											? 1 : 0;
								}))
								.then(Commands.literal("melee").executes(ctx -> {
									ServerPlayer player = ctx.getSource().getPlayerOrException();
									return dev.g2xmc.combat.QuickMelee.attack(player) ? 1 : 0;
								}))
								.then(Commands.literal("select")
										.then(Commands.argument("slot", IntegerArgumentType.integer(0, 3))
												.executes(ctx -> {
													ServerPlayer player = ctx.getSource().getPlayerOrException();
													int slot = IntegerArgumentType.getInteger(ctx, "slot");
													return dev.g2xmc.combat.WeaponSlots.select(player, slot) ? 1 : 0;
												})))
								.then(Commands.literal("cycle").executes(ctx -> {
									ServerPlayer player = ctx.getSource().getPlayerOrException();
									int slot = dev.g2xmc.combat.WeaponSwap.cycle(player);
									ctx.getSource().sendSuccess(() -> Component.literal("当前武器槽: " + slot), false);
									return slot < 0 ? 0 : 1;
								}))
								.then(Commands.literal("aim").executes(ctx -> {
									ServerPlayer player = ctx.getSource().getPlayerOrException();
									int slot = dev.g2xmc.combat.WeaponSwap.activeSlot(player);
									boolean aiming = slot >= 0
											&& dev.g2xmc.combat.AimState.isAiming(player, slot);
									return dev.g2xmc.combat.WeaponSlots.aim(player, !aiming) ? 1 : 0;
								})))
						// Camp purchases (issue #31). Admin-gated for now: the paid entry point
						// stays closed until the acceptance in that issue passes.
						.then(Commands.literal("camp").requires(G2Permissions::admin)
								.then(Commands.literal("register").executes(ctx -> {
									ServerPlayer player = ctx.getSource().getPlayerOrException();
									dev.g2xmc.world.camp.CampSavedData data =
											dev.g2xmc.world.camp.CampPurchases.data(ctx.getSource().getServer());
									dev.g2xmc.world.camp.CampSavedData.Camp camp = data.registerCamp(
											player.level().dimension(),
											player.blockPosition().getX(),
											player.blockPosition().getY(),
											player.blockPosition().getZ());
									ctx.getSource().sendSuccess(() -> Component.literal(
											"已登记营地 " + dev.g2xmc.block.CampTerminalBlock.shortId(camp.campId())),
											false);
									return 1;
								}))
								.then(Commands.literal("list").executes(ctx -> {
									ServerPlayer player = ctx.getSource().getPlayerOrException();
									dev.g2xmc.world.camp.CampSavedData data =
											dev.g2xmc.world.camp.CampPurchases.data(ctx.getSource().getServer());
									if (data.camps().isEmpty()) {
										ctx.getSource().sendSuccess(() -> Component.literal("没有已登记的营地"), false);
										return 0;
									}
									for (dev.g2xmc.world.camp.CampSavedData.Camp camp : data.camps()) {
										ctx.getSource().sendSuccess(() -> Component.literal(
												dev.g2xmc.block.CampTerminalBlock.shortId(camp.campId())
														+ " " + camp.dimension().identifier()
														+ " @ " + camp.x() + "," + camp.y() + "," + camp.z()
														+ (camp.active() ? "" : " [停用]")
														+ " 已授权=" + data.authorized(camp.campId())),
												false);
									}
									return 1;
								}))
								.then(Commands.literal("buy")
										.then(Commands.argument("camp", StringArgumentType.word())
												.suggests((ctx, builder) -> {
													ServerPlayer player = ctx.getSource().getPlayer();
													if (player != null) {
														for (dev.g2xmc.world.camp.CampSavedData.Camp camp
																: dev.g2xmc.world.camp.CampPurchases
																		.data(ctx.getSource().getServer()).camps()) {
															builder.suggest(dev.g2xmc.block.CampTerminalBlock
																	.shortId(camp.campId()));
														}
													}
													return builder.buildFuture();
												})
												.then(Commands.argument("facility", StringArgumentType.word())
														.suggests((ctx, builder) -> {
															for (dev.g2xmc.world.camp.FacilityAuthorization.Facility f
																	: dev.g2xmc.world.camp.FacilityAuthorization.Facility
																			.values()) {
																builder.suggest(f.name().toLowerCase());
															}
															return builder.buildFuture();
														})
														.executes(ctx -> {
															ServerPlayer player = ctx.getSource()
																	.getPlayerOrException();
															String campArg = StringArgumentType.getString(ctx, "camp");
															String facilityArg =
																	StringArgumentType.getString(ctx, "facility");
															return buyCamp(player, ctx.getSource(), campArg, facilityArg);
														})))))));
	}

	/** Resolves the short camp id and facility name, then buys through the real ledger. */
	private static int buyCamp(ServerPlayer player, CommandSourceStack source,
			String campArg, String facilityArg) {
		dev.g2xmc.world.camp.CampSavedData data =
				dev.g2xmc.world.camp.CampPurchases.data(source.getServer());
		java.util.Optional<dev.g2xmc.world.camp.CampSavedData.Camp> found = data.camps().stream()
				.filter(camp -> dev.g2xmc.block.CampTerminalBlock.shortId(camp.campId())
						.equalsIgnoreCase(campArg))
				.findFirst();
		if (found.isEmpty()) {
			source.sendFailure(Component.literal("未知营地: " + campArg));
			return 0;
		}
		dev.g2xmc.world.camp.FacilityAuthorization.Facility facility;
		try {
			facility = dev.g2xmc.world.camp.FacilityAuthorization.Facility
					.valueOf(facilityArg.toUpperCase(java.util.Locale.ROOT));
		} catch (IllegalArgumentException e) {
			source.sendFailure(Component.literal("未知设施: " + facilityArg));
			return 0;
		}
		// The command has no client-side click to hang an id on, so it derives one from a
		// one-second bucket per (player, camp, facility): a double-click inside that second
		// is one purchase, and the next second is a new attempt. A GUI would pass an id per
		// click instead; this is only good enough for the temporary admin entry point.
		java.util.UUID settlementId = java.util.UUID.nameUUIDFromBytes(
				("camp-buy:" + player.getUUID() + ":" + found.get().campId() + ":" + facility
						+ ":" + (player.level().getGameTime() / 20)).getBytes(java.nio.charset.StandardCharsets.UTF_8));

		dev.g2xmc.world.camp.CampPurchases.Result result = dev.g2xmc.world.camp.CampPurchases.buy(
				source.getServer(), player, settlementId, found.get().campId(), facility);
		return switch (result) {
			case dev.g2xmc.world.camp.CampPurchases.Bought bought -> {
				source.sendSuccess(() -> Component.literal("已购买 "
						+ dev.g2xmc.block.CampTerminalBlock.facilityName(facility)
						+ (bought.record().giftDue() ? "（含赠品）" : "")), false);
				yield 1;
			}
			case dev.g2xmc.world.camp.CampPurchases.Refused refused -> {
				source.sendFailure(Component.literal("拒绝: " + refused.reason()));
				yield 0;
			}
			case dev.g2xmc.world.camp.CampPurchases.Deferred deferred -> {
				source.sendFailure(Component.literal("暂缓（有未完成的结算）: " + deferred.why()));
				yield 0;
			}
			case dev.g2xmc.world.camp.CampPurchases.Rejected rejected -> {
				source.sendFailure(Component.literal("无法受理: " + rejected.reason()));
				yield 0;
			}
		};
	}
	private static Component combatRefusal(ServerPlayer player) {
		return Component.literal(player.isPassenger() ? "请先下坐骑" : "倒地中无法退出战斗");
	}

	private static int attachmentTarget(ServerPlayer player) {
		var loadout = Profiles.get(player).loadout;
		int active = dev.g2xmc.combat.WeaponSwap.activeSlot(player);
		if (active >= 0 && !loadout.get(active).isEmpty()) return active;
		for (int slot = 0; slot < dev.g2xmc.combat.WeaponLoadout.MELEE; slot++) {
			if (!loadout.get(slot).isEmpty()) return slot;
		}
		return -1;
	}

	private static com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack> weaponIds() {
		return (ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
				dev.g2xmc.data.GameplayData.weapons().keySet(), builder);
	}
}
