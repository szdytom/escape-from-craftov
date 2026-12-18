package dev.craftov;

import com.entropy.tacz_turrets.turret.TurretEntity;
import com.refinedmods.refinedstorage.api.storage.Storage;
import com.refinedmods.refinedstorage.common.api.storage.PlayerActor;
import com.refinedmods.refinedstorage.common.grid.GridBlockEntity;
import com.refinedmods.refinedstorage.common.grid.GridContainerMenu;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.event.common.GunDrawEvent;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.api.event.common.GunFirePostEvent;
import com.tacz.guns.api.event.common.GunMeleeEvent;
import com.tacz.guns.api.event.common.GunReloadEvent;
import com.tacz.guns.api.event.common.GunShootEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.config.common.GunConfig;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.init.ModAttributes;
import com.tacz.guns.init.ModBlocks;
import com.tacz.guns.resource.modifier.custom.SilenceModifier;
import dev.craftovweight.WeightContent;
import dev.searchablecrates.LootCrate;
import dev.searchablecrates.LootBag;
import dev.searchablecrates.SearchableCrates;
import earth.terrarium.heracles.common.handlers.syncing.QuestSyncer;
import earth.terrarium.heracles.common.utils.ModUtils;
import it.unimi.dsi.fastutil.Pair;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.player.AnvilRepairEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

final class RaidServer {
    private static final int MAX_SQUAD_SIZE = 6;
    private static final int EXTRACT_TICKS = 100;
    private static final int BASE_COMFORT_DURATION = 200;
    private static final int BASE_COMFORT_REFRESH = 20;
    private static final String RAID_SEED = "craftov_raid_seed";
    private static final String SQUAD_EXPLOSIVE = "craftov_squad_explosive";
    private static final String WARDEN_KEY = "craftov_warden_key";
    private static final String WILDLIFE_WATER_HIT = "craftov_water_hit";
    private static final long RECONNECT_MILLIS = 60_000;
    private static final int RECOVERY_DELAY = 10 * 20;
    private static final TagKey<Block> UNBREACHABLE = TagKey.create(Registries.BLOCK, Craftov.id("unbreachable"));
    private static final ResourceLocation RAID_BULLET_RESISTANCE = Craftov.id("raid_bullet_resistance");
    private static final ResourceLocation TRAINING_MOBILITY = Craftov.id("training_mobility");
    private static final ResourceLocation TRAINING_FITNESS = Craftov.id("training_fitness");
    private static final ResourceLocation TRAINING_CARRY = Craftov.id("training_carry");

    private enum Status { ALIVE, DOWNED, DISCONNECTED, DEAD }

    private static final class Member {
        final String name;
        final GunnerHearing.Footsteps footsteps = new GunnerHearing.Footsteps();
        Status status = Status.ALIVE;
        Vec3 lastSafe;
        Vec3 deathPosition;
        Vec3 logoutPosition;
        float logoutYaw;
        long reconnectUntil;
        List<Carried> waiting = List.of();
        int downs;
        RaidRevive revive;
        Vec3 downedPosition;
        ItemStack downedCursor = ItemStack.EMPTY;
        int recoveryAt;
        int nextDrawNoise;
        int consumeNoiseAt;

        Member(String name, Vec3 spawn) {
            this.name = name;
            lastSafe = spawn;
        }
    }

    private record Carried(int slot, ItemStack stack, boolean ornament) {}

    private record NoiseListener(YardGunner gunner, Vec3 point, double strength, boolean following) {}

    private static final class Raid {
        final long seed;
        final RaidDestination destination;
        final Map<UUID, Member> members = new LinkedHashMap<>();
        final Map<UUID, RaidEncounters.Encounter> enemies = new LinkedHashMap<>();
        final Set<UUID> disabledSentries = new HashSet<>();
        final Map<UUID, GunnerFireSlots<Mob>> fireSlots = new LinkedHashMap<>();
        final Map<UUID, GunnerFireSlots<Mob>> sentryFireSlots = new LinkedHashMap<>();
        final List<RaidEncounters.Encounter> pendingEncounters = new ArrayList<>();
        final Map<Integer, List<RaidEncounters.Encounter>> pendingSquads = new LinkedHashMap<>();
        final Map<Integer, YardGunner.GunnerSquad> gunnerSquads = new LinkedHashMap<>();
        ArenaPreparation preparation;
        RoadLightCoverage roadCoverage;
        final List<UUID> squad;
        final long deploymentStarted = System.nanoTime();
        long assemblyStarted;
        long assemblyFinished;
        int progressNotice;
        final Set<UUID> spectators = new HashSet<>();
        ArenaWorld.Site preparedSite;
        ArenaWorld.Site site;
        RaidMap map;
        RaidLayout.Point waypoint;
        ServiceBridge serviceBridge;
        Set<ArenaWorld.Exit> litExits = Set.of();
        int extractTicks;
        long experience;
        boolean wardenRetreat;
        boolean wardenCacheUnlocked;
        FieldOperations operations;
        boolean traderSpawned;
        SnowArena snow;
        RaidWildlife wildlife;
        CinderBlazes blazes;
        final Map<UUID, List<BlockPos>> snowRallyPosts = new HashMap<>();
        long snowStairStart;
        long snowStairLast = Long.MIN_VALUE;
        boolean snowSecondPhase;
        boolean snowEscortLost;
        Vec3 snowContact;
        long snowLastResponse;
        final Set<Integer> snowResponded = new HashSet<>();
        long snowAlarmAt;
        boolean snowAlarmSent;
        final Map<Integer, Long> snowReinforcements = new LinkedHashMap<>();
        final Set<Integer> triggeredAmbushes = new HashSet<>();

        Raid(long seed, RaidDestination destination, List<UUID> squad) {
            this.seed = seed;
            this.destination = destination;
            this.squad = squad;
        }
    }

    private MinecraftServer server;
    private ServerLevel base;
    private ServerLevel arena;
    private RaidConfig config;
    private SnowArena.Catalog snowCatalog;
    private Manufacturing manufacturing;
    private FishingLoot fishingLoot;
    private TeamData team;
    private TradePrices prices;
    private BaseShop shop;
    private Raid raid;
    private final Map<RaidDestination, ArenaPreparation> basePreparations = new EnumMap<>(RaidDestination.class);
    private final Set<RaidDestination> preparedAtBase = EnumSet.noneOf(RaidDestination.class);
    private final Set<RaidDestination> failedPreviews = EnumSet.noneOf(RaidDestination.class);
    private int nextBasePreparation;
    private Entity arenaPlacement;
    private final Map<BlockPos, CraftQueue> fieldCrafts = new LinkedHashMap<>();
    private final Set<UUID> ready = new HashSet<>();

    void start(ServerStartedEvent event) {
        MinecraftServer starting = event.getServer();
        ServerLevel actionLevel = starting.getLevel(RaidDestination.YARD.dimension);
        if (actionLevel == null && !starting.isDedicatedServer()) return;

        server = starting;
        base = server.overworld();
        try {
            if (actionLevel == null) {
                throw new IOException("Missing Craftov action dimension. Enable craftov_world.zip.");
            }
            if (starting.getLevel(RaidDestination.CINDER.dimension) == null) {
                throw new IOException("Missing Cinder Reach dimension. Create a new Craftov world.");
            }
            config = RaidConfig.load(server);
            if (starting.getLevel(RaidDestination.SNOW.dimension) != null) snowCatalog = SnowArena.Catalog.load(server);
            manufacturing = Manufacturing.load(server, config.base());
            fishingLoot = FishingLoot.load(server);
        } catch (IOException | RuntimeException failure) {
            throw new IllegalStateException("Could not initialize Craftov: " + failure.getMessage(), failure);
        }
        team = TeamData.get(base);
        if (!team.currentFormat()) {
            throw new IllegalStateException("This Craftov save predates the rebuilt maps. Create a new Craftov world.");
        }
        team.initializeFunds(config.rules().funds());
        if (Operations.complete(team, Operations.DANCE_WITH_FIRE)) unlockFireballRecipe(null);
        QuestBook.install(manufacturing, team);
        try {
            BaseJukeboxMigration.run(base, config.base(), team);
            if (BaseLayout.redesigned(config.base())) {
                BaseLayout.install(base, config.base(), team);
            } else if (!team.basePlaced) {
                ArenaWorld.place(base, config.base().structure(), config.base().origin(), Rotation.NONE,
                        RandomSource.create(1L));
                base.setDefaultSpawnPos(config.base().spawn(), 0);
                team.basePlaced = true;
                team.setDirty();
            }
            WarehouseMigration.run(base, config.base(), team);
            BaseBedroom.upgrade(base, config.base());
        } catch (IOException failure) {
            throw new IllegalStateException("Could not upgrade Craftov base", failure);
        }
        prices = TradePrices.from(config.rules(), team);
        shop = new BaseShop(this);
        if (!BaseLayout.redesigned(config.base())) {
            if (!team.baseTradeUpdated) {
                BaseTrader.updateOldCounters(base, config.base());
                team.baseTradeUpdated = true;
            }
            if (!team.baseCookyardUpdated) team.baseCookyardUpdated = BaseCookyard.upgrade(base, config.base());
            if (!team.baseBookshelvesUpdated) team.baseBookshelvesUpdated = BaseBookshelves.upgrade(base, config.base());
            if (team.baseCookyardUpdated && !team.baseRepairsApplied) team.baseRepairsApplied = BaseRepairs.apply(base, config.base());
            placeRepairAnvil();
            placeEnderChest();
        }
        manufacturing.prepareBase(base, team, BaseLayout.redesigned(config.base()));
        DecorativeSigns.migrateBase(base, config.base(), team);
        boolean interrupted = team.arenaDirty || !team.inFlight.isEmpty();
        if (interrupted) {
            team.clearOnLogin.addAll(team.inFlight);
            team.inFlight.clear();
            Craftov.LOG.info("Discarded an unfinished Craftov raid during startup");
        }
        for (var level : server.getAllLevels()) {
            if (!RaidDestination.isArena(level.dimension())) continue;
            if (interrupted) ArenaWorld.discardEntities(level);
            for (long forced : level.getForcedChunks().toLongArray()) {
                level.setChunkForced(net.minecraft.world.level.ChunkPos.getX(forced),
                        net.minecraft.world.level.ChunkPos.getZ(forced), false);
            }
        }
        team.arenaDirty = false;
        team.setDirty();
        server.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, server);
        server.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
        server.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, server);
        server.getGameRules().getRule(GameRules.RULE_DO_PATROL_SPAWNING).set(false, server);
        server.getGameRules().getRule(GameRules.RULE_DOINSOMNIA).set(false, server);
        server.getGameRules().getRule(GameRules.RULE_LIMITED_CRAFTING).set(true, server);
        // Minecraft uses the save icon for server status when there is no server-icon.png.
        server.getWorldScreenshotFile().ifPresent(RaidServer::installWorldIcon);
        Craftov.LOG.info("Craftov ready. Loaded {} cargo yard templates, {} Cinder Reach templates and {} manufacturing recipes.",
                config.yard().modules().values().stream().mapToInt(List::size).sum(),
                config.cinder().modules().values().stream().mapToInt(List::size).sum(), manufacturing.recipes().size());
    }

    private static void installWorldIcon(Path iconFile) {
        try (var source = RaidServer.class.getResourceAsStream("/assets/craftov/world_icon.png")) {
            if (source == null) throw new IOException("Missing bundled Craftov world icon");
            byte[] icon = source.readAllBytes();
            if (Files.isRegularFile(iconFile) && Files.size(iconFile) == icon.length
                    && Arrays.equals(Files.readAllBytes(iconFile), icon)) return;

            Path temporary = Files.createTempFile(iconFile.getParent(), "craftov-icon-", ".png");
            try {
                Files.write(temporary, icon);
                Files.move(temporary, iconFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException failure) {
            Craftov.LOG.warn("Could not install Craftov world icon at {}", iconFile, failure);
        }
    }

    void stop(ServerStoppingEvent event) {
        if (event.getServer() != server) return;
        basePreparations.values().forEach(ArenaPreparation::close);
        basePreparations.clear();
        preparedAtBase.clear();
        failedPreviews.clear();
        nextBasePreparation = 0;
        if (raid != null && raid.roadCoverage != null) raid.roadCoverage.close();
        if (team != null && raid != null) {
            if (raid.preparation != null) raid.preparation.close();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (raid.members.containsKey(player.getUUID())) {
                    if (isDowned(player)) clearDownedPose(player);
                    clearTrainingAttributes(player);
                    takeInventory(player);
                }
            }
            team.setDirty();
        }
        raid = null;
        ready.clear();
        fieldCrafts.clear();
        team = null;
        prices = null;
        shop = null;
        config = null;
        snowCatalog = null;
        manufacturing = null;
        fishingLoot = null;
        base = null;
        arena = null;
        server = null;
    }

    void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (config == null || !(event.getEntity() instanceof ServerPlayer player)) return;
        updateTrainingCapacities(player);
        prices.sendTo(player);
        BaseRange.sync(player, config.base());
        UUID id = player.getUUID();
        if (team.clearOnLogin.remove(id)) {
            takeInventory(player);
            team.setDirty();
        }
        if (raid == null || raid.site == null) {
            returnToBase(player);
            reconcileRecipeObjectives(player);
            QuestBook.sync(team, player, false);
            return;
        }
        QuestBook.sync(team, player, false);
        Member member = raid.members.get(id);
        if (member != null && member.status == Status.DISCONNECTED) {
            if (member.reconnectUntil > System.currentTimeMillis()) {
                takeInventory(player);
                for (Carried item : member.waiting) {
                    if (item.ornament) Ornaments.restore(player, item.slot, item.stack);
                    else player.getInventory().setItem(item.slot, item.stack);
                }
                player.getInventory().setChanged();
                member.waiting = List.of();
                member.status = Status.ALIVE;
                enterRaid(player, member.logoutPosition);
                player.sendSystemMessage(Component.translatable("message.craftov.raid_rejoined"));
                return;
            }
            expire(member);
        }
        if (member != null) takeInventory(player);
        spectate(player);
    }

    void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (team == null || !(event.getEntity() instanceof ServerPlayer player)) return;
        updateTrainingCapacities(player);
        if (atBase(player) && !player.isSpectator()) applyTrainingAttributes(player, 0);
        else if (isActive(player)) applyTrainingAttributes(player, raidBulletResistance());
    }

    void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (config == null || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.serverLevel() == arena) clearTrainingAttributes(player);
        UUID id = player.getUUID();
        ready.remove(id);
        if (raid == null) return;
        raid.spectators.remove(id);
        Member member = raid.members.get(id);
        stopRescuing(player, "unavailable");
        if (member != null && member.status == Status.DOWNED) {
            eliminate(player, member, member.downedPosition);
            raid.spectators.remove(id);
            return;
        }
        if (member == null || member.status != Status.ALIVE) return;
        member.waiting = takeInventory(player);
        member.logoutPosition = ArenaWorld.inside(raid.destination, player.position()) ? player.position() : member.lastSafe;
        member.logoutYaw = player.getYRot();
        member.reconnectUntil = System.currentTimeMillis() + RECONNECT_MILLIS;
        member.status = Status.DISCONNECTED;
        cancelCountdown();
        notifyRaid(Component.translatable("message.craftov.teammate_disconnected",
                member.name, RECONNECT_MILLIS / 1000));
    }

    void tick(ServerTickEvent.Post event) {
        if (config == null || event.getServer() != server) return;
        if (team.baseCrafts.tick()) team.setDirty();
        fieldCrafts.values().forEach(CraftQueue::tick);
        if (server.getTickCount() % 20 == 0) BaseTrader.maintain(base, config.base());
        if (server.getTickCount() % 5 == 0 && !prices.availability().equals(TradePrices.Availability.from(team))) refreshPrices();
        if (raid != null && raid.preparation != null) tickPreparation();
        long now = System.currentTimeMillis();
        if (raid != null && raid.site != null) {
            float passiveExhaustion = server.getTickCount() % 20 == 0 ? rules().raidExhaustionPerMinute() / 60 : 0;
            for (var entry : raid.members.entrySet()) {
                Member member = entry.getValue();
                if (member.status == Status.DISCONNECTED && member.reconnectUntil <= now) expire(member);
                if (member.status != Status.ALIVE) continue;
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                if (player == null) continue;
                if (player.serverLevel() != arena || !ArenaWorld.inside(raid.destination, player.position())) {
                    eliminate(player, member, member.lastSafe);
                } else {
                    if (raid.snow != null && raid.site.layout().snow().peak(player.getBlockX(), player.getBlockZ())) {
                        move(player, arena, member.lastSafe, GameType.ADVENTURE);
                    }
                    if (raid.snow != null) raid.operations.rideMetro(player);
                    if (passiveExhaustion > 0 && !player.isSpectator()) player.causeFoodExhaustion(passiveExhaustion);
                    if (player.onGround() && !player.isInLava()) member.lastSafe = player.position();
                    recover(player, member);
                    var footstep = member.footsteps.sample(player.position(), server.getTickCount(),
                            player.onGround() && !player.isPassenger(), player.isCrouching(), player.isSprinting());
                    if (footstep != null) playerNoise(player, footstep, 0.5);
                }
            }
            if (tickDowned() || raid.members.values().stream().allMatch(member -> member.status == Status.DEAD)) {
                finish(Map.of());
            } else {
                activateTrader();
                activateEncounters();
                if (server.getTickCount() % 5 == 0) {
                    var active = arena.players().stream().filter(this::isActive).toList();
                    raid.wildlife.activate(arena, raid.destination, active);
                    if (raid.blazes != null) raid.blazes.activate(arena, active);
                    if (raid.snow != null) raid.snow.activateWallSentries(arena, active);
                    tickAmbushes(active);
                }
                if (raid.snow != null) tickSnow();
                tickExtraction();
            }
        }

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (raid != null && raid.site != null && raid.spectators.contains(player.getUUID())) {
                if (player.serverLevel() != arena || !ArenaWorld.inside(raid.destination, player.position())) {
                    move(player, arena, Vec3.atBottomCenterOf(raid.site.spawn()), GameType.SPECTATOR);
                }
            } else if (!isActive(player) && !isDowned(player) && !atBase(player) && !player.isCreative()) {
                returnToBase(player);
            }
            if (atBase(player) && !player.isSpectator()) refreshBaseComfort(player);
            RaidDaylight.syncLegacyClient(player);
        }
        if (raid != null && raid.site != null && server.getTickCount() % 5 == 0) updateMapPlayers();
        if (event.hasTime()) {
            if (raid == null) tickBasePreparation();
            else if (raid.site != null && raid.roadCoverage != null) tickRoadCoverage();
        }
    }

    private void refreshBaseComfort(ServerPlayer player) {
        if (server.getTickCount() % BASE_COMFORT_REFRESH != 0) return;
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, BASE_COMFORT_DURATION, 1, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.SATURATION, BASE_COMFORT_DURATION, 0, false, false, true));
    }

    private void updateMapPlayers() {
        var markers = new ArrayList<RaidMapPlayers.Marker>();
        int now = server.getTickCount();
        for (var entry : raid.members.entrySet()) {
            var member = entry.getValue();
            Vec3 position = member.deathPosition;
            int downedTicks = 0;
            if (member.status == Status.ALIVE) {
                var player = server.getPlayerList().getPlayer(entry.getKey());
                if (player == null || player.serverLevel() != arena) continue;
                position = player.position();
            } else if (member.status == Status.DOWNED) {
                position = member.downedPosition;
                downedTicks = member.revive.downedTicks(now);
            }
            if (position != null) {
                markers.add(new RaidMapPlayers.Marker(entry.getKey(), member.name,
                        position.x, position.y, position.z,
                        member.status == Status.DEAD, member.status == Status.DOWNED, downedTicks));
            }
        }
        for (var player : arena.players()) {
            if (raid.members.containsKey(player.getUUID()) || raid.spectators.contains(player.getUUID())) {
                var totem = availableTotemRescue(player, now);
                int totemTicks = totem == null ? RaidMapPlayers.NO_TOTEM : totem.totemTicks(now);
                new RaidMapPlayers(markers, rescueProgress(player.getUUID(), now), totemTicks, raid.waypoint).sendTo(player);
            }
        }
    }

    void setWaypoint(ServerPlayer player, RaidLayout.Point point) {
        if (raid == null || raid.site == null || player.serverLevel() != arena) return;
        if (!raid.members.containsKey(player.getUUID()) && !raid.spectators.contains(player.getUUID())) return;
        if (point != null && (point.x() < 0 || point.z() < 0
                || point.x() >= raid.destination.edge || point.z() >= raid.destination.edge)) return;
        raid.waypoint = point;
        updateMapPlayers();
    }

    void interact(PlayerInteractEvent.RightClickBlock event) {
        if (config == null || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (isDowned(player)) {
            event.setCanceled(true);
            return;
        }
        BlockPos pos = event.getPos();
        var state = player.serverLevel().getBlockState(pos);
        if (state.is(Blocks.CRAFTING_TABLE)) {
            consume(event);
            if (event.getHand() == InteractionHand.MAIN_HAND && canCraftAt(player, pos, atBase(player))) {
                CraftMenu.open(player, this, pos, atBase(player));
            }
            return;
        }
        if (state.is(Blocks.BREWING_STAND) || state.is(ModBlocks.GUN_SMITH_TABLE.get())) {
            consume(event);
            if (event.getHand() == InteractionHand.MAIN_HAND) Manufacturing.tell(player, "gun_table_managed");
            return;
        }
        if (player.serverLevel() == base && !player.isSpectator()) {
            if (atBase(player) && event.getHand() == InteractionHand.MAIN_HAND && !player.isShiftKeyDown()) {
                var stations = config.base().stations();
                if (pos.equals(BaseStorage.terminal(config.base())) && base.getBlockEntity(pos) instanceof GridBlockEntity) {
                    var oldMenu = player.containerMenu;
                    var result = base.getBlockState(pos).useWithoutItem(base, player, event.getHitVec());
                    if (result.consumesAction()) {
                        consume(event);
                        if (player.containerMenu != oldMenu && player.containerMenu instanceof GridContainerMenu
                                && advance(player, "base_chest", 1)) syncQuests(player);
                        return;
                    }
                }
                if (pos.equals(stations.get(RaidConfig.Station.TASKS))) {
                    consume(event);
                    QuestBook.open(team, player);
                    return;
                }
                if (pos.equals(stations.get(RaidConfig.Station.DEPARTURE))) {
                    consume(event);
                    DeploymentMenu.open(player, this, pos);
                    return;
                }
            }
            var held = event.getItemStack();
            if (!player.isCreative() && !held.is(Items.CHEST) && !BaseSouvenirs.contains(held)) {
                event.setUseItem(TriState.FALSE);
            }
        }
        if (!isActive(player)) return;
        if (raid.snow != null) {
            if (raid.snow.alarmPanel(pos)) {
                consume(event);
                if (event.getHand() == InteractionHand.MAIN_HAND) {
                    if (!raid.snowAlarmSent && !raid.snow.alarmCut()) {
                        raid.snow.cutAlarm();
                        arena.setBlock(pos, arena.getBlockState(pos).setValue(LeverBlock.POWERED, true), Block.UPDATE_ALL);
                    }
                    player.displayClientMessage(Component.translatable(raid.snowAlarmSent
                            ? "message.craftov.snow_alarm_sent" : "message.craftov.snow_alarm_cut"), true);
                }
                return;
            }
            if (raid.snow.reserveCrate(pos) && !raid.snow.cacheLocked(pos) && event.getHand() == InteractionHand.MAIN_HAND) {
                snowContact(Vec3.atCenterOf(pos));
            }
            if (raid.snow.cacheLocked(pos)) {
                consume(event);
                if (event.getHand() == InteractionHand.MAIN_HAND) {
                    player.displayClientMessage(Component.translatable("message.craftov.snow_cache_locked"), true);
                }
                return;
            }
            // Vanilla minecarts place an entity. Allow that interaction on Frostfield rails in Adventure mode.
            if (pos.getY() == SnowLayout.RAIL && event.getItemStack().is(Items.MINECART)
                    && arena.getBlockState(pos).is(BlockTags.RAILS)
                    && event.getItemStack().getItem().useOn(new UseOnContext(player, event.getHand(), event.getHitVec())).consumesAction()) {
                consume(event);
                return;
            }
        }
        if (pos.equals(raid.site.wardenCache()) && !raid.wardenCacheUnlocked) {
            consume(event);
            if (event.getHand() == InteractionHand.MAIN_HAND) openWardenCache(player, event);
            return;
        }
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        for (ArenaWorld.Exit exit : raid.site.exits()) {
            if (exit.lever().equals(pos)) {
                consume(event);
                requestExtract(player);
                return;
            }
        }
        var bridge = raid.serviceBridge;
        boolean wasDamaged = bridge != null && bridge.damaged();
        if (raid.operations.interact(pos, player)) {
            if (wasDamaged && !bridge.damaged()) {
                raid.map = raid.map.withServiceBridge(raid.site.layout().terrain(), bridge);
                arena.players().forEach(raid.map::sendTo);
            }
            consume(event);
            return;
        }
        if (event.getItemStack().is(Items.TNT) && !SearchableCrates.isCrate(arena.getBlockState(pos))) {
            consume(event);
            primeTnt(player, event);
        }
    }

    void interactTrader(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer player
                && event.getTarget() instanceof TurretEntity turret && event.getHand() == InteractionHand.MAIN_HAND
                && event.getItemStack().is(Craftov.SENTRY_BYPASS.get()) && isActive(player) && raid.snow != null) {
            if (!player.hasLineOfSight(turret) || !bypassSentry(player, event.getItemStack(), turret)) {
                player.displayClientMessage(Component.translatable("message.craftov.sentry_bypass_target"), true);
            }
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
        if (RaidWildlife.isWildlife(event.getTarget())) {
            event.setCanceled(true);
            return;
        }
        if (config == null || !(event.getEntity() instanceof ServerPlayer player)
                || event.getLevel() != base || !BaseTrader.isTrader(event.getTarget())) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        Entity trader = event.getTarget();
        BaseTrader.openShop(trader, player, shop, viewer -> atBase(viewer) && trader.isAlive()
                && trader.level() == viewer.level() && viewer.distanceToSqr(trader) < 64);
    }

    boolean canCraftAt(ServerPlayer player, BlockPos pos, boolean inBase) {
        return player.getServer() == server && player.isAlive() && !player.isSpectator() && !isDowned(player)
                && pos.closerToCenterThan(player.position(), 8) && player.serverLevel().getBlockState(pos).is(Blocks.CRAFTING_TABLE)
                && (inBase ? atBase(player) && manufacturing.position(Manufacturing.Station.WORKBENCH).equals(pos)
                           : isActive(player));
    }

    Manufacturing manufacturing() {
        return manufacturing;
    }

    CraftQueue craftQueue(BlockPos pos, boolean inBase) {
        return inBase ? team.baseCrafts : fieldCrafts.computeIfAbsent(pos.immutable(), ignored -> new CraftQueue());
    }

    Storage warehouseStorage() {
        return BaseStorage.itemStorage(base, config.base());
    }

    boolean isWarehouseTerminal(Level level, BlockPos pos) {
        return config != null && level == base && pos.equals(BaseStorage.terminal(config.base()));
    }

    boolean managesManufacturing(MinecraftServer instance) {
        return instance != null && instance == server && manufacturing != null;
    }

    void applyQuestStatuses(ServerPlayer player, Map<String, ModUtils.QuestStatus> statuses) {
        if (team != null && player.server == server) statuses.putAll(QuestBook.statuses(team, player.getUUID()));
    }

    private boolean registerRecipe(Manufacturing.Recipe recipe) {
        if (!recipe.visible(team) || !team.learnedRecipes.add(recipe.id())) return false;
        team.setDirty();
        return true;
    }

    private void unlockFireballRecipe(@Nullable ServerPlayer player) {
        var recipe = manufacturing.recipe(Manufacturing.FIREBALL);
        if (recipe == null || !recipe.available(team) || !registerRecipe(recipe)) return;
        if (player != null) notifyRecipes(player, List.of(recipe));
    }

    boolean readManufacturingBook(ServerPlayer player, ItemStack book) {
        if (!managesManufacturing(player.getServer()) || player.isSpectator()) return false;
        if (!atBase(player)) {
            Manufacturing.tell(player, "register_hint");
            return false;
        }
        var recipe = manufacturing.bookRecipe(book);
        if (recipe == null || !recipe.visible(team)) return false;
        if (registerRecipe(recipe)) {
            book.shrink(1);
            player.getInventory().setChanged();
            notifyRecipes(player, List.of(recipe));
        } else {
            Manufacturing.tell(player, "already_registered", recipe.output().displayName());
        }
        return true;
    }

    boolean buyRecipe(ServerPlayer player, Manufacturing.Recipe recipe) {
        if (!atBase(player) || recipe.basePrice() <= 0 || !recipe.available(team)
                || team.funds < recipe.basePrice() || !registerRecipe(recipe)) return false;
        team.funds -= recipe.basePrice();
        team.setDirty();
        notifyRecipes(player, List.of(recipe));
        return true;
    }

    private void notifyRecipes(ServerPlayer player, List<Manufacturing.Recipe> recipes) {
        if (recipes.isEmpty()) return;
        var names = Component.empty();
        for (var recipe : recipes) {
            if (!names.getSiblings().isEmpty()) names.append(Component.translatable("craftov.craft.separator"));
            names.append(recipe.output().displayName());
        }
        server.getPlayerList().broadcastSystemMessage(Component.translatable(
                "manufacturing.craftov.team_registered", names), false);
        syncQuests(player);
    }

    private void openWardenCache(ServerPlayer player, PlayerInteractEvent.RightClickBlock event) {
        var pos = event.getPos();
        for (var hand : InteractionHand.values()) {
            var key = player.getItemInHand(hand);
            if (!key.is(Craftov.WARDEN_KEY.get())) continue;
            var data = key.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            if (!data.contains(WARDEN_KEY) || data.getLong(WARDEN_KEY) != raid.seed) continue;
            if (arena.getBlockEntity(pos) instanceof LootCrate) {
                key.shrink(1);
                raid.wardenCacheUnlocked = true;
                arena.getBlockState(pos).useWithoutItem(arena, player, event.getHitVec());
                if (team.recordWardenCacheOpened()) syncQuests(player);
                return;
            }
        }
        player.displayClientMessage(Component.translatable("message.craftov.warden_cache_locked"), true);
    }

    void breakBlock(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && isDowned(player)) {
            event.setCanceled(true);
            return;
        }
        if (config == null || event.getLevel() != base || event.getPlayer().isCreative()) return;
        if (!(event.getPlayer() instanceof ServerPlayer player) || !atBase(player)) {
            event.setCanceled(true);
            return;
        }
        var pos = event.getPos();
        var state = event.getState();
        if (state.is(Blocks.CHEST) && insideBaseWalls(pos)) return;
        if (BaseSouvenirs.contains(state) && insideBaseDisplayArea(pos)) {
            var dropPosition = BaseSouvenirs.dropPosition(state, pos);
            if (dropPosition.equals(pos)) return;
            // Two-block displays drop their item from the lower half.
            event.setCanceled(true);
            var lowerState = base.getBlockState(dropPosition);
            if (lowerState.is(state.getBlock()) && BaseSouvenirs.dropPosition(lowerState, dropPosition).equals(dropPosition)) {
                player.gameMode.destroyBlock(dropPosition);
            }
            return;
        }
        event.setCanceled(true);
    }

    boolean canMineTrap(ServerPlayer player, BlockPos pos, Block trapBlock) {
        if (!isActive(player) || raid.site == null) return false;
        return raid.site.traps().contains(trapBlock == Blocks.TNT ? pos : pos.below());
    }

    boolean canMinePot(ServerPlayer player, BlockPos pos) {
        return isActive(player) && ArenaWorld.inside(raid.destination, Vec3.atCenterOf(pos));
    }

    boolean canHarvestCrop(ServerPlayer player, BlockPos pos, Block crop) {
        if (!isActive(player) || raid.site == null) return false;
        if (raid.snow != null) return raid.snow.isLaboratoryCrop(pos, crop);
        return raid.site.layout().parcels().stream().anyMatch(parcel -> parcel.kind() == RaidDevelopments.Kind.ALLOTMENTS
                && pos.getY() == parcel.y() + 1 && parcel.bounds().contains(pos.getX(), pos.getZ()));
    }

    void placeBlock(BlockEvent.EntityPlaceEvent event) {
        if (config == null || event.getLevel() != base || !(event.getEntity() instanceof ServerPlayer player)
                || player.isCreative()) return;
        var pos = event.getPos();
        if (atBase(player)) {
            if (event.getPlacedBlock().is(Blocks.CHEST) && insideBaseWalls(pos) && !isTraderPosition(pos)
                    && !BaseStorage.warehouseBounds(config.base()).isInside(pos)) return;
            if (BaseSouvenirs.contains(event.getPlacedBlock()) && canPlaceBaseSouvenir(pos)
                    && (!(event instanceof BlockEvent.EntityMultiPlaceEvent multi)
                        || multi.getReplacedBlockSnapshots().stream().allMatch(snapshot -> canPlaceBaseSouvenir(snapshot.getPos())))) {
                return;
            }
        }
        event.setCanceled(true);
    }

    private boolean canPlaceBaseSouvenir(BlockPos pos) {
        return insideBaseDisplayArea(pos) && !isTraderPosition(pos);
    }

    private boolean isTraderPosition(BlockPos pos) {
        var trader = config.base().trader();
        return pos.equals(trader) || pos.equals(trader.above());
    }

    private static void consume(PlayerInteractEvent.RightClickBlock event) {
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private void primeTnt(ServerPlayer player, PlayerInteractEvent.RightClickBlock event) {
        if (event.getFace() == null) return;
        BlockPos adjacent = event.getPos().relative(event.getFace());
        if (protectedFromExplosive(Vec3.atCenterOf(adjacent)) || !arena.isEmptyBlock(adjacent)) return;
        var tnt = new PrimedTnt(arena, adjacent.getX() + 0.5, adjacent.getY(), adjacent.getZ() + 0.5, player);
        if (arena.addFreshEntity(tnt)) {
            event.getItemStack().shrink(1);
            noteCombat(player);
            arena.playSound(null, adjacent, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1, 1);
        }
    }

    void crossbowShot(ArrowLooseEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (isDowned(player)) {
                event.setCanceled(true);
                return;
            }
            stopRescuing(player, "attack");
        }
        ItemStack crossbow = event.getBow();
        if (!crossbow.is(Items.CROSSBOW)) return;
        var projectiles = crossbow.getOrDefault(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY);
        boolean fireball = projectiles.contains(Craftov.FIREBALL.get());
        if (!fireball && !projectiles.contains(Items.TNT)) return;
        // Vanilla fires a regular arrow for an unrecognized charged item.
        event.setCanceled(true);
        if (!(event.getEntity() instanceof ServerPlayer player) || !isActive(player)
                || !ArenaWorld.inside(raid.destination, player.position()) || raid.site == null
                || ArenaWorld.protectedByExit(player.blockPosition(), raid.site.exits())) return;
        InteractionHand hand = crossbow == player.getMainHandItem() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (crossbow != player.getItemInHand(hand)) return;

        boolean launched = fireball ? RaidExplosives.launchFireball(player)
                : RaidExplosives.launchTnt(player, player.getLookAngle().scale(1.35).add(0, 0.35, 0), 40);
        if (!launched) return;

        noteCombat(player);
        crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY);
        crossbow.hurtAndBreak(3, player, LivingEntity.getSlotForHand(hand));
        player.awardStat(Stats.ITEM_USED.get(Items.CROSSBOW));
        CriteriaTriggers.SHOT_CROSSBOW.trigger(player, crossbow);
        if (advance(player, fireball ? Operations.CROSSBOW_FIREBALL : Operations.CROSSBOW_TNT, 1)) syncQuests(player);
    }

    void damage(LivingIncomingDamageEvent event) {
        if (config == null) return;
        if (event.getEntity() instanceof ServerPlayer player && !isActive(player)) {
            event.setCanceled(true);
            return;
        }
        if (RaidExplosives.isSnowFireball(event.getSource().getDirectEntity())) {
            if (!snowFireballTarget(event.getEntity())) {
                event.setCanceled(true);
                return;
            }
            event.setAmount(Math.min(event.getAmount(), 4.0F));
        }
        if (RaidExplosives.isLaunchedFireball(event.getSource().getDirectEntity())
                && (raid == null || raid.site == null || event.getEntity().level() != arena
                        || protectedFromExplosive(event.getEntity().position()))) {
            event.setCanceled(true);
            return;
        }
        if (RaidExplosives.isSentryRocket(event.getSource().getDirectEntity())) {
            if (!(event.getEntity() instanceof ServerPlayer)
                    || !event.getSource().is(DamageTypeTags.IS_EXPLOSION)
                    || protectedFromExplosive(event.getEntity().position())) {
                event.setCanceled(true);
                return;
            }
            event.setAmount(Math.min(event.getAmount(), RaidExplosives.SENTRY_ROCKET_DAMAGE));
        }
        var bomber = RaidExplosives.bomberOwner(event.getSource().getDirectEntity());
        if (bomber != null) {
            if (raid == null || raid.site == null || event.getEntity().level() != arena
                    || protectedFromExplosive(event.getEntity().position())
                    || bomber.equals(event.getEntity().getUUID())) {
                event.setCanceled(true);
                return;
            }
            event.setAmount(Math.min(event.getAmount(), 14.0F));
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            int reduction = event.getSource().is(DamageTypeTags.IS_EXPLOSION)
                    ? Ornaments.value(player, Ornaments.Effect.BLAST)
                    : event.getSource().is(DamageTypeTags.IS_FIRE) ? Ornaments.value(player, Ornaments.Effect.HEAT) : 0;
            if (reduction > 0) event.setAmount(event.getAmount() * (1 - reduction / 100F));
        }
        if (event.getSource().getEntity() instanceof ServerPlayer shooter && isActive(shooter)
                && event.getSource().getDirectEntity() instanceof EntityKineticBullet && event.getEntity() != shooter) {
            int bonus = Ornaments.value(shooter, Ornaments.Effect.DAMAGE);
            if (event.getEntity() instanceof YardGunner) {
                bonus += Operations.shootingTrainingBonusPercent(team, shooter.getUUID());
            }
            if (bonus > 0) event.setAmount(event.getAmount() * (1 + bonus / 100F));
        }
        if (raid != null && raid.snow != null && event.getEntity() instanceof YardGunner victim
                && event.getSource().is(com.tacz.guns.init.ModDamageTypes.BULLETS_TAG)) {
            var encounter = raid.enemies.get(victim.getUUID());
            if (encounter != null) event.setAmount(event.getAmount() * (1 - encounter.duty().snowBulletResistance()));
        }
        if (event.getEntity() instanceof YardGunner victim && event.getSource().getEntity() instanceof YardGunner shooter) {
            if (!victim.isFriendlyTo(shooter)) {
                // Keep skirmishes local long enough for the squad to encounter them.
                event.setAmount(event.getAmount() * 0.36F);
            } else {
                event.setCanceled(true);
            }
        }
    }

    void gunShot(GunShootEvent event) {
        if (event.getLogicalSide() != LogicalSide.SERVER || config == null
                || !(event.getShooter() instanceof ServerPlayer player)) return;
        if (!canStartGunShot(player, event.getGunItemStack())) event.setCanceled(true);
        else if (isActive(player)) stopRescuing(player, "attack");
    }

    boolean isPracticing(ServerPlayer player) {
        return config != null && player.serverLevel() == base && BaseLayout.redesigned(config.base())
                && !isDowned(player) && BaseRange.eligible(player, config.base().origin());
    }

    float practiceTargetDamage(ServerPlayer shooter, float damage) {
        if (team == null || shooter.serverLevel() != base) return damage;
        int bonus = Operations.shootingTrainingBonusPercent(team, shooter.getUUID());
        return damage * (1 + bonus / 100F);
    }

    boolean canStartGunShot(ServerPlayer player, ItemStack gun) {
        if (config == null || isActive(player)) return true;
        if (!isPracticing(player)) return false;
        if (BaseRange.explosive(player, gun)) {
            player.displayClientMessage(Component.translatable("message.craftov.range_explosive"), true);
            return false;
        }
        return !GunDurability.blocked(gun);
    }

    void gunMelee(GunMeleeEvent event) {
        if (event.getLogicalSide() != LogicalSide.SERVER || !(event.getShooter() instanceof ServerPlayer player)) return;
        if (isDowned(player)) event.setCanceled(true);
        else stopRescuing(player, "attack");
    }

    void gunFire(GunFireEvent event) {
        if (config == null || event.getLogicalSide() != LogicalSide.SERVER
                || !(event.getShooter() instanceof ServerPlayer player)) return;
        if (!canStartGunShot(player, event.getGunItemStack()) || GunDurability.blocked(event.getGunItemStack())) {
            event.setCanceled(true);
        }
    }

    void gunFired(GunFirePostEvent event) {
        if (config == null || event.getLogicalSide() != LogicalSide.SERVER) return;
        var shooter = event.getShooter();
        if (raid != null && raid.site != null && shooter.level() == arena && raid.destination != RaidDestination.CINDER
                && (shooter instanceof YardGunner || shooter instanceof ServerPlayer member && isActive(member))) {
            RaidWildlife.gunfire(arena, shooter.position());
        }
        if (raid != null && raid.snow != null && shooter.level() == arena
                && (shooter instanceof YardGunner || shooter instanceof TurretEntity
                || shooter instanceof ServerPlayer member && isActive(member))) snowContact(shooter.position());
        if (!(shooter instanceof ServerPlayer player) || !isActive(player)) return;
        var gun = event.getGunItemStack();
        var attachments = IGunOperator.fromLivingEntity(player).getCacheProperty();
        Pair<Integer, Boolean> silence = attachments == null ? null : attachments.getCache(SilenceModifier.ID);
        var condition = GunDurability.condition(gun, rules().gunDurability());
        int care = Ornaments.value(player, Ornaments.Effect.GUN_CARE);
        if (condition != null && !condition.blocked() && (care == 0 || player.getRandom().nextInt(100) >= care)) {
            var worn = new GunDurability.Condition(condition.maximum(), condition.remaining() - 1);
            GunDurability.set(gun, worn);
            player.getInventory().setChanged();
            if (worn.worn() != condition.worn() && gun == player.getMainHandItem()) OrnamentGuns.refresh(player);
            if (worn.blocked()) player.displayClientMessage(GunDurability.repairWarning(), true);
        }
        noteCombat(player);
        int soundReduction = silence == null ? 0 : Math.clamp(
                (long) GunConfig.DEFAULT_GUN_FIRE_SOUND_DISTANCE.get() - silence.left(), 0, YardGunner.MAX_HEARING);
        int stealth = Ornaments.value(player, Ornaments.Effect.STEALTH);
        int maxHearing = YardGunner.shotHearingRange(YardGunner.MAX_HEARING, soundReduction);
        if (maxHearing == 0) return;
        Vec3 shot = player.position();
        var listeners = arena.getEntitiesOfClass(YardGunner.class, player.getBoundingBox().inflate(maxHearing),
                enemy -> enemy.isAlive() && enemy.canHearShot(shot, soundReduction, stealth)
                        && arena.isPositionEntityTicking(enemy.blockPosition()));
        if (raid.destination == RaidDestination.CINDER) {
            CinderBridgeGarrison.hearShot(raid.site.layout(), player.blockPosition(), shot, listeners);
        }
        listeners.sort(Comparator.comparingDouble(enemy -> enemy.distanceToSqr(shot)));
        var groups = new HashSet<Integer>();
        var garrisons = new LinkedHashMap<RaidEncounters.Garrison, List<YardGunner>>();
        for (YardGunner enemy : listeners) {
            if (enemy.fortressPost() != null || raid.snow != null && raid.snowContact != null
                    && enemy.snowLaboratory()) continue;
            if (enemy.isBridgeSentry()) {
                enemy.hearShot(shot);
                continue;
            }
            // At most three squads or garrisons investigate each shot.
            boolean roomForGroup = groups.size() + garrisons.size() < 3;
            var garrison = enemy.garrison();
            if (garrison != null) {
                if (roomForGroup) garrisons.computeIfAbsent(garrison, unused -> new ArrayList<>());
            } else if (roomForGroup || groups.contains(enemy.group())) {
                groups.add(enemy.group());
                enemy.hearShot(shot);
            }
        }
        if (garrisons.isEmpty()) return;
        for (var entry : raid.enemies.entrySet()) {
            var roster = garrisons.get(entry.getValue().garrison());
            if (roster != null && arena.getEntity(entry.getKey()) instanceof YardGunner guard
                    && guard.isAlive() && !guard.isNoAi() && arena.isPositionEntityTicking(guard.blockPosition())) {
                roster.add(guard);
            }
        }
        for (var guards : garrisons.values()) respondToGarrisonShot(guards, shot, soundReduction, stealth);
    }

    static int gunfireScouts(int guards) {
        return guards >= 4 ? 2 : guards >= 2 ? 1 : 0;
    }

    private static void respondToGarrisonShot(List<YardGunner> guards, Vec3 shot, int soundReduction, int stealth) {
        guards.sort(Comparator.comparing(YardGunner::scoutingGunfire).reversed()
                .thenComparingDouble(guard -> guard.distanceToSqr(shot)));
        int slots = gunfireScouts(guards.size());
        for (var guard : guards) {
            boolean hearing = guard.canHearShot(shot, soundReduction, stealth);
            boolean scouting = guard.scoutingGunfire();
            boolean assigned = slots > 0 && (scouting || hearing && guard.canScoutGunfire());
            if (assigned) slots--;
            if (hearing || scouting && !assigned) guard.hearGarrisonShot(shot, assigned);
        }
    }

    private void noteCombat(ServerPlayer player) {
        raid.members.get(player.getUUID()).recoveryAt = server.getTickCount() + RECOVERY_DELAY;
    }

    void gunDrawn(GunDrawEvent event) {
        if (event.getLogicalSide() != LogicalSide.SERVER || event.getCurrentGunItem().isEmpty()
                || !(event.getEntity() instanceof ServerPlayer player) || !isActive(player)) return;
        var member = raid.members.get(player.getUUID());
        int now = server.getTickCount();
        if (now < member.nextDrawNoise) return;
        member.nextDrawNoise = now + 10;
        playerNoise(player, GunnerHearing.Sound.DRAW, 1.2);
    }

    void gunReloading(GunReloadEvent event) {
        if (event.getLogicalSide() == LogicalSide.SERVER && event.getEntity() instanceof ServerPlayer player) {
            playerNoise(player, GunnerHearing.Sound.RELOAD, 1.2);
        }
    }

    void consumeNoise(LivingEntityUseItemEvent.Tick event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !isActive(player)) return;
        var member = raid.members.get(player.getUUID());
        if (member.consumeNoiseAt == 0 || event.getDuration() != member.consumeNoiseAt) return;
        var sound = switch (event.getItem().getUseAnimation()) {
            case EAT -> GunnerHearing.Sound.EAT;
            case DRINK -> GunnerHearing.Sound.DRINK;
            default -> null;
        };
        if (sound == null) return;
        member.consumeNoiseAt = 0;
        playerNoise(player, sound, player.getEyeHeight());
    }

    private void playerNoise(ServerPlayer player, GunnerHearing.Sound sound, double height) {
        if (!isActive(player) || raid.site == null || !player.isAlive() || player.isCreative() || player.isSpectator()
                || !ArenaWorld.inside(raid.destination, player.position())) return;
        Vec3 point = player.position();
        Vec3 origin = point.add(0, height, 0);
        UUID source = player.getUUID();
        int stealth = Ornaments.value(player, Ornaments.Effect.STEALTH);
        var candidates = arena.getEntitiesOfClass(YardGunner.class,
                player.getBoundingBox().inflate(sound.rangeFor(YardGunner.MAX_HEARING)),
                gunner -> gunner.isAlive() && gunner.canHearPlayer(point)
                        && arena.isPositionEntityTicking(gunner.blockPosition()));
        var listeners = new ArrayList<NoiseListener>();
        for (YardGunner gunner : candidates) {
            Vec3 response = point;
            if (gunner.fortressPost() != null) {
                response = CinderBridgeGarrison.noiseDestination(raid.site.layout(), gunner.fortressPost(), point);
                if (response == null) continue;
            }
            double strength = gunner.noiseStrength(sound, origin, stealth);
            if (strength < 0 || !gunner.acceptsNoise(source, strength)) continue;
            listeners.add(new NoiseListener(gunner, response, strength, gunner.isInvestigatingNoise(source)));
        }
        listeners.sort(Comparator.comparing(NoiseListener::following)
                .thenComparingDouble(NoiseListener::strength).reversed());
        var groups = new HashSet<Integer>();
        var investigators = new HashSet<Integer>();
        for (var listener : listeners) {
            var gunner = listener.gunner();
            int group = gunner.group();
            if (!gunner.isBridgeSentry() && !groups.contains(group) && groups.size() >= 2) continue;
            if (!gunner.isBridgeSentry()) groups.add(group);
            boolean investigate = !gunner.isBridgeSentry() && sound.investigates(listener.strength())
                    && investigators.add(group);
            gunner.hearPlayer(source, listener.point(), sound, listener.strength(), investigate);
        }
    }

    void combatDamage(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0) return;
        if (event.getEntity() instanceof ServerPlayer victim) stopRescuing(victim, "hurt");
        var source = event.getSource();
        if (raid != null && event.getEntity().level() == arena && event.getEntity() instanceof PolarBear bear
                && RaidWildlife.isWildlife(bear)) {
            Entity attacker = source.getEntity();
            var bomber = RaidExplosives.bomberOwner(source.getDirectEntity());
            if (attacker == null && bomber != null) attacker = arena.getEntity(bomber);
            if (attacker instanceof LivingEntity living) RaidWildlife.provoke(bear, living);
        }
        if (source.getEntity() instanceof ServerPlayer attacker && isActive(attacker)
                && event.getEntity() instanceof YardGunner) noteCombat(attacker);
        if (event.getEntity() instanceof ServerPlayer victim && isActive(victim) && isCombatDamage(source)) {
            noteCombat(victim);
        }
    }

    private static boolean isCombatDamage(DamageSource source) {
        return !source.is(DamageTypeTags.IS_FALL) && (source.getEntity() instanceof LivingEntity
                || RaidExplosives.bomberOwner(source.getDirectEntity()) != null);
    }

    private void recover(ServerPlayer player, Member member) {
        int now = server.getTickCount();
        if (now < member.recoveryAt || !player.isHurt()) return;
        int interval = Ornaments.value(player, Ornaments.Effect.RECOVERY);
        if (interval == 0) return;
        player.heal(1);
        member.recoveryAt = now + 20 * interval;
    }

    void eat(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !isActive(player)) return;
        var food = event.getItem().getFoodProperties(player);
        if (food == null) return;
        int percent = Ornaments.value(player, Ornaments.Effect.FOOD);
        if (percent == 0) return;
        var data = player.getFoodData();
        int nutrition = Ornaments.roundedNutrition(food.nutrition(), percent, player.getRandom());
        data.setFoodLevel(Math.min(20, data.getFoodLevel() + nutrition));
        data.setSaturation(Math.min(data.getFoodLevel(), data.getSaturationLevel() + food.saturation() * percent / 100F));
    }

    void enemyHit(LivingDamageEvent.Post event) {
        if (raid == null || !(event.getEntity() instanceof YardGunner enemy) || event.getNewDamage() <= 0
                || !raid.enemies.containsKey(enemy.getUUID())) return;
        Entity source = event.getSource().getEntity();
        var bomber = RaidExplosives.bomberOwner(event.getSource().getDirectEntity());
        if (bomber != null && source == null) {
            enemy.noteBomberHit(bomber);
            source = arena.getEntity(bomber);
        }
        if (source instanceof ServerPlayer player && isActive(player)) enemy.respondToHit(player);
        if (source instanceof YardGunner rival && !enemy.isFriendlyTo(rival)) enemy.respondToHit(rival);
        if (source instanceof PolarBear bear && RaidWildlife.isWildlife(bear)) enemy.respondToHit(bear);
    }

    void preventAutomaticTotem(LivingUseTotemEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && (isActive(player) || isDowned(player))) {
            event.setCanceled(true);
        }
    }

    void death(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (isDowned(player)) {
            event.setCanceled(true);
            player.setHealth(1);
            return;
        }
        if (!isActive(player)) return;
        event.setCanceled(true);
        Member member = raid.members.get(player.getUUID());
        if (!ArenaWorld.inside(raid.destination, player.position())) {
            eliminate(player, member, member.lastSafe);
            return;
        }
        int now = server.getTickCount();
        boolean canRecover = !RaidTotem.find(player.getInventory()).isEmpty() || arena.players().stream()
                .anyMatch(other -> other != player && (canRescueInRaid(other) || availableTotemRescue(other, now) != null));
        if (canRecover) down(player, member);
        else eliminate(player, member, member.lastSafe);
    }

    private void down(ServerPlayer player, Member member) {
        stopRescuing(player, "unavailable");
        member.status = Status.DOWNED;
        member.revive = new RaidRevive(server.getTickCount(), member.downs++);
        member.downedPosition = player.isInLava() ? member.lastSafe : player.position();
        member.downedCursor = player.containerMenu.getCarried();
        player.containerMenu.setCarried(ItemStack.EMPTY);
        player.closeContainer();
        player.stopUsingItem();
        player.stopRiding();
        player.setPose(Pose.FALL_FLYING);
        player.setForcedPose(Pose.FALL_FLYING);
        player.setHealth(1);
        player.setAbsorptionAmount(0);
        keepDownedInPlace(player, member);
        if (raid.extractTicks > 0) {
            for (ServerPlayer teammate : arena.players()) {
                if (isActive(teammate)) reviveNotice(teammate, "extract");
            }
        }
        cancelCountdown();
        for (ServerPlayer teammate : arena.players()) {
            if (teammate != player && isActive(teammate)) reviveNotice(teammate, "teammate_down", member.name);
        }
        updateMapPlayers();
    }

    private static void keepDownedInPlace(ServerPlayer player, Member member) {
        Vec3 anchor = member.downedPosition;
        double y = player.isInLava() ? member.lastSafe.y : player.getY();
        if (player.isInLava()) anchor = member.lastSafe;
        if (Math.abs(player.getX() - anchor.x) > 0.01 || Math.abs(player.getZ() - anchor.z) > 0.01 || player.getY() != y) {
            player.connection.teleport(anchor.x, y, anchor.z, player.getYRot(), player.getXRot());
        }
        member.downedPosition = new Vec3(anchor.x, y, anchor.z);
        player.setSprinting(false);
        player.setDeltaMovement(0, Math.min(0, player.getDeltaMovement().y), 0);
        player.resetFallDistance();
        player.setRemainingFireTicks(0);
    }

    private static void clearDownedPose(ServerPlayer player) {
        player.setForcedPose(null);
        player.setPose(Pose.STANDING);
    }

    private boolean canRescueInRaid(ServerPlayer player) {
        return isActive(player) && player.isAlive() && !player.isSpectator()
                && ArenaWorld.inside(raid.destination, player.position());
    }

    private boolean tickDowned() {
        if (raid.members.values().stream().noneMatch(member -> member.status == Status.DOWNED)) return false;
        int now = server.getTickCount();
        for (var entry : raid.members.entrySet()) {
            Member member = entry.getValue();
            if (member.status != Status.DOWNED) continue;
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) continue; // The logout handler eliminates the player before removal.
            if (player.serverLevel() != arena || !ArenaWorld.inside(raid.destination, player.position())) {
                eliminate(player, member, member.lastSafe);
                continue;
            }
            var revive = member.revive;
            ItemStack totem = revive.usingTotem() ? RaidTotem.find(player.getInventory()) : ItemStack.EMPTY;
            if (revive.usingTotem() && totem.isEmpty()) revive.setTotemHeld(false, now);
            if (revive.shouldEliminate(now)) {
                eliminate(player, member, member.downedPosition);
                reviveNotice(player, "expired");
                continue;
            }
            keepDownedInPlace(player, member);
            tickRescue(player, member, now);
            if (member.status == Status.DOWNED && revive.canCompleteTotem(now)) {
                ServerPlayer rescuer = revive.rescuer() == null ? null : server.getPlayerList().getPlayer(revive.rescuer());
                recoverDowned(player, member, 1);
                RaidTotem.consume(player, totem);
                if (rescuer != null) reviveNotice(rescuer, "self_rescued", member.name);
                updateMapPlayers();
            }
        }
        if (arena.players().stream().anyMatch(player -> canRescueInRaid(player)
                || availableTotemRescue(player, now) != null)) return false;
        for (var entry : raid.members.entrySet()) {
            Member member = entry.getValue();
            if (member.status != Status.DOWNED) continue;
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null) eliminate(player, member, member.downedPosition);
        }
        return true;
    }

    void holdTotem(ServerPlayer player, boolean held) {
        if (!isDowned(player) || player.serverLevel() != arena) return;
        if (held && RaidTotem.find(player.getInventory()).isEmpty()) return;
        if (raid.members.get(player.getUUID()).revive.setTotemHeld(held, server.getTickCount())) updateMapPlayers();
    }

    private RaidRevive availableTotemRescue(ServerPlayer player, int now) {
        if (!isDowned(player) || !ArenaWorld.inside(raid.destination, player.position())) return null;
        var revive = raid.members.get(player.getUUID()).revive;
        if ((!revive.usingTotem() && revive.downedTicks(now) == 0) || RaidTotem.find(player.getInventory()).isEmpty()) {
            return null;
        }
        return revive;
    }

    void rescueAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getEntity() instanceof ServerPlayer player && handleRescueClick(player, event.getTarget(), event.getHand())) {
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
        }
    }

    void rescueInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer player && handleRescueClick(player, event.getTarget(), event.getHand())) {
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
        }
    }

    private boolean handleRescueClick(ServerPlayer player, Entity target, InteractionHand hand) {
        if (isDowned(player)) return true;
        if (!(target instanceof ServerPlayer teammate) || !isDowned(teammate) || !canRescueInRaid(player)) return false;
        if (hand != InteractionHand.MAIN_HAND) return true;
        Member member = raid.members.get(teammate.getUUID());
        String obstruction = rescueObstruction(player, teammate);
        if (obstruction != null) reviveNotice(player, obstruction);
        else if (player.getUUID().equals(member.revive.rescuer())) return true;
        else if (member.revive.rescuer() != null) reviveNotice(player, "occupied");
        else if (rescueTarget(player.getUUID()) != null) reviveNotice(player, "already_rescuing");
        else if (member.revive.start(player.getUUID(), server.getTickCount())) {
            player.stopUsingItem();
            updateMapPlayers();
        }
        return true;
    }

    private String rescueObstruction(ServerPlayer rescuer, ServerPlayer target) {
        if (rescuer == null || !canRescueInRaid(rescuer) || target.serverLevel() != arena) return "unavailable";
        if (rescuer.distanceToSqr(target) > RaidRevive.RANGE * RaidRevive.RANGE) return "range";
        return rescuer.hasLineOfSight(target) ? null : "blocked";
    }

    private void tickRescue(ServerPlayer player, Member member, int now) {
        if (member.revive.rescuer() == null) return;
        ServerPlayer rescuer = server.getPlayerList().getPlayer(member.revive.rescuer());
        String obstruction = rescueObstruction(rescuer, player);
        if (obstruction != null) {
            interruptRescue(player, member, obstruction);
        } else if (member.revive.canComplete(now)) {
            recoverDowned(player, member, RaidRevive.REVIVED_HEALTH);
            reviveNotice(player, "revived", rescuer.getGameProfile().getName());
            reviveNotice(rescuer, "rescued", member.name);
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 1.1F);
            rescuer.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.6F, 1.1F);
            updateMapPlayers();
        }
    }

    private void recoverDowned(ServerPlayer player, Member member, float health) {
        member.status = Status.ALIVE;
        member.revive = null;
        member.downedPosition = null;
        clearDownedPose(player);
        player.setAbsorptionAmount(0);
        player.setHealth(health);
        int halfAirSupply = Math.ceilDiv(player.getMaxAirSupply(), 2);
        if (player.getAirSupply() < halfAirSupply) player.setAirSupply(halfAirSupply);
        noteCombat(player);
        ItemStack cursor = member.downedCursor;
        member.downedCursor = ItemStack.EMPTY;
        if (!cursor.isEmpty()) {
            player.getInventory().add(cursor);
            player.inventoryMenu.setCarried(cursor);
            player.inventoryMenu.broadcastChanges();
        }
    }

    private Map.Entry<UUID, Member> rescueTarget(UUID rescuer) {
        if (raid == null) return null;
        for (var entry : raid.members.entrySet()) {
            RaidRevive revive = entry.getValue().revive;
            if (revive != null && rescuer.equals(revive.rescuer())) return entry;
        }
        return null;
    }

    private RaidMapPlayers.Rescue rescueProgress(UUID player, int now) {
        Member member = raid.members.get(player);
        if (member != null && member.revive != null && member.revive.rescuer() != null) {
            return new RaidMapPlayers.Rescue(player, member.revive.rescueTicks(now), member.revive.durationTicks());
        }
        var target = rescueTarget(player);
        if (target == null) return null;
        RaidRevive revive = target.getValue().revive;
        return new RaidMapPlayers.Rescue(target.getKey(), revive.rescueTicks(now), revive.durationTicks());
    }

    private void stopRescuing(ServerPlayer player, String reason) {
        var target = rescueTarget(player.getUUID());
        if (target == null) return;
        interruptRescue(server.getPlayerList().getPlayer(target.getKey()), target.getValue(), reason);
    }

    private void interruptRescue(ServerPlayer target, Member member, String reason) {
        clearRescue(target, member.revive, reason);
        if (target != null && member.revive.shouldEliminate(server.getTickCount())) {
            eliminate(target, member, member.downedPosition);
        } else {
            updateMapPlayers();
        }
    }

    private void clearRescue(ServerPlayer target, RaidRevive revive, String reason) {
        UUID rescuerId = revive.rescuer();
        if (rescuerId == null) return;
        revive.interrupt();
        ServerPlayer rescuer = server.getPlayerList().getPlayer(rescuerId);
        if (rescuer != null) reviveNotice(rescuer, reason);
        if (target != null) reviveNotice(target, reason);
    }

    private static void reviveNotice(ServerPlayer player, String key, Object... arguments) {
        player.displayClientMessage(Component.translatable("revive.craftov." + key, arguments), true);
    }

    void attack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (isDowned(player)) event.setCanceled(true);
            else stopRescuing(player, "attack");
        }
    }

    void leftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (isDowned(player)) event.setCanceled(true);
            else stopRescuing(player, "attack");
        }
    }

    void useItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (isDowned(player)) {
            event.setCanceled(true);
            return;
        }
        var stack = event.getItemStack();
        if (stack.getItem() instanceof RaidRewards.Voucher voucher && atBase(player)) {
            voucher.redeem(player, stack);
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        } else if (stack.is(Craftov.SENTRY_BYPASS.get()) && isActive(player) && raid.snow != null) {
            var eye = player.getEyePosition();
            var end = player.pick(16, 1, false).getLocation();
            var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(player, eye, end,
                    player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
                    entity -> entity instanceof TurretEntity turret && turret.isSentry() && turret.isAlive(),
                    eye.distanceToSqr(end));
            if (hit != null && bypassSentry(player, stack, hit.getEntity())) {
                event.setCancellationResult(InteractionResult.SUCCESS);
            } else {
                player.displayClientMessage(Component.translatable("message.craftov.sentry_bypass_target"), true);
            }
            event.setCanceled(true);
        }
    }

    private boolean bypassSentry(ServerPlayer player, ItemStack stack, Entity target) {
        if (!(target instanceof TurretEntity turret) || !turret.isSentry() || !turret.isAlive()
                || !CinderSentries.isBuildingSentry(turret) || !raid.disabledSentries.add(turret.getUUID())) return false;
        stack.shrink(1);
        raid.operations.useSentryBypass();
        player.displayClientMessage(Component.translatable("message.craftov.sentry_bypassed"), true);
        return true;
    }

    boolean isSentryDisabled(TurretEntity turret) {
        return turret.level() == arena && raid != null && raid.disabledSentries.contains(turret.getUUID());
    }

    void ballisticLiner(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player && isActive(player)
                && event.getSource().is(com.tacz.guns.init.ModDamageTypes.BULLETS_TAG)
                && player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)
                        .getItem() instanceof net.minecraft.world.item.ArmorItem
                && Ornaments.equipped(player).stream().anyMatch(stack -> stack.is(Craftov.BALLISTIC_LINER.get()))) {
            event.setNewDamage(event.getNewDamage() * 0.88F);
        }
    }

    void executeHit(LivingDamageEvent.Pre event) {
        var target = event.getEntity();
        var source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer attacker) || attacker == target || !isActive(attacker)
                || target.level() != arena || !(event.getNewDamage() > target.getAbsorptionAmount())
                || source.is(DamageTypeTags.IS_EXPLOSION)) return;

        var direct = source.getDirectEntity();
        boolean melee = direct == attacker && source.is(DamageTypes.PLAYER_ATTACK);
        boolean projectile = direct instanceof Projectile
                && (direct instanceof EntityKineticBullet || source.is(DamageTypeTags.IS_PROJECTILE));
        if (!melee && !projectile) return;
        int threshold = Ornaments.value(attacker, Ornaments.Effect.EXECUTION);
        if (threshold == 0) return;

        float health = target.getHealth();
        var bulletHit = direct instanceof BulletExecutionHit hit ? hit : null;
        float beforeHit = bulletHit == null ? health : bulletHit.craftov$healthBeforeHit(health);
        if (!Ornaments.belowExecutionThreshold(beforeHit, target.getMaxHealth(), threshold)) return;

        if (bulletHit != null) bulletHit.craftov$consumeExecution();
        event.setNewDamage(Math.max(event.getNewDamage(), Math.nextUp(health + target.getAbsorptionAmount())));
    }

    void useItemStart(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (player instanceof ServerPlayer serverPlayer && isDowned(serverPlayer)) {
            event.setCanceled(true);
            return;
        }
        if (event.getItem().is(Items.POTION) && event.getDuration() > 0) {
            int reduction = Ornaments.value(player, Ornaments.Effect.QUICK_MEDICINE);
            if (reduction > 0) event.setDuration(Ornaments.shortenedDuration(event.getDuration(), reduction));
        }
        if (player instanceof ServerPlayer serverPlayer && isActive(serverPlayer)) {
            int itemDuration = event.getItem().getUseDuration(player);
            raid.members.get(player.getUUID()).consumeNoiseAt =
                    GunnerHearing.firstConsumptionSoundTick(itemDuration, event.getDuration());
        }
    }

    void swapHands(LivingSwapItemsEvent.Hands event) {
        if (event.getEntity() instanceof ServerPlayer player && isDowned(player)) event.setCanceled(true);
    }

    void heal(LivingHealEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isDowned(player)) event.setCanceled(true);
    }

    void pickupItem(ItemEntityPickupEvent.Pre event) {
        if (event.getPlayer() instanceof ServerPlayer player && isDowned(player)) event.setCanPickup(TriState.FALSE);
    }

    void interactLoot(PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget() instanceof LootBag && event.getEntity() instanceof ServerPlayer player
                && RaidDestination.isArena(player.level().dimension()) && !isActive(player)) {
            event.setCanceled(true);
        }
    }

    void entityDrops(LivingDropsEvent event) {
        if (raid != null && raid.site != null && event.getEntity().level() == arena
                && event.getEntity() instanceof TurretEntity turret && turret.isSentry()) {
            if (arena.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
                var loot = RaidSentries.loot(arena, turret, event, rules());
                event.getDrops().clear();
                collectDropBag(event, Component.translatable("menu.craftov.sentry_loot"), loot);
            }
            return;
        }
        if (raid != null && event.getEntity().level() == arena && event.getEntity() instanceof Mob mob
                && RaidWildlife.isWildlife(mob)) {
            RaidWildlife.drops(event, mob);
            return;
        }
        if (raid == null || !(event.getEntity() instanceof YardGunner gunner)) return;
        var encounter = raid.enemies.remove(gunner.getUUID());
        if (encounter == null) return;
        raid.snowRallyPosts.remove(gunner.getUUID());
        Entity killer = event.getSource().getEntity();
        if (encounter.duty() == RaidEncounters.Duty.WARDEN_ESCORT && !raid.wardenRetreat) {
            raid.wardenRetreat = true;
            raid.enemies.forEach((uuid, planned) -> {
                if (planned.duty() == RaidEncounters.Duty.FURNACE_WARDEN && arena.getEntity(uuid) instanceof YardGunner warden) {
                    warden.orderRetreat();
                }
            });
        }

        if (encounter.duty() == RaidEncounters.Duty.SNOW_COMMANDER) raid.snow.defeat();
        else if (raid.snow != null && encounter.group() == SnowDefense.COMMAND) raid.snowEscortLost = true;
        var loot = new ArrayList<ItemStack>();
        var weapon = gunner.primaryWeapon();
        var loadout = encounter.profile().weaponFor(weapon);
        if (killer instanceof ServerPlayer player && isActive(player)) {
            raid.operations.markDesertEagleRecovery(weapon);
            RaidExperience.drop(arena, gunner.position(), RaidExperience.amount(encounter.duty(), encounter.profile().type()), player);
            var profile = NpcValueLoot.profile(encounter.duty(), encounter.profile().type(), loadout);
            var spawn = encounter.pos();
            int region = RaidLayout.region(raid.destination, raid.site.layout(), spawn.getX(), spawn.getZ());
            for (int draw = 0; draw < encounter.valueLootRolls(); draw++) {
                rules().addLoot(loot, rules().npcValueLoot().roll(profile, raid.destination, region, gunner.getRandom()));
            }
            var direct = event.getSource().getDirectEntity();
            raid.operations.kill(encounter, gunner.blockPosition(), direct instanceof EntityKineticBullet bullet ? bullet.getGunId() : null);
        }
        if (loadout instanceof RaidConfig.Gun gun) {
            if (!encounter.duty().snow() || encounter.duty().elite()
                    || encounter.duty() == RaidEncounters.Duty.SNOW_COMMANDER) {
                rules().addLoot(loot, gun.lootAmmo(weapon, gunner.getRandom()));
            }
        } else if (loadout instanceof RaidConfig.Crossbow && encounter.duty() != RaidEncounters.Duty.SNOW_FIREBALL
                && gunner.carriedArrows().isEmpty()) {
            // Pre-loadout saves fired ordinary arrows and did not store a bundle in the inventory.
            rules().addLoot(loot, new ItemStack(Items.ARROW, RaidConfig.crossbowArrowBudget(gunner.getRandom())));
        }
        if (!weapon.isEmpty()) CustomData.update(DataComponents.CUSTOM_DATA, weapon,
                tag -> tag.putBoolean("craftov_salvaged_weapon", true));
        int carriedStart = loot.size();
        gunner.collectCarriedLoot(loot);
        for (int i = carriedStart; i < loot.size(); i++) {
            GunDurability.salvage(loot.get(i), rules().gunDurability(), gunner.getRandom());
        }
        if (encounter.duty() == RaidEncounters.Duty.BOMBER) {
            loot.add(new ItemStack(Items.TNT, 2));
        }
        if (encounter.duty() == RaidEncounters.Duty.FURNACE_WARDEN) {
            var key = new ItemStack(Craftov.WARDEN_KEY.get());
            CustomData.update(DataComponents.CUSTOM_DATA, key, data -> data.putLong(WARDEN_KEY, raid.seed));
            loot.add(key);
        }
        collectDropBag(event, Component.translatable("menu.craftov.gunner_loot", gunner.getName()), loot);
    }

    private void collectDropBag(LivingDropsEvent event, Component title, List<ItemStack> extraLoot) {
        var deceased = event.getEntity();
        Vec3 position = deceased.position();
        float yaw = deceased.getYRot();
        var drops = event.getDrops();
        var stacks = new ArrayList<ItemStack>(drops.size() + extraLoot.size());
        for (ItemEntity drop : drops) stacks.add(drop.getItem());
        int existingDrops = stacks.size();
        stacks.addAll(extraLoot);
        var registries = arena.registryAccess();
        int originalStackCount = stacks.size();
        for (int i = 0; i < originalStackCount; i++) {
            ItemStack weapon = stacks.get(i);
            var gun = IGun.getIGunOrNull(weapon);
            if (gun == null) continue;
            for (var type : AttachmentType.values()) {
                ItemStack attachment = gun.getAttachment(registries, weapon, type);
                if (attachment.isEmpty()) continue;
                gun.unloadAttachment(registries, weapon, type);
                stacks.add(attachment);
            }
        }
        if (SearchableCrates.spawnLootBag(arena, position, yaw, title, stacks)) {
            drops.clear();
            return;
        }
        for (ItemStack stack : stacks.subList(existingDrops, stacks.size())) {
            if (!stack.isEmpty()) drops.add(raidDrop(position, stack));
        }
    }

    void mobExperience(LivingExperienceDropEvent event) {
        var mob = event.getEntity();
        if (RaidWildlife.isWildlife(mob)) {
            event.setCanceled(true);
            return;
        }
        if (!CinderBlazes.isRaidBlaze(mob)) return;
        event.setCanceled(true);
        if (raid != null && raid.destination == RaidDestination.CINDER && mob.level() == arena
                && mob.getPersistentData().getLong(RAID_SEED) == raid.seed
                && event.getAttackingPlayer() instanceof ServerPlayer player && isActive(player)) {
            RaidExperience.drop(arena, mob.position(), 1, player);
        }
    }

    boolean dropBottledExperience(ServerLevel level, Vec3 position) {
        if (team == null || (level != base && (level != arena || raid == null || raid.site == null))) return false;
        RaidExperience.dropOrb(level, position, RaidExperience.BOTTLE_POINTS);
        return true;
    }

    void pickupExperience(PlayerXpEvent.PickupXp event) {
        ExperienceOrb orb = event.getOrb();
        if (!RaidExperience.isRaidOrb(orb)) return;
        event.setCanceled(true);
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || orb.isRemoved()) return;
        int amount = orb.getValue();
        Component notice;
        if (atBase(player) && !orb.getPersistentData().contains(RAID_SEED)) {
            team.creditRaidExperience(amount);
            notice = Component.translatable("ornament.craftov.base_pickup", amount, team.raidExperience);
        } else if (isActive(player) && orb.getPersistentData().getLong(RAID_SEED) == raid.seed) {
            raid.experience += amount;
            notice = Component.translatable("ornament.craftov.pickup", amount, raid.experience);
        } else {
            return;
        }
        player.take(orb, 1);
        orb.discard();
        player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5F, 1.0F);
        player.displayClientMessage(notice, true);
    }

    void snowFireballImpact(ProjectileImpactEvent event) {
        var projectile = event.getProjectile();
        if (projectile.level().isClientSide() || !RaidExplosives.isSnowFireball(projectile)) return;
        event.setCanceled(true);
        var impact = event.getRayTraceResult().getLocation();
        if (raid != null && raid.snow != null && projectile.level() == arena
                && raid.snow.fireballTarget(impact) && !protectedFromExplosive(impact)) {
            arena.explode(projectile, impact.x, impact.y, impact.z, 1.0F, false, Level.ExplosionInteraction.NONE);
        }
        projectile.discard();
    }

    void startExplosion(ExplosionEvent.Start event) {
        if (config != null && event.getLevel() == base) {
            event.setCanceled(true);
            return;
        }
        if (!raidExplosive(event.getExplosion().getDirectSourceEntity())) return;
        if (raid == null || raid.site == null || event.getLevel() != arena
                || protectedFromExplosive(event.getExplosion().center())) event.setCanceled(true);
    }

    void detonate(ExplosionEvent.Detonate event) {
        if (config == null || event.getLevel().isClientSide()) return;
        if (raid == null || raid.site == null || event.getLevel() != arena) {
            event.getAffectedBlocks().clear();
            event.getAffectedEntities().clear();
            return;
        }
        var explosive = event.getExplosion().getDirectSourceEntity();
        if (RaidExplosives.isSnowFireball(explosive)) {
            event.getAffectedBlocks().clear();
            event.getAffectedEntities().removeIf(entity -> !(entity instanceof ServerPlayer player) || !snowFireballTarget(player));
            return;
        }
        if (raid.snow != null) snowContact(event.getExplosion().center());
        if (RaidExplosives.isSentryRocket(explosive)) {
            event.getAffectedBlocks().clear();
            event.getAffectedEntities().removeIf(entity -> !(entity instanceof ServerPlayer player)
                    || !isActive(player) || protectedFromExplosive(entity.position()));
            return;
        }
        if (raid.destination != RaidDestination.CINDER) {
            RaidWildlife.gunfire(arena, event.getExplosion().center());
            RaidWildlife.waterImpact(arena, event.getExplosion().center());
        }
        if (raidExplosive(explosive)) {
            var bomber = RaidExplosives.bomberOwner(explosive);
            event.getAffectedEntities().removeIf(entity -> protectedFromExplosive(entity.position())
                    || entity.getUUID().equals(bomber));
        }
        var affectedBlocks = List.copyOf(event.getAffectedBlocks());
        event.getAffectedBlocks().clear();
        var owner = event.getExplosion().getIndirectSourceEntity();
        boolean fromActiveMember = owner instanceof ServerPlayer player && isActive(player);
        boolean fromSquad = owner == null
                ? explosive != null && explosive.getPersistentData().getBoolean(SQUAD_EXPLOSIVE)
                : owner instanceof ServerPlayer player && raid.members.containsKey(player.getUUID());
        var entities = event.getAffectedEntities().iterator();
        while (entities.hasNext()) {
            if (entities.next() instanceof TurretEntity turret && turret.isSentry()) {
                entities.remove();
                if (turret.isAlive() && !protectedFromExplosive(turret.position())
                        && affectedBlocks.contains(turret.blockPosition())) {
                    RaidSentries.breach(turret);
                    if (fromSquad && !turret.isAlive()) raid.operations.blastSentry();
                }
            }
        }
        for (BlockPos pos : affectedBlocks) {
            if (protectedFromExplosive(Vec3.atCenterOf(pos)) || raid.operations.isTarget(pos)
                    || raid.snow != null && (raid.snow.alarmPanel(pos) || raid.snow.protectsDamagedStairs(pos))) continue;
            var state = arena.getBlockState(pos);
            if (state.is(UNBREACHABLE) || SearchableCrates.isCrate(state)) continue;
            boolean destroyed = state.is(Blocks.DECORATED_POT) ? RaidPots.shatter(arena, pos, state, explosive)
                    : arena.destroyBlock(pos, false);
            if (destroyed && fromActiveMember) raid.operations.breach(pos, state);
        }
    }

    private static boolean raidExplosive(Entity entity) {
        return RaidExplosives.isSentryRocket(entity) || RaidExplosives.isLaunchedFireball(entity)
                || RaidExplosives.bomberOwner(entity) != null
                || (entity instanceof PrimedTnt tnt && tnt.getPersistentData().getBoolean(RaidExplosives.LAUNCHED_TNT));
    }

    private boolean protectedFromExplosive(Vec3 point) {
        return !ArenaWorld.inside(raid.destination, point) || ArenaWorld.protectedByExit(BlockPos.containing(point), raid.site.exits());
    }

    boolean addArenaPlacement(ServerLevel level, Entity entity) {
        var previous = arenaPlacement;
        arenaPlacement = entity;
        try {
            return level.addFreshEntity(entity);
        } finally {
            arenaPlacement = previous;
        }
    }

    void entityJoin(EntityJoinLevelEvent event) {
        if (config != null && event.getLevel() == base && event.getEntity() instanceof EntityKineticBullet projectile) {
            if (!event.loadedFromDisk() && projectile.getOwner() instanceof ServerPlayer shooter
                    && isPracticing(shooter) && !RaidExplosives.isExplosive(projectile)) {
                BaseRange.markPracticeBullet(projectile);
            } else {
                event.setCanceled(true);
            }
            return;
        }
        var entity = event.getEntity();
        if (entity instanceof Player || event.getLevel().isClientSide()
                || !RaidDestination.isArena(event.getLevel().dimension())) return;
        // Before the site is ready, admit only entities explicitly placed by the arena builder.
        if (raid == null || event.getLevel() != arena
                || (raid.site == null && (event.loadedFromDisk() || entity != arenaPlacement))) {
            event.setCanceled(true);
            return;
        }
        var data = entity.getPersistentData();
        if (event.loadedFromDisk()) {
            if (!data.contains(RAID_SEED) || data.getLong(RAID_SEED) != raid.seed) {
                event.setCanceled(true);
                return;
            }
            if (entity instanceof YardGunner gunner) {
                var encounter = raid.enemies.get(gunner.getUUID());
                if (encounter == null) event.setCanceled(true);
                else {
                    gunner.equip(encounter, false);
                    var squad = raid.gunnerSquads.get(encounter.group());
                    if (squad != null) attachSquadMember(squad, gunner, encounter);
                    if (raid.snowContact != null && encounter.duty().laboratory()) applySnowAlert(gunner, encounter);
                    var rally = raid.snowRallyPosts.get(gunner.getUUID());
                    if (rally != null) gunner.snowMoveTo(rally, !encounter.duty().laboratory());
                    if (raid.snowSecondPhase && encounter.duty() == RaidEncounters.Duty.SNOW_COMMANDER) gunner.orderRetreat();
                    if (raid.wardenRetreat) gunner.orderRetreat();
                }
            }
        } else {
            data.putLong(RAID_SEED, raid.seed);
            if (entity instanceof PrimedTnt tnt && tnt.getOwner() instanceof ServerPlayer player && isActive(player)) {
                // Primed TNT loses its vanilla owner when it is saved and reloaded.
                data.putBoolean(SQUAD_EXPLOSIVE, true);
            } else if (entity instanceof EntityKineticBullet projectile) {
                var owner = projectile.getOwner();
                if (owner instanceof TurretEntity turret && CinderSentries.rocket(turret)) {
                    RaidExplosives.configureSentryRocket(projectile);
                } else if (owner instanceof YardGunner gunner && gunner.isBomber()) {
                    RaidExplosives.markBomberExplosive(projectile, gunner);
                } else if (owner instanceof ServerPlayer shooter && isActive(shooter) && RaidExplosives.isExplosive(projectile)) {
                    // A rocket can outlive the server entity of its shooter.
                    data.putBoolean(SQUAD_EXPLOSIVE, true);
                }
            }
        }
        if (entity instanceof Mob mob && RaidWildlife.isWildlife(mob)) RaidWildlife.configure(mob);
    }

    void containPracticeBullet(EntityTickEvent.Pre event) {
        if (config != null) BaseRange.containBullet(event, config.base());
    }

    void tickWildlife(EntityTickEvent.Pre event) {
        var entity = event.getEntity();
        if (raid == null || raid.site == null || entity.level() != arena || raid.destination == RaidDestination.CINDER) return;
        if (entity instanceof PolarBear bear && RaidWildlife.isWildlife(bear)) {
            RaidWildlife.tickBear(arena, bear);
        } else if (entity instanceof EntityKineticBullet bullet && !bullet.getPersistentData().getBoolean(WILDLIFE_WATER_HIT)) {
            var start = bullet.position();
            var end = start.add(bullet.getDeltaMovement());
            int water = raid.destination == RaidDestination.SNOW ? SnowLayout.LAKE_HEIGHT : RaidTerrain.WATER;
            if (Math.min(start.y, end.y) > water + 1 || Math.max(start.y, end.y) < water - 8
                    || !arena.hasChunksAt(BlockPos.containing(start), BlockPos.containing(end))) return;
            var impact = arena.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.WATER, bullet));
            if (impact.getType() != HitResult.Type.MISS && arena.getFluidState(impact.getBlockPos()).is(FluidTags.WATER)) {
                bullet.getPersistentData().putBoolean(WILDLIFE_WATER_HIT, true);
                RaidWildlife.waterImpact(arena, impact.getLocation());
            }
        }
    }

    private void expire(Member member) {
        dropRecoveryBag(member.logoutPosition, member.logoutYaw, member.name,
                member.waiting.stream().map(Carried::stack).toList());
        member.waiting = List.of();
        member.status = Status.DEAD;
        cancelCountdown();
        notifyRaid(Component.translatable("message.craftov.teammate_timed_out"));
    }

    private void eliminate(ServerPlayer player, Member member, Vec3 position) {
        float yaw = player.getYRot();
        stopRescuing(player, "unavailable");
        boolean wasDowned = member.status == Status.DOWNED;
        var loot = new ArrayList<ItemStack>();
        if (wasDowned) {
            clearRescue(player, member.revive, "unavailable");
            clearDownedPose(player);
            loot.add(member.downedCursor);
            member.downedCursor = ItemStack.EMPTY;
            member.revive = null;
            member.downedPosition = null;
        }
        for (var item : takeInventory(player)) loot.add(item.stack);
        dropRecoveryBag(position, yaw, member.name, loot);
        member.status = Status.DEAD;
        member.deathPosition = player.serverLevel() == arena && ArenaWorld.inside(raid.destination, player.position())
                ? player.position() : position;
        // A player whose death was canceled needs positive health to spectate.
        if (player.getHealth() <= 0) player.setHealth(1);
        player.setRemainingFireTicks(0);
        cancelCountdown();
        spectate(player);
        notifyRaid(Component.translatable("message.craftov.teammate_out", member.name));
        if (wasDowned) updateMapPlayers();
    }

    private void dropRecoveryBag(Vec3 point, float yaw, String playerName, List<ItemStack> loot) {
        if (SearchableCrates.spawnLootBag(arena, point, yaw, Component.translatable("menu.craftov.recovery_loot", playerName),
                loot)) return;
        for (ItemStack stack : loot) {
            if (!stack.isEmpty()) arena.addFreshEntity(raidDrop(point, stack));
        }
    }

    private ItemEntity raidDrop(Vec3 point, ItemStack stack) {
        var item = new ItemEntity(arena, point.x, point.y + 0.25, point.z, stack);
        item.setNoPickUpDelay();
        item.setUnlimitedLifetime();
        return item;
    }

    private void spectate(ServerPlayer player) {
        raid.spectators.add(player.getUUID());
        clearTrainingAttributes(player);
        if (player.serverLevel() == arena && ArenaWorld.inside(raid.destination, player.position())) {
            player.setGameMode(GameType.SPECTATOR);
            raid.map.sendTo(player);
        } else {
            move(player, arena, Vec3.atBottomCenterOf(raid.site.spawn()), GameType.SPECTATOR);
        }
    }

    private void requestExtract(ServerPlayer player) {
        if (raid.extractTicks > 0) return;
        var exits = findExtractionExits();
        if (exits.isEmpty()) {
            if (raid.members.values().stream().anyMatch(member -> member.status == Status.DOWNED)) {
                reviveNotice(player, "extract");
            } else {
                player.sendSystemMessage(Component.translatable("message.craftov.extraction_not_ready"));
            }
            return;
        }
        raid.extractTicks = EXTRACT_TICKS;
        updateExtractionLamps(Set.copyOf(exits.values()));
        for (var exit : raid.litExits) {
            arena.playSound(null, exit.lever(), SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1, 1);
        }
    }

    private Map<ServerPlayer, ArenaWorld.Exit> findExtractionExits() {
        var exits = new LinkedHashMap<ServerPlayer, ArenaWorld.Exit>();
        for (var entry : raid.members.entrySet()) {
            if (entry.getValue().status == Status.DEAD) continue;
            if (entry.getValue().status != Status.ALIVE) return Map.of();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || player.serverLevel() != arena) return Map.of();
            for (var exit : raid.site.exits()) {
                if (exit.zone().contains(player.position())) {
                    exits.put(player, exit);
                    break;
                }
            }
            if (!exits.containsKey(player)) return Map.of();
        }
        return exits;
    }

    private void tickExtraction() {
        if (raid.extractTicks == 0) return;
        var exits = findExtractionExits();
        if (exits.isEmpty()) {
            cancelCountdown();
            return;
        }
        updateExtractionLamps(Set.copyOf(exits.values()));
        if (--raid.extractTicks == 0) {
            for (var exit : raid.litExits) {
                arena.playSound(null, exit.lever(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1, 1.25f);
            }
            finish(exits);
        } else if (raid.extractTicks % 20 == 0) {
            for (var exit : raid.litExits) {
                arena.playSound(null, exit.lever(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.BLOCKS, 0.8f, 1.3f);
            }
        }
    }

    private void updateExtractionLamps(Set<ArenaWorld.Exit> exits) {
        for (var exit : raid.litExits) {
            if (!exits.contains(exit)) ArenaWorld.lamp(arena, exit, false);
        }
        for (var exit : exits) {
            if (!raid.litExits.contains(exit)) ArenaWorld.lamp(arena, exit, true);
        }
        raid.litExits = exits;
    }

    private void cancelCountdown() {
        updateExtractionLamps(Set.of());
        raid.extractTicks = 0;
    }

    boolean isActive(ServerPlayer player) {
        if (raid == null || player.serverLevel() != arena) return false;
        Member member = raid.members.get(player.getUUID());
        return member != null && member.status == Status.ALIVE;
    }

    GunnerFireSlots<Mob> fireSlots(ServerPlayer target) {
        if (!isActive(target) || raid.snow == null && raid.squad.size() < 2) return null;
        return raid.fireSlots.computeIfAbsent(target.getUUID(), unused -> new GunnerFireSlots<>(raid.snow != null,
                GunnerFireSlots.focusLimit(raid.squad.size())));
    }

    GunnerFireSlots<Mob> sentryFireSlots(ServerPlayer target) {
        if (!isActive(target)) return null;
        // Single-player keeps the existing shared protection; multiplayer gives sentries their own slots.
        if (raid.squad.size() < 2) return fireSlots(target);
        return raid.sentryFireSlots.computeIfAbsent(target.getUUID(),
                unused -> new GunnerFireSlots<>(raid.snow != null,
                        GunnerFireSlots.focusLimit(raid.squad.size())));
    }

    RaidStaffing difficulty() {
        return raid == null || raid.squad.isEmpty() ? RaidStaffing.SOLO : RaidStaffing.forSquad(raid.squad.size());
    }

    double npcHealthScale() {
        return difficulty().npcHealthScale;
    }

    double directFireScale() {
        return difficulty().directFireScale;
    }

    private double raidBulletResistance() {
        return rules().bulletResistance(raid.destination) * difficulty().playerBulletResistanceScale;
    }

    int snowStairPhase() {
        if (raid == null || raid.snow == null) return -1;
        long now = arena.getGameTime();
        if (raid.snowStairLast == Long.MIN_VALUE || now - raid.snowStairLast > 100) raid.snowStairStart = now;
        raid.snowStairLast = now;
        return (int) ((now - raid.snowStairStart) % 70);
    }

    boolean snowStairTarget(LivingEntity target) {
        return raid != null && raid.snow != null && raid.snow.stairTarget(target.position());
    }

    boolean snowFireballTarget(LivingEntity target) {
        return raid != null && raid.snow != null && target instanceof ServerPlayer player && isActive(player)
                && raid.snow.fireballTarget(target.position()) && !protectedFromExplosive(target.position());
    }

    boolean lavaFishing(FishingHook hook) {
        return hook.getPlayerOwner() instanceof ServerPlayer player && isActive(player) && raid.operations != null
                && raid.operations.lavaFishing(hook.blockPosition());
    }

    List<ItemStack> fishingDrops(FishingHook hook, float luck) {
        if (!(hook.getPlayerOwner() instanceof ServerPlayer player) || !isActive(player) || raid.operations == null
                || !ArenaWorld.inside(raid.destination, hook.position())) return null;
        var drops = new ArrayList<ItemStack>();
        if (raid.destination != RaidDestination.CINDER || Craftov.lavaFishing(hook)) {
            drops.add(fishingLoot.catchItem(raid.destination, player.getRandom(), luck));
            raid.operations.addFishingDocument(player, hook.blockPosition(), drops);
        }
        return drops;
    }

    void fished(ItemFishedEvent event) {
        var hook = event.getHookEntity();
        if (event.getDrops().isEmpty() || !(event.getEntity() instanceof ServerPlayer player) || !isActive(player)
                || raid.operations == null || !ArenaWorld.inside(raid.destination, hook.position())) return;
        raid.operations.fishingCatch(player, hook.blockPosition(), event.getDrops());
    }

    void unstuck(ServerPlayer player) {
        if (player.isAlive() && !player.isSpectator() && atBase(player)) {
            var spawn = Vec3.atBottomCenterOf(config.base().spawn());
            player.teleportTo(base, spawn.x, spawn.y, spawn.z, player.getYRot(), player.getXRot());
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            return;
        }
        if (!isActive(player) || raid.site == null || !player.isAlive() || player.isSpectator()
                || !ArenaWorld.inside(raid.destination, player.position())) {
            player.displayClientMessage(Component.translatable("message.craftov.unstuck_unavailable"), true);
            return;
        }
        RaidUnstuck.teleport(player, pos -> ArenaWorld.inside(raid.destination, Vec3.atBottomCenterOf(pos))
                && (raid.snow == null || !raid.site.layout().snow().peak(pos.getX(), pos.getZ())));
    }

    boolean isDowned(ServerPlayer player) {
        Member member = raid == null ? null : raid.members.get(player.getUUID());
        return member != null && member.status == Status.DOWNED;
    }

    boolean atBase(ServerPlayer player) {
        if (config == null || player.serverLevel() != base) return false;
        return BaseStorage.insideGallery(config.base(), team.storageGalleryColumns, player.position())
                || insideBaseWalls(player.blockPosition());
    }

    private boolean insideBaseWalls(BlockPos pos) {
        return BaseLayout.interior(config.base()).isInside(pos);
    }

    private boolean insideBaseDisplayArea(BlockPos pos) {
        return insideBaseWalls(pos) || team.storageGalleryColumns > 0
                && BaseStorage.galleryBounds(config.base(), team.storageGalleryColumns).isInside(pos);
    }

    private void placeEnderChest() {
        if (!config.base().structure().equals(Craftov.id("base"))) return;
        var origin = config.base().origin();
        BlockPos available = null;
        // Start in the corner and work west along the warehouse's north wall.
        for (int x = 9; x >= 4; x--) {
            var pos = origin.offset(x, 1, 8);
            if (base.getBlockState(pos).is(Blocks.ENDER_CHEST)) return;
            if (available == null && base.isEmptyBlock(pos) && base.isEmptyBlock(pos.above())
                    && base.getBlockState(pos.below()).isFaceSturdy(base, pos.below(), Direction.UP)) {
                available = pos;
            }
        }
        if (available != null) {
            base.setBlockAndUpdate(available, Blocks.ENDER_CHEST.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        } else {
            Craftov.LOG.warn("Could not find space for the base ender chest near {}", origin.offset(9, 1, 8));
        }
    }

    private void placeRepairAnvil() {
        BlockPos preferred = config.base().origin().offset(12, 1, 4);
        BlockPos saved = team.repairAnvil;
        if (saved != null && canPlaceRepairAnvil(saved)) {
            base.setBlockAndUpdate(saved, Blocks.ANVIL.defaultBlockState());
            return;
        }
        for (BlockPos pos : BlockPos.withinManhattan(preferred, 7, 0, 5)) {
            if (!canPlaceRepairAnvil(pos)) continue;
            team.repairAnvil = pos.immutable();
            base.setBlockAndUpdate(pos, Blocks.ANVIL.defaultBlockState());
            team.setDirty();
            return;
        }
        team.repairAnvil = null;
        Craftov.LOG.warn("Could not find space for the base repair anvil near {}", preferred);
    }

    private boolean canPlaceRepairAnvil(BlockPos pos) {
        return insideBaseWalls(pos) && base.getBlockState(pos.below()).isFaceSturdy(base, pos.below(), Direction.UP)
                && (base.getBlockState(pos).is(BlockTags.ANVIL) || base.isEmptyBlock(pos) && base.isEmptyBlock(pos.above()));
    }

    boolean permanentAnvil(Level level, BlockPos pos) {
        return level == base && team != null && pos.equals(team.repairAnvil);
    }

    void repairEquipment(AnvilUpdateEvent event) {
        if (prices != null && event.getPlayer() instanceof ServerPlayer player && player.getServer() == server) {
            AnvilRepair.update(event, prices);
            if (atBase(player)) FishingEquipment.updateAnvil(event);
        }
    }

    void finishedAnvilWork(AnvilRepairEvent event) {
        if (team == null || !(event.getEntity() instanceof ServerPlayer player) || player.getServer() != server) return;
        if (AnvilRepair.isGunResult(event.getLeft(), event.getRight(), event.getOutput())) {
            if (advance(player, Operations.REPAIR_GUN, 1)) syncQuests(player);
        } else if (atBase(player) && FishingEquipment.isHeatUpgrade(event.getLeft(), event.getRight(), event.getOutput())) {
            if (advance(player, Operations.FISH_HEAT, 1)) syncQuests(player);
        }
    }

    boolean validMenu(ServerPlayer player, BlockPos pos) {
        return atBase(player) && !player.isSpectator() && pos.closerToCenterThan(player.position(), 8);
    }

    RaidConfig.Rules rules() {
        return config.rules();
    }

    TradePrices prices() {
        return prices;
    }

    void storageDiskPurchased() {
        if (team.boughtStorageDisks == Integer.MAX_VALUE) return;
        team.boughtStorageDisks++;
        refreshPrices();
    }

    void ornamentDrawn(ServerPlayer player) {
        if (advance(player, Operations.DRAW_ORNAMENT, 1)) syncQuests(player);
    }

    private void refreshPrices() {
        prices = TradePrices.from(rules(), team);
        server.getPlayerList().getPlayers().forEach(prices::sendTo);
    }

    TeamData team() {
        return team;
    }

    DeploymentView deploymentView(ServerPlayer viewer) {
        var squad = server.getPlayerList().getPlayers().stream()
                .map(player -> new DeploymentView.Member(player.getUUID(), player.getGameProfile().getName(), isReady(player)))
                .toList();
        return new DeploymentView(squad, MAX_SQUAD_SIZE, team.cinderUnlocked,
                Operations.complete(team, Operations.FINAL), snowCatalog != null, raid == null ? null : raid.destination,
                raid == null || raid.preparation == null ? -1 : raid.preparation.percent(),
                DeploymentView.tasks(team, manufacturing, viewer.getUUID()));
    }

    private boolean isReady(ServerPlayer player) {
        return ready.contains(player.getUUID()) && atBase(player) && !player.isSpectator();
    }

    Component setDeploymentReady(ServerPlayer player, boolean value) {
        if (raid != null) return DeploymentView.text("state_changed");
        if (value) ready.add(player.getUUID());
        else ready.remove(player.getUUID());
        return null;
    }

    Component observe(ServerPlayer player) {
        if (raid == null || raid.site == null) return DeploymentView.text("state_changed");
        player.closeContainer();
        spectate(player);
        return null;
    }

    Component launch(RaidDestination destination) {
        if (raid != null) return DeploymentView.text("state_changed");
        var unavailable = unavailable(destination);
        if (unavailable != null) return unavailable;
        var squad = List.copyOf(server.getPlayerList().getPlayers());
        if (squad.isEmpty() || squad.size() > MAX_SQUAD_SIZE) {
            return DeploymentView.text("squad_size", MAX_SQUAD_SIZE);
        }
        var unready = unreadyPlayerNames(squad);
        if (!unready.isEmpty()) return DeploymentView.text("unready", String.join(", ", unready));

        var preparation = basePreparations.remove(destination);
        preparedAtBase.remove(destination);
        failedPreviews.remove(destination);
        if (preparation == null) preparation = newPreparation(destination);
        var next = new Raid(preparation.seed(), destination, squad.stream().map(ServerPlayer::getUUID).toList());
        arena = server.getLevel(destination.dimension);
        next.preparation = preparation;
        raid = next;
        team.arenaDirty = true;
        team.setDirty();
        base.getDataStorage().save();
        squad.forEach(player -> player.sendSystemMessage(Component.translatable("deployment.craftov.preparing_stay",
                destination.title())));
        return null;
    }

    private Component unavailable(RaidDestination destination) {
        return DeploymentView.unavailable(destination, team.cinderUnlocked,
                Operations.complete(team, Operations.FINAL), snowCatalog != null);
    }

    private ArenaPreparation newPreparation(RaidDestination destination) {
        return new ArenaPreparation(server.getLevel(destination.dimension), config.district(destination),
                destination, base.getRandom().nextLong());
    }

    private void tickBasePreparation() {
        if (server.getPlayerList().getPlayers().stream().noneMatch(player -> !player.isSpectator() && atBase(player))) return;
        var destinations = RaidDestination.values();
        for (int i = 0; i < destinations.length; i++) {
            var destination = destinations[nextBasePreparation];
            nextBasePreparation = (nextBasePreparation + 1) % destinations.length;
            if (preparedAtBase.contains(destination) || failedPreviews.contains(destination)
                    || unavailable(destination) != null) continue;

            var preparation = basePreparations.computeIfAbsent(destination, this::newPreparation);
            try {
                var layout = preparation.stepAtBase();
                if (layout != null && preparation.prepareStructures(snowCatalog, rules(), ArenaPreparation.BASE_NANOS)) {
                    preparedAtBase.add(destination);
                    Craftov.LOG.info("Prepared {} at base for seed {}", destination, preparation.seed());
                }
            } catch (RuntimeException failure) {
                preparation.close();
                basePreparations.remove(destination);
                failedPreviews.add(destination);
                Craftov.LOG.warn("Could not prepare {} at base for seed {}", destination, preparation.seed(), failure);
            }
            return;
        }
    }

    private void tickRoadCoverage() {
        var players = arena.players().stream().filter(this::isActive)
                .map(ServerPlayer::chunkPosition).distinct().toList();
        try {
            if (!raid.roadCoverage.stepDuringRaid(players)) return;
        } catch (RuntimeException failure) {
            Craftov.LOG.warn("Could not finish deferred road lighting for {} seed {}", raid.destination, raid.seed, failure);
        }
        raid.roadCoverage.close();
        raid.roadCoverage = null;
    }

    private List<String> unreadyPlayerNames(List<ServerPlayer> squad) {
        return squad.stream().filter(player -> !isReady(player))
                .map(player -> player.getGameProfile().getName()).toList();
    }

    private boolean checkPreparingSquad(List<ServerPlayer> squad) {
        var unready = unreadyPlayerNames(squad);
        if (unready.isEmpty() && squad.size() == raid.squad.size()
                && squad.stream().allMatch(player -> raid.squad.contains(player.getUUID()))) return true;

        cancelPreparation(raid.preparedSite == null);
        var notice = unready.isEmpty()
                ? Component.translatable("deployment.craftov.roster_changed")
                : Component.translatable("deployment.craftov.preparation_unready", String.join(", ", unready));
        squad.forEach(player -> player.sendSystemMessage(notice));
        return false;
    }

    private void tickPreparation() {
        var next = raid;
        var squad = List.copyOf(server.getPlayerList().getPlayers());
        if (!checkPreparingSquad(squad)) return;

        try {
            if (next.preparedSite == null) {
                var layout = next.preparation.step();
                if (layout == null) {
                    int progress = next.preparation.percent();
                    if (progress >= next.progressNotice + 20) {
                        next.progressNotice = progress;
                        squad.forEach(player -> player.sendSystemMessage(Component.translatable("deployment.craftov.progress",
                                next.destination.title(), progress)));
                    }
                    return;
                }
                if (!next.preparation.prepareStructures(snowCatalog, rules(), ArenaPreparation.PAINT_NANOS)) return;
                next.assemblyStarted = System.nanoTime();
                next.preparedSite = assembleRaid(next, layout, squad.size());
                next.assemblyFinished = System.nanoTime();
                next.roadCoverage = next.preparation.roadCoverage();
            }
            if (!next.roadCoverage.finishAroundSpawn(next.preparedSite.spawn())) return;
        } catch (RuntimeException failure) {
            Craftov.LOG.error("Could not assemble {} for seed {}", next.destination, next.seed, failure);
            cancelPreparation(false);
            squad.forEach(player -> player.sendSystemMessage(Component.translatable("deployment.craftov.failure")));
            return;
        }

        squad = List.copyOf(server.getPlayerList().getPlayers());
        if (!checkPreparingSquad(squad)) return;

        next.preparation.close();
        next.preparation = null;
        next.site = next.preparedSite;
        next.preparedSite = null;
        ready.clear();
        for (int index = 0; index < squad.size(); index++) {
            var player = squad.get(index);
            var point = Vec3.atBottomCenterOf(next.site.spawns().get(index));
            next.members.put(player.getUUID(), new Member(player.getGameProfile().getName(), point));
            team.inFlight.add(player.getUUID());
        }
        team.setDirty();
        base.getDataStorage().save();
        RaidDaylight.advanceToMorning(base);
        for (int index = 0; index < squad.size(); index++) {
            var player = squad.get(index);
            player.closeContainer();
            enterRaid(player, Vec3.atBottomCenterOf(next.site.spawns().get(index)));
            clearRaidEffects(player);
            player.setHealth(player.getMaxHealth());
            var food = player.getFoodData();
            food.setFoodLevel(FoodConstants.MAX_FOOD);
            food.setSaturation(FoodConstants.START_SATURATION);
            food.setExhaustion(0);
        }
        Craftov.LOG.info("Craftov {} raid {} started with {} participants and {} enemy positions",
                next.destination, next.seed, squad.size(), next.site.encounters().size());
        Craftov.LOG.info("Craftov {} deployment took {} ms ({} ms preparation, {} ms assembly, {} ms spawn lighting and transfer)",
                next.destination, (System.nanoTime() - next.deploymentStarted) / 1_000_000,
                (next.assemblyStarted - next.deploymentStarted) / 1_000_000,
                (next.assemblyFinished - next.assemblyStarted) / 1_000_000,
                (System.nanoTime() - next.assemblyFinished) / 1_000_000);
    }

    private ArenaWorld.Site assembleRaid(Raid next, RaidLayout.Layout layout, int squadSize) {
        ArenaWorld.Site site;
        var pendingObjectives = Operations.pendingSharedObjectives(team);
        if (next.destination == RaidDestination.YARD && !Operations.complete(team, Operations.WEST)) {
            next.serviceBridge = new ServiceBridge(arena, layout);
        }
        var supplies = new ManufacturingLoot(manufacturing, team, next.destination, layout, next.seed,
                pendingObjectives);
        if (next.destination == RaidDestination.SNOW) {
            next.snow = next.preparation.snow();
            site = next.snow.assemble(arena, layout, squadSize,
                    !Operations.complete(team, Operations.METRO_REPAIR), supplies.archiveRecipes(), pendingObjectives);
        } else {
            List<RaidConfig.Stack> starterKit = List.of();
            if (next.destination == RaidDestination.YARD) {
                starterKit = Operations.complete(team, Operations.OPEN) ? rules().repeatStarter() : rules().starter();
            }
            site = ArenaWorld.placeSites(arena, config, next.destination, layout, next.seed, squadSize,
                    ArenaWorld.ArmoryPrize.forTeam(team), starterKit, supplies, pendingObjectives);
        }
        var district = config.district(next.destination);
        next.operations = new FieldOperations(arena, site, district, pendingObjectives, next.destination,
                next.seed, next.serviceBridge, next.snow);
        RaidPots.place(arena, next.destination, site, next.seed, rules().npcValueLoot(), next.operations);
        next.map = RaidMap.create(layout, site.exits(), next.destination, district)
                .withObjectives(next.operations.markers()).withObjectives(supplies.markers());
        if (next.snow != null) {
            var pos = next.snow.traderPosition();
            var point = new RaidLayout.Point(pos.getX(), pos.getZ());
            next.map = next.map.withObjectives(List.of(new RaidMap.Site(RaidMap.Kind.FIELD_TRADER,
                    RaidLayout.Rect.between(point, point), point, "")));
        }
        next.wildlife = new RaidWildlife(next.destination, layout, next.seed);
        if (next.serviceBridge != null) next.map = next.map.withServiceBridge(layout.terrain(), next.serviceBridge);
        for (var encounter : site.encounters()) {
            boolean roadSquad = next.destination == RaidDestination.CINDER
                    && encounter.duty() == RaidEncounters.Duty.REGULAR && encounter.garrison() == null
                    && RaidPatrols.roadGroup(encounter.group());
            if (encounter.ambush() != null || encounter.duty() == RaidEncounters.Duty.MERCENARY
                    || encounter.duty().snow() || roadSquad) {
                next.pendingSquads.computeIfAbsent(encounter.group(), unused -> new ArrayList<>()).add(encounter);
            } else {
                next.pendingEncounters.add(encounter);
            }
        }
        if (next.snow != null) {
            layout.snow().iceTrack.spawnBoats(arena, boat -> addArenaPlacement(arena, boat));
            next.snow.sentries(arena);
            next.snow.furnishDisplays(arena);
        }
        if (next.destination == RaidDestination.YARD && team.cinderUnlocked) {
            RaidSentries.placeArmory(arena, district, layout.high());
        }
        if (next.destination == RaidDestination.CINDER) {
            for (var bridge : CinderBridge.in(layout)) RaidSentries.placeBridge(arena, layout, bridge);
            CinderSentries.place(arena, district, layout, next.seed);
            next.blazes = new CinderBlazes(arena, layout, next.seed);
        }
        return site;
    }

    private void cancelPreparation(boolean reusable) {
        if (reusable) basePreparations.put(raid.destination, raid.preparation);
        else raid.preparation.close();
        if (raid.roadCoverage != null) raid.roadCoverage.close();
        raid = null;
        team.arenaDirty = false;
        team.setDirty();
        ArenaWorld.discardEntities(arena);
        arena = null;
    }

    private void activateEncounters() {
        if (raid.pendingEncounters.isEmpty() && raid.pendingSquads.isEmpty()) return;
        var active = arena.players().stream().filter(this::isActive).toList();
        if (active.isEmpty()) return;
        var squads = raid.pendingSquads.values().iterator();
        while (squads.hasNext()) {
            var squad = squads.next();
            var anchor = Vec3.atBottomCenterOf(squad.getFirst().pos());
            int group = squad.getFirst().group();
            boolean called = raid.snowReinforcements.containsKey(group)
                    || raid.snowContact != null && squad.getFirst().duty().laboratory();
            boolean ambush = squad.getFirst().ambush() != null;
            if (ambush && !ambushSpawnAllowed(squad, active)) continue;
            if ((!called && active.stream().noneMatch(player -> player.distanceToSqr(anchor) < 112 * 112))
                    || squad.stream().anyMatch(encounter -> !arena.isPositionEntityTicking(encounter.pos()))) continue;
            if (activateSquad(squad)) squads.remove();
        }
        var pending = raid.pendingEncounters.iterator();
        while (pending.hasNext()) {
            var encounter = pending.next();
            var position = Vec3.atBottomCenterOf(encounter.pos());
            if (encounter.ambush() != null && !RaidAmbushes.spawnAllowed(encounter.pos(),
                    active.stream().map(ServerPlayer::position).toList())) continue;
            if (active.stream().noneMatch(player -> player.distanceToSqr(position) < 112 * 112)
                    || !arena.isPositionEntityTicking(encounter.pos())) continue;
            var gunner = encounter.create(arena);
            if (arena.addFreshEntity(gunner)) {
                if (raid.wardenRetreat) gunner.orderRetreat();
                raid.enemies.put(gunner.getUUID(), encounter);
                pending.remove();
            }
        }
    }

    private boolean activateSquad(List<RaidEncounters.Encounter> encounters) {
        var squad = new YardGunner.GunnerSquad();
        var spawned = new ArrayList<YardGunner>();
        for (var encounter : encounters) {
            var gunner = encounter.create(arena);
            if (!arena.addFreshEntity(gunner)) {
                spawned.forEach(Entity::discard);
                return false;
            }
            spawned.add(gunner);
        }
        for (int i = 0; i < spawned.size(); i++) {
            var gunner = spawned.get(i);
            var encounter = encounters.get(i);
            attachSquadMember(squad, gunner, encounter);
            if (encounter.duty() == RaidEncounters.Duty.SNOW_STAIR) gunner.faceSnowStairs(raid.snow.stairDefense().facing());
            raid.enemies.put(gunner.getUUID(), encounter);
            if (raid.snowContact != null && encounter.duty().laboratory()) applySnowAlert(gunner, encounter);
            if (raid.snowSecondPhase && encounter.duty() == RaidEncounters.Duty.SNOW_COMMANDER) gunner.orderRetreat();
        }
        raid.gunnerSquads.put(encounters.getFirst().group(), squad);
        return true;
    }

    private static void attachSquadMember(YardGunner.GunnerSquad squad, YardGunner gunner,
                                          RaidEncounters.Encounter encounter) {
        squad.attach(gunner, encounter.ambush() == null && encounter.garrison() == null
                && !encounter.duty().laboratory() && encounter.duty() != RaidEncounters.Duty.SNOW_STAIR);
    }

    private static boolean ambushSpawnAllowed(List<RaidEncounters.Encounter> squad, List<ServerPlayer> active) {
        var players = active.stream().map(ServerPlayer::position).toList();
        return squad.stream().allMatch(encounter -> RaidAmbushes.spawnAllowed(encounter.pos(), players));
    }

    private void tickAmbushes(List<ServerPlayer> active) {
        var groups = new LinkedHashMap<Integer, List<YardGunner>>();
        var encounters = new LinkedHashMap<Integer, RaidEncounters.Encounter>();
        for (var entry : raid.enemies.entrySet()) {
            var encounter = entry.getValue();
            if (encounter.ambush() == null || raid.triggeredAmbushes.contains(encounter.group())) continue;
            if (!(arena.getEntity(entry.getKey()) instanceof YardGunner gunner) || !gunner.isAlive()) continue;
            groups.computeIfAbsent(encounter.group(), unused -> new ArrayList<>()).add(gunner);
            encounters.putIfAbsent(encounter.group(), encounter);
        }
        if (groups.isEmpty()) return;
        for (var entry : groups.entrySet()) {
            int group = entry.getKey();
            var encounter = encounters.get(group);
            var ambush = encounter.ambush();
            boolean trigger = active.stream().anyMatch(player ->
                    !RaidAmbushes.inSafeZone(player.blockPosition(), encounter.deployment(), raid.site.exits())
                            && RaidAmbushes.trigger(ambush.triggerArea(), ambush.floor(), player.position()));
            if (!trigger) trigger = entry.getValue().stream().anyMatch(YardGunner::engaged);
            if (!trigger) {
                var area = ambush.triggerArea();
                trigger = raid.enemies.entrySet().stream().anyMatch(other -> {
                    var candidate = other.getValue();
                    if (candidate.ambush() != null || candidate.group() == group
                            || !area.contains(candidate.pos().getX(), candidate.pos().getZ())) return false;
                    return arena.getEntity(other.getKey()) instanceof YardGunner gunner
                            && gunner.isAlive() && gunner.engaged();
                });
            }
            if (!trigger) continue;
            raid.triggeredAmbushes.add(group);
            for (var gunner : entry.getValue()) {
                var member = raid.enemies.get(gunner.getUUID());
                if (member != null && member.ambush() != null && !member.ambush().sortie().isEmpty()) {
                    gunner.snowMoveTo(member.ambush().sortie(), true);
                }
            }
        }
    }

    private void activateTrader() {
        if (raid.traderSpawned) return;
        if (raid.snow != null) {
            var pos = raid.snow.traderPosition();
            if (arena.isPositionEntityTicking(pos)) {
                raid.traderSpawned = arena.addFreshEntity(FieldTrader.snow(arena, pos, team, raid.seed, raid.squad.size()));
            }
            return;
        }
        var camp = raid.site.layout().traderCamp();
        if (camp != null && arena.isPositionEntityTicking(camp.traderPosition())) {
            raid.traderSpawned = arena.addFreshEntity(FieldTrader.create(arena, camp, manufacturing, team, raid.seed));
        }
    }

    void snowSampleTaken(BlockPos pos) {
        if (raid != null && raid.snow != null) snowContact(Vec3.atCenterOf(pos));
    }

    private void snowContact(Vec3 point) {
        if (!raid.snow.laboratory(point)) return;
        boolean first = raid.snowContact == null;
        if (first) {
            raid.snowContact = point;
            raid.snowAlarmAt = arena.getGameTime() + SnowDefense.REINFORCEMENT_CALL_TICKS;
            raid.snow.laboratoryAlarm(arena, false);
            notifySnowAlarm("message.craftov.snow_alert");
            for (var entry : raid.enemies.entrySet()) {
                if (entry.getValue().duty().laboratory() && arena.getEntity(entry.getKey()) instanceof YardGunner guard) {
                    applySnowAlert(guard, entry.getValue());
                }
            }
        }
        if (first || arena.getGameTime() >= raid.snowLastResponse + 60) {
            raid.snowLastResponse = arena.getGameTime();
            respondToSnowContact(point, first);
        }
    }

    private record SnowGuard(YardGunner gunner, RaidEncounters.Encounter encounter) {}

    private void respondToSnowContact(Vec3 point, boolean first) {
        var nearby = new ArrayList<SnowGuard>();
        for (var entry : raid.enemies.entrySet()) {
            var encounter = entry.getValue();
            if (!encounter.duty().laboratory() || encounter.group() == SnowDefense.COMMAND) continue;
            if (!(arena.getEntity(entry.getKey()) instanceof YardGunner guard) || !guard.isAlive()
                    || Math.abs(guard.getY() - point.y) > 4 || guard.distanceToSqr(point) > 28 * 28) continue;
            nearby.add(new SnowGuard(guard, encounter));
        }
        if (nearby.isEmpty()) return;
        nearby.sort(Comparator.comparingDouble(guard -> guard.gunner.distanceToSqr(point)));
        int contactGroup = nearby.getFirst().encounter.group();
        if (!raid.snowResponded.add(contactGroup)) return;
        nearby.stream().filter(member -> member.encounter.group() == contactGroup && member.gunner.canScoutGunfire())
                .findFirst().ifPresent(member -> member.gunner.hearGarrisonShot(point, true));
        if (!first && nearby.stream().noneMatch(member -> member.encounter.duty() == RaidEncounters.Duty.SNOW_LAB_LEADER)) return;
        int neighbor = nearby.stream().mapToInt(member -> member.encounter.group()).filter(group -> group != contactGroup)
                .findFirst().orElse(contactGroup);
        int slot = 0;
        for (var member : nearby) {
            if (neighbor == contactGroup || member.encounter.group() != neighbor || slot >= 2) continue;
            var destination = raid.snow.laboratoryWatchPost(arena, member.encounter, slot++);
            raid.snowRallyPosts.put(member.gunner.getUUID(), List.of(destination));
            member.gunner.snowMoveTo(List.of(destination), false);
        }
    }

    private void notifySnowAlarm(String message) {
        for (var player : arena.players()) {
            if (isActive(player) && raid.snow.laboratory(player.position())) {
                player.displayClientMessage(Component.translatable(message), true);
            }
        }
    }

    private void applySnowAlert(YardGunner guard, RaidEncounters.Encounter encounter) {
        boolean near = encounter.pos().distSqr(BlockPos.containing(raid.snowContact)) <= 16 * 16
                && Math.abs(encounter.pos().getY() - raid.snowContact.y) <= 4;
        guard.snowAlert(raid.snowContact, near);
    }

    private void tickSnow() {
        if (raid.snowContact != null && !raid.snowAlarmSent && !raid.snow.alarmCut()
                && arena.getGameTime() >= raid.snowAlarmAt) {
            raid.snowAlarmSent = true;
            raid.snow.laboratoryAlarm(arena, true);
            notifySnowAlarm("message.craftov.snow_alarm_sent");
            raid.snowReinforcements.put(SnowDefense.WEST_RESERVE, raid.snowAlarmAt + SnowDefense.FIRST_REINFORCEMENT_TICKS);
            raid.snowReinforcements.put(SnowDefense.EAST_RESERVE, raid.snowAlarmAt + SnowDefense.SECOND_REINFORCEMENT_TICKS);
        }
        if (raid.snowAlarmSent && arena.getGameTime() % 10 == 0) sendSnowReinforcements();
        if (raid.snowSecondPhase) return;
        for (var entry : raid.enemies.entrySet()) {
            if (entry.getValue().duty() == RaidEncounters.Duty.SNOW_COMMANDER
                    && arena.getEntity(entry.getKey()) instanceof YardGunner boss && boss.isAlive()
                    && (raid.snowEscortLost || boss.getHealth() <= boss.getMaxHealth() * 0.65F)) {
                raid.snowSecondPhase = true;
                raid.snow.phaseTwo(arena);
                boss.orderRetreat();
                int slot = 0;
                for (var escort : raid.enemies.entrySet()) {
                    if (escort.getValue().group() == SnowDefense.COMMAND && !escort.getKey().equals(entry.getKey())
                            && arena.getEntity(escort.getKey()) instanceof YardGunner guard && guard.isAlive()) {
                        var destination = raid.snow.escortPost(arena, escort.getValue().pos(), slot++);
                        raid.snowRallyPosts.put(escort.getKey(), List.of(destination));
                        guard.snowMoveTo(List.of(destination), false);
                    }
                }
                return;
            }
        }
    }

    private void sendSnowReinforcements() {
        var orders = raid.snowReinforcements.entrySet().iterator();
        while (orders.hasNext()) {
            var order = orders.next();
            if (arena.getGameTime() < order.getValue() || raid.pendingSquads.containsKey(order.getKey())) continue;
            int slot = 0;
            boolean unloaded = false;
            for (var entry : raid.enemies.entrySet()) {
                if (entry.getValue().group() != order.getKey()) continue;
                if (!(arena.getEntity(entry.getKey()) instanceof YardGunner guard)) {
                    unloaded = true;
                    continue;
                }
                if (!guard.isAlive()) continue;
                int position = slot++;
                var destination = raid.snowRallyPosts.computeIfAbsent(entry.getKey(),
                        unused -> raid.snow.reinforcementRoute(order.getKey(), position));
                guard.snowMoveTo(destination, true);
            }
            if (!unloaded) orders.remove();
        }
    }

    private void finish(Map<ServerPlayer, ArenaWorld.Exit> exits) {
        Raid completed = raid;
        boolean success = !exits.isEmpty();
        cancelCountdown();
        var carriedOnCursor = new LinkedHashMap<UUID, ItemStack>();
        var extracted = List.copyOf(exits.keySet());
        var newRecipes = new ArrayList<Manufacturing.Recipe>();
        Map<String, Integer> objectives = Map.of();
        if (success) {
            var recoveries = new ArrayList<FieldOperations.Recovery>();
            var settlementItems = new ArrayList<ItemStack>();
            for (var entry : exits.entrySet()) {
                ServerPlayer player = entry.getKey();
                boolean east = completed.destination == RaidDestination.SNOW
                        ? entry.getValue().equals(completed.site.exits().getLast())
                        : entry.getValue().lever().getX() >= completed.destination.edge / 2;
                var recovered = new ArrayList<ItemStack>();
                ItemStack cursor = player.containerMenu.getCarried();
                if (!cursor.isEmpty()) {
                    carriedOnCursor.put(player.getUUID(), cursor);
                    recovered.add(cursor);
                    settlementItems.add(cursor);
                    player.containerMenu.setCarried(ItemStack.EMPTY);
                }
                player.closeContainer();
                var inventory = player.getInventory();
                for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                    ItemStack stack = inventory.getItem(slot);
                    if (stack.isEmpty()) continue;
                    recovered.add(stack);
                    if (slot < inventory.items.size() || slot == Inventory.SLOT_OFFHAND) settlementItems.add(stack);
                }
                recovered.addAll(Ornaments.equipped(player));
                var safe = new SafeInventory(player);
                for (int slot = 0; slot < safe.getContainerSize(); slot++) {
                    var stack = safe.getItem(slot);
                    if (completed.operations.recoveredDesertEagle(stack)) recovered.add(stack);
                }
                recoveries.add(new FieldOperations.Recovery(player.getUUID(), east, recovered));
                inventory.setChanged();
            }
            objectives = completed.operations.extract(recoveries);
            for (ItemStack stack : settlementItems) {
                var recipe = manufacturing.bookRecipe(stack);
                if (recipe != null && registerRecipe(recipe)) {
                    stack.shrink(1);
                    newRecipes.add(recipe);
                }
            }
            if (completed.destination == RaidDestination.YARD) {
                if (completed.operations.pending(Operations.GUNSMITH)
                        && takeRecovered(settlementItems, Manufacturing.gunsmithTable())) {
                    objectives.put(Operations.GUNSMITH, 1);
                } else if (completed.operations.pending("cinder_key")
                        && takeRecovered(settlementItems, new ItemStack(Craftov.CINDER_KEY.get()))) {
                    objectives.put("cinder_key", 1);
                }
            }
        }

        for (UUID id : completed.members.keySet()) {
            if (server.getPlayerList().getPlayer(id) == null) team.clearOnLogin.add(id);
        }
        team.inFlight.clear();
        team.setDirty();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID id = player.getUUID();
            if (completed.members.containsKey(id) || completed.spectators.contains(id)) {
                returnToBase(player);
                ItemStack cursor = carriedOnCursor.get(id);
                if (cursor != null && !cursor.isEmpty()) player.getInventory().placeItemBackInInventory(cursor);
                player.sendSystemMessage(Component.translatable(success
                        ? "message.craftov.extracted_storage" : "message.craftov.squad_lost"));
            }
        }

        if (success) {
            if (completed.destination == RaidDestination.SNOW && !team.snowExtracted) {
                team.snowExtracted = true;
                extracted.forEach(player -> player.sendSystemMessage(Component.translatable("quest.craftov.snow_supply_unlocked")));
            }
            if (completed.experience > 0) {
                team.creditRaidExperience(completed.experience);
                for (var player : extracted) {
                    player.sendSystemMessage(Component.translatable("ornament.craftov.settlement",
                            completed.experience, team.raidExperience));
                }
            }
            ServerPlayer recipient = extracted.getFirst();
            boolean trainingReady = Operations.ready(team, Operations.order(Operations.FIRST_PERSONAL), null);
            for (Operations.Order order : Operations.orders()) {
                if (order.personal()) continue;
                for (Operations.Objective objective : order.objectives()) {
                    int amount = objectives.getOrDefault(objective.id(), 0);
                    if (amount > 0) advance(recipient, objective.id(), amount);
                }
            }
            if (completed.destination == RaidDestination.SNOW && Operations.complete(team, Operations.METRO_REPAIR)) {
                for (var player : extracted) {
                    if (team.objective(player.getUUID(), RaidRewards.SNOW_CLAIM) > 0) continue;
                    team.objective(player.getUUID(), RaidRewards.SNOW_CLAIM, 1);
                    player.getInventory().placeItemBackInInventory(new ItemStack(Craftov.SNOW_REQUISITION.get()));
                }
            }
            if (trainingReady) extracted.forEach(player -> advance(player, "personal_extract", 1));
            if (newRecipes.isEmpty()) syncQuests(recipient);
            else notifyRecipes(recipient, newRecipes);
        }
        fieldCrafts.clear();
        if (completed.roadCoverage != null) completed.roadCoverage.close();
        raid = null;
        ArenaWorld.discardEntities(arena);
        arena = null;
        team.arenaDirty = false;
        team.setDirty();
        server.getPlayerList().saveAll();
        base.getDataStorage().save();
        Craftov.LOG.info("Craftov raid {} ended: {}", completed.seed, success ? "extracted" : "squad lost");
    }

    private static boolean takeRecovered(List<ItemStack> items, ItemStack target) {
        for (ItemStack stack : items) {
            if (!stack.is(target.getItem())) continue;
            stack.shrink(1);
            return true;
        }
        return false;
    }

    void syncDatapacks(OnDatapackSyncEvent event) {
        if (team == null || event.getPlayer() != null || event.getPlayerList().getServer() != server) return;
        QuestBook.install(manufacturing, team);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) QuestBook.sync(team, player, false);
    }

    void submitObjective(ServerPlayer player, String id, int choice) {
        if (team == null || player.isSpectator()) return;
        var objective = Operations.objective(id);
        if (objective == null || (!objective.submits() && !id.equals("stock_choice"))) return;
        if (!atBase(player)) {
            player.sendSystemMessage(Component.translatable("quest.craftov.submit_at_base"));
            return;
        }
        var order = Operations.orderFor(id);
        UUID uuid = player.getUUID();
        if (!Operations.ready(team, order, uuid)) return;
        int remaining = objective.target() - Operations.progress(team, order, objective, uuid);
        if (remaining <= 0) return;
        if (id.equals("stock_choice")) {
            if (choice < 1 || choice > 2) return;
            if (team.objective(null, "spare_stock") < 1 || team.objective(null, "spare_grip") < 1) {
                player.sendSystemMessage(Component.translatable("quest.craftov.submit_parts_first"));
                return;
            }
            var sight = ResourceLocation.fromNamespaceAndPath("tacz", choice == 1 ? "sight_rmr_dot" : "sight_sro_dot");
            ItemStack reward = new RaidConfig.Stack(RaidConfig.Kind.ATTACHMENT, sight, 1).create();
            if (advance(player, id, 1)) {
                player.getInventory().placeItemBackInInventory(reward);
                syncQuests(player);
            }
            return;
        }
        if (choice != 0) return;
        var inventory = player.getInventory();
        Predicate<ItemStack> matches = id.equals("manifest")
                ? stack -> stack.is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(rules().cargo()))
                : objective.cost();
        var submission = QuestSubmission.take(inventory, warehouseStorage(), new PlayerActor(player), remaining,
                matches, stack -> !(stack.getItem() instanceof StorageDisk) || StorageDisk.emptyForSubmission(base, stack));
        if (submission.count() == 0) {
            player.sendSystemMessage(Component.translatable(submission.blocked()
                    ? "quest.craftov.empty_storage_disk" : "quest.craftov.no_material"));
            return;
        }
        inventory.setChanged();
        player.containerMenu.broadcastChanges();
        if (advance(player, id, submission.count())) syncQuests(player);
    }

    private boolean advance(ServerPlayer player, String id, int amount) {
        var objective = Operations.objective(id);
        var order = Operations.orderFor(id);
        UUID uuid = player.getUUID();
        if (!Operations.ready(team, order, uuid)) return false;
        int previous = Operations.progress(team, order, objective, uuid);
        if (previous >= objective.target()) return false;
        team.objective(order.personal() ? uuid : null, id, Math.min(objective.target(), previous + amount));
        if (Operations.complete(team, order, uuid)) {
            if (order.personal()) {
                updateTrainingCapacities(player);
                if (atBase(player) && !player.isSpectator()) applyTrainingAttributes(player, 0);
            }
            if (order.funds() > 0) team.credit(order.funds());
            if (order.id().equals(Operations.OPEN)) {
                registerRecipe(manufacturing.recipe(Manufacturing.STARTER));
                manufacturing.giveStarterMaterials(player);
            }
            if (order.id().equals(Operations.GUNSMITH)) {
                team.gunsmithInstalled = true;
                team.setDirty();
                server.getPlayerList().broadcastSystemMessage(Component.translatable("craftov.craft.gunsmith_unlocked"), false);
            }
            for (RaidConfig.Stack stack : order.supplies()) {
                for (int remaining = stack.count(); remaining > 0;) {
                    ItemStack supply = stack.create();
                    int quantity = Math.min(remaining, supply.getMaxStackSize());
                    supply.setCount(quantity);
                    player.getInventory().placeItemBackInInventory(supply);
                    remaining -= quantity;
                }
            }
            if (order.id().equals(Operations.FINAL)) {
                server.getPlayerList().getPlayers().forEach(member -> member.sendSystemMessage(
                        Component.translatable("deployment.craftov.snow_unlocked", RaidDestination.SNOW.title())));
            }
            if (order.id().equals(Operations.CINDER_DISPATCH)) {
                player.getInventory().placeItemBackInInventory(new ItemStack(Craftov.CINDER_REQUISITION.get()));
            }
            if (order.id().equals(Operations.SNOW_SUPPLY)) {
                var recipe = manufacturing.recipe(RaidRewards.BYPASS_RECIPE);
                if (recipe != null && registerRecipe(recipe)) notifyRecipes(player, List.of(recipe));
            }
            if (order.id().equals(Operations.DANCE_WITH_FIRE)) unlockFireballRecipe(player);
            if (order.id().equals(Operations.CINDER)) {
                team.cinderUnlocked = true;
                server.getPlayerList().getPlayers().forEach(member -> member.sendSystemMessage(
                        Component.translatable("deployment.craftov.cinder_unlocked", RaidDestination.CINDER.title())));
            }
        }
        return true;
    }

    private void reconcileRecipeObjectives(ServerPlayer player) {
        // Books remain discoverable and usable at their manufacturing milestones.
        var registered = new LinkedHashMap<String, Integer>();
        for (var recipe : manufacturing.recipes()) {
            String id = recipe.objective();
            if (id != null && Operations.orderFor(id).side() && team.learnedRecipes.contains(recipe.id())) {
                registered.merge(id, 1, Integer::sum);
            }
        }
        boolean changed;
        do {
            changed = false;
            for (var registration : registered.entrySet()) {
                String id = registration.getKey();
                int outstanding = registration.getValue() - team.objective(null, id);
                if (outstanding > 0) changed |= advance(player, id, outstanding);
            }
        } while (changed);
    }

    private void syncQuests(ServerPlayer recipient) {
        reconcileRecipeObjectives(recipient);
        var players = server.getPlayerList().getPlayers();
        boolean definitionsChanged = QuestBook.refreshRecipeQuests(manufacturing, team);
        if (definitionsChanged) QuestSyncer.syncToAll(server, players);
        for (ServerPlayer player : players) QuestBook.sync(team, player, true, definitionsChanged);
    }

    private static List<Carried> takeInventory(ServerPlayer player) {
        player.closeContainer();
        var inventory = player.getInventory();
        var result = new ArrayList<Carried>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty()) result.add(new Carried(slot, stack.copy(), false));
        }
        inventory.clearContent();
        inventory.setChanged();
        var ornaments = Ornaments.equipment(player);
        if (ornaments != null) {
            for (int slot = 0; slot < ornaments.getSlots(); slot++) {
                ItemStack stack = ornaments.getStackInSlot(slot);
                if (stack.isEmpty()) continue;
                result.add(new Carried(slot, stack.copy(), true));
                ornaments.setStackInSlot(slot, ItemStack.EMPTY);
            }
        }
        return result;
    }

    private void returnToBase(ServerPlayer player) {
        applyTrainingAttributes(player, 0);
        clearRaidEffects(player);
        player.getFoodData().setExhaustion(0);
        move(player, base, Vec3.atBottomCenterOf(config.base().spawn()), GameType.SURVIVAL);
        player.resetLastActionTime();
    }

    private void enterRaid(ServerPlayer player, Vec3 position) {
        move(player, arena, position, GameType.ADVENTURE);
        if (isActive(player)) {
            noteCombat(player);
            applyTrainingAttributes(player, raidBulletResistance());
        }
    }

    private void applyTrainingAttributes(ServerPlayer player, double baseBulletResistance) {
        UUID id = player.getUUID();
        double speedBonus = 0.05 * Operations.trainingLevel(team, id, "mobility");
        int healthBonus = switch (Operations.trainingLevel(team, id, "fitness")) {
            case 1 -> 4;
            case 2 -> 10;
            default -> 0;
        };
        int spreadLevel = Operations.trainingLevel(team, id, "spread");
        int defenseLevel = Operations.trainingLevel(team, id, "defense");
        double bulletResistance = Operations.bulletResistanceAfterTraining(baseBulletResistance, defenseLevel);
        setTrainingAttributes(player, speedBonus, healthBonus, spreadLevel, bulletResistance);
    }

    private void clearTrainingAttributes(ServerPlayer player) {
        setTrainingAttributes(player, 0, 0, 0, 0);
    }

    private void setTrainingAttributes(ServerPlayer player, double speedBonus, int healthBonus, int spreadLevel,
                                       double bulletResistance) {
        setTrainingModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), TRAINING_MOBILITY,
                speedBonus, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        setTrainingModifier(player.getAttribute(Attributes.MAX_HEALTH), TRAINING_FITNESS,
                healthBonus, AttributeModifier.Operation.ADD_VALUE);
        setTrainingModifier(player.getAttribute(ModAttributes.BULLET_RESISTANCE), RAID_BULLET_RESISTANCE,
                bulletResistance, AttributeModifier.Operation.ADD_VALUE);
        OrnamentGuns.setSpreadTraining(player, spreadLevel);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    private void updateTrainingCapacities(ServerPlayer player) {
        SafeInventory.updateTraining(player, Operations.trainingLevel(team, player.getUUID(), Operations.SAFE_TRAINING));
        int bonusGrams = Operations.carryTrainingBonusGrams(team, player.getUUID());
        setTrainingModifier(player.getAttribute(WeightContent.CARRY_CAPACITY_BONUS), TRAINING_CARRY,
                bonusGrams, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void setTrainingModifier(AttributeInstance attribute, ResourceLocation id, double amount,
                                            AttributeModifier.Operation operation) {
        if (amount > 0) {
            attribute.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
        } else {
            attribute.removeModifier(id);
        }
    }

    private static void clearRaidEffects(ServerPlayer player) {
        for (var effect : List.copyOf(player.getActiveEffects())) {
            if (!effect.getEffect().is(WeightContent.LOAD_BOOST.getKey())) player.removeEffect(effect.getEffect());
        }
        player.setRemainingFireTicks(0);
    }

    private void move(ServerPlayer player, ServerLevel level, Vec3 pos, GameType mode) {
        boolean leavingArena = RaidDestination.isArena(player.serverLevel().dimension()) && level != arena;
        player.setCamera(player);
        player.setGameMode(mode);
        player.teleportTo(level, pos.x, pos.y, pos.z, player.getYRot(), 0);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        if (level == arena) {
            raid.map.sendTo(player);
        } else if (leavingArena) {
            RaidMap.EMPTY.sendTo(player);
        }
    }

    private void notifyRaid(Component notice) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (raid.members.containsKey(player.getUUID()) || raid.spectators.contains(player.getUUID())) {
                player.sendSystemMessage(notice);
            }
        }
    }
}
