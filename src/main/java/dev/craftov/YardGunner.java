package dev.craftov;

import com.tacz.guns.api.GunProperties;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.config.common.AmmoConfig;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.resource.pojo.data.gun.GunFireModeAdjustData;
import com.tacz.guns.resource.pojo.data.gun.InaccuracyType;
import com.tacz.guns.util.time.GunTime;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class YardGunner extends PathfinderMob implements InventoryCarrier, NpcSuppressionShot {
    private static final EntityDataAccessor<Integer> FACTION =
            SynchedEntityData.defineId(YardGunner.class, EntityDataSerializers.INT);
    private static final Faction[] FACTIONS = Faction.values();
    private static final List<EquipmentSlot> ARMOR_SLOTS = List.of(
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final List<Holder<Potion>> HEALING_POTIONS = List.of(Potions.HEALING, Potions.STRONG_HEALING,
            Potions.REGENERATION, Potions.LONG_REGENERATION, Potions.STRONG_REGENERATION);
    private static final String INVENTORY_TAG = "CraftovInventory";
    private static final String FIRING_STYLE_TAG = "CraftovFiringStyle";
    private static final String LEGACY_EMPTY_POTION_BOTTLES = "craftov_empty_potion_bottles";
    private static final int BOMBER_WEAPON_SLOT = 0;
    private static final RaidConfig.Stack INCENDIARY_MAGAZINE = new RaidConfig.Stack(RaidConfig.Kind.ATTACHMENT,
            ResourceLocation.fromNamespaceAndPath("tacz", "ammo_mod_i"), 1);
    private static final int INCENDIARY_EQUIP_PERCENT = 15;
    private static final int INCENDIARY_DROP_PERCENT = 30;
    static final int MAX_HEARING = 66;
    private static final int CONTACT_MEMORY = 180;
    private static final int GUNFIRE_RETURN_TICKS = 60;
    private static final int GUNFIRE_SCOUT_MARGIN = 12;
    private static final int RADIO_RANGE = 22;
    private static final int CHASE_MARGIN = 18;
    private static final int RIVAL_CHASE_MARGIN = 5;
    private static final int RIVAL_SIGHT = 18;
    private static final int RIVAL_ENGAGEMENT_RANGE = 31;
    private static final int CONTACT_SOUND_RANGE = 12;
    private static final String BOMBER_AGGRESSOR = "craftov_bomber_aggressor";
    private static final String MERCENARY_AGGRESSOR = "craftov_mercenary_aggressor";
    private static final String BEAR_AGGRESSOR = "craftov_bear_aggressor";
    private static final String BELL_RUNG = "craftov_bell_rung";
    private static final EntityDataAccessor<Integer> SNOW_SKIN =
            SynchedEntityData.defineId(YardGunner.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BRIDGE_BANDS =
            SynchedEntityData.defineId(YardGunner.class, EntityDataSerializers.BOOLEAN);
    private static final String WARDEN_RETREAT = "craftov_warden_retreat";
    private static final int[][] COVER_OFFSETS = {
        {3, 0}, {-3, 0}, {0, 3}, {0, -3}, {5, 3}, {-5, 3}, {3, -5}, {-3, -5},
    };

    enum Attitude { ALLIED, HOSTILE, NEUTRAL }

    enum Faction {
        SCAVENGERS(ChatFormatting.AQUA), FREIGHT_CREW(ChatFormatting.GOLD), SECURITY(ChatFormatting.RED),
        BOMBERS(ChatFormatting.LIGHT_PURPLE), RAIDERS(ChatFormatting.GRAY);

        final ChatFormatting color;

        Faction(ChatFormatting color) {
            this.color = color;
        }

        Attitude attitudeTo(Faction other) {
            if (other == null || this == other) return Attitude.ALLIED;
            if (this != RAIDERS && other != RAIDERS) return Attitude.HOSTILE;
            var counterpart = this == RAIDERS ? other : this;
            return switch (counterpart) {
                case SECURITY -> Attitude.ALLIED;
                case SCAVENGERS -> Attitude.HOSTILE;
                default -> Attitude.NEUTRAL;
            };
        }
    }

    private record Tactics(int sight, int acquisitionRange, int hearing, int leash, int preferredRange, int fireRange,
                           int warmup, int burst, int shotInterval, int reload, float spread, int patrolPause,
                           double reactionSpeed) {
        static Tactics from(RaidConfig.Threat threat, RaidConfig.WeaponStyle style) {
            Tactics standard = switch (threat) {
                case LOOKOUT -> new Tactics(42, 36, 36, 28, 15, 26, 16, 2, 13, 37, 6, 28, 0.85);
                case PATROL -> new Tactics(56, 46, 49, 42, 23, 42, 12, 3, 6, 35, 4, 16, 1.0);
                case WARDEN -> new Tactics(64, 54, 56, 46, 29, 54, 10, 3, 6, 37, 3, 22, 1.1);
                case MARKSMAN -> new Tactics(78, 72, MAX_HEARING, 46, 42, 72, 16, 2, 13, 49, 2, 36, 1.0);
            };
            return switch (style) {
                case STANDARD -> standard;
                case SMG -> standard.withWeapon(14, 30, 12, 3, 5, 34, 5);
                case SEMI_RIFLE -> standard.withWeapon(standard.preferredRange + 5, standard.fireRange,
                        15, 2, 14, 35, 3);
                case BURST_RIFLE -> standard.withWeapon(standard.preferredRange, standard.fireRange,
                        13, 3, 5, 42, 4);
                case SUPPORT -> standard.withWeapon(28, 46, 23, 5, 4, 64, 6);
                case SHOTGUN -> standard.withWeapon(9, 14, 16, 1, 12, 50, 5);
                case BOLT_ACTION -> standard.withWeapon(standard.preferredRange, standard.fireRange,
                        24, 1, 22, 60, 2);
                case CROSSBOW -> standard.withWeapon(standard.acquisitionRange * 2 / 3, standard.sight, 12, 1, 10, 0, 0);
                case ROCKET -> new Tactics(55, 46, 49, 48, 22, 34, 26, 1, 65, 68, 1.5F, 28,
                        standard.reactionSpeed);
            };
        }

        private Tactics snowDefense(RaidEncounters.Duty duty) {
            int ready = duty == RaidEncounters.Duty.SNOW_STAIR ? 6 : Math.max(6, warmup - 5);
            return new Tactics(sight, acquisitionRange, hearing, leash, preferredRange, fireRange,
                    ready, burst, shotInterval, reload, spread, patrolPause, 1.3);
        }

        private Tactics withWeapon(int preferredRange, int fireRange, int warmup, int burst,
                                   int shotInterval, int reload, float spread) {
            return new Tactics(sight, acquisitionRange, hearing, leash, preferredRange, fireRange, warmup, burst,
                    shotInterval, reload, spread, patrolPause, reactionSpeed);
        }
    }

    private final GunnerReaction<LivingEntity> reaction = new GunnerReaction<>();
    private final GunnerContactSounds<Player> contactSounds = new GunnerContactSounds<>();
    private final GunnerThreat threat = new GunnerThreat();
    private final GunnerPosture posture = new GunnerPosture();
    private final SimpleContainer inventory = new SimpleContainer(8);
    private GunnerFire automaticFire;
    private GunnerFire.Style firingStyle;
    private final WarningShots<LivingEntity> warningShots = new WarningShots<>();
    private boolean firingSuppressionShot;
    private float firingSpreadOffset;
    private Tactics tactics;
    private RaidConfig.Threat threatType;
    private RaidConfig.Weapon weapon;
    private BlockPos post;
    private BlockPos deployment;
    private List<BlockPos> waypoints;
    private int waypointIndex;
    private int nextPatrol;
    private int group;
    private int minX;
    private int maxX;
    private int reloadUntil;
    private Vec3 lastContact;
    private boolean rivalContact;
    private int lastCombatContactAt;
    private int contactUntil;
    private GunnerHearing.Contact noiseContact;
    private GarrisonAlert garrisonAlert;
    private int gunfireReturnUntil;
    private int nextRadio;
    private int nextNoise;
    private int nextRivalScan;
    private RaidEncounters.Duty duty;
    private BlockPos objective;
    private RaidLayout.Rect movementArea;
    private RaidEncounters.Garrison garrison;
    private CinderBridgeGarrison.Post fortressPost;
    private GunnerSquad gunnerSquad;
    private boolean squadPatrol;
    private boolean snowAlerted;
    private List<BlockPos> snowOrders = List.of();
    private int snowOrderIndex;
    private boolean snowReserveOrder;
    private int snowOrderUntil;
    private int nextSnowFireball;
    private BridgeWatchGoal bridgeWatch;
    private int bridgeFlankAlertUntil;
    private int nextNearMiss;
    private int nextUrgentRadio;
    private int nextThreatMove;
    private BlockPos coverSpot;
    private BlockPos peekSpot;
    private int nextPeek;
    private int crossfireCacheTick = -1;
    private LivingEntity crossfireCacheTarget;
    private List<Vec3> crossfireCacheAllies = List.of();
    private int nearbyAllies;
    private int nearbyProne;

    private record GarrisonAlert(Vec3 point, boolean scout, int expiresAt) {}

    YardGunner(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return pose == Pose.SWIMMING ? GunnerPosture.dimensions(true) : super.getDefaultDimensions(pose);
    }

    boolean isProne() {
        return getPose() == Pose.SWIMMING;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        var sound = state.getSoundType(level(), pos, this);
        playSound(sound.getStepSound(), sound.getVolume() * 0.22F, sound.getPitch());
    }

    @Override
    protected void playCombinationStepSounds(BlockState primary, BlockState secondary, BlockPos primaryPos,
                                             BlockPos secondaryPos) {
        playStepSound(primaryPos, primary);
        playMuffledStepSound(secondary, secondaryPos);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SNOW_SKIN, -1);
        builder.define(FACTION, -1);
        builder.define(BRIDGE_BANDS, false);
    }

    @Override
    public SimpleContainer getInventory() {
        return inventory;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put(INVENTORY_TAG, ContainerHelper.saveAllItems(new CompoundTag(), inventory.getItems(), registryAccess()));
        if (firingStyle != null) tag.putBoolean(FIRING_STYLE_TAG, firingStyle == GunnerFire.Style.SWEEP);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(FIRING_STYLE_TAG, Tag.TAG_BYTE)) {
            firingStyle = tag.getBoolean(FIRING_STYLE_TAG) ? GunnerFire.Style.SWEEP : GunnerFire.Style.BURSTS;
        }
        inventory.clearContent();
        if (tag.contains(INVENTORY_TAG, Tag.TAG_COMPOUND)) {
            ContainerHelper.loadAllItems(tag.getCompound(INVENTORY_TAG), inventory.getItems(), registryAccess());
        } else {
            var data = getPersistentData();
            inventory.addItem(new ItemStack(Items.GLASS_BOTTLE, data.getInt(LEGACY_EMPTY_POTION_BOTTLES)));
            data.remove(LEGACY_EMPTY_POTION_BOTTLES);
            if (getOffhandItem().is(Items.GLASS_BOTTLE)) stowOffhand();
        }
        if (isHealingPotion(getOffhandItem())) stowOffhand();
    }

    Faction faction() {
        int faction = entityData.get(FACTION);
        return faction < 0 ? null : FACTIONS[faction];
    }

    void equip(RaidEncounters.Encounter encounter, boolean fresh) {
        var profile = encounter.profile();
        duty = encounter.duty();
        entityData.set(SNOW_SKIN, duty.snowSkin());
        entityData.set(BRIDGE_BANDS, isBridgeSentry());
        objective = encounter.objective();
        movementArea = encounter.movementArea();
        garrison = encounter.garrison();
        fortressPost = encounter.fortressPost();
        if (!fresh && isBomber()) restoreBomberWeapons(profile);
        weapon = fresh ? profile.chooseWeapon(getRandom()) : profile.weaponFor(getMainHandItem());
        threatType = profile.type();
        tactics = Tactics.from(threatType, weapon == null ? RaidConfig.WeaponStyle.STANDARD : weapon.style());
        threat.clear();
        posture.sync(false);
        coverSpot = null;
        peekSpot = null;
        if (isProne()) setPose(Pose.STANDING);
        if (duty == RaidEncounters.Duty.SNOW_STAIR || duty.laboratory()) tactics = tactics.snowDefense(duty);
        if (!isBridgeSentry() && weapon instanceof RaidConfig.Gun gun && gun.automatic()) {
            if (automaticFire == null) automaticFire = new GunnerFire(duty.snow());
            if (firingStyle == null) firingStyle = GunnerFire.Style.choose(getRandom().nextInt(100));
        } else {
            automaticFire = null;
            if (isBridgeSentry()) firingStyle = null;
        }
        post = isMercenary() ? encounter.route().getFirst() : encounter.pos();
        deployment = encounter.deployment();
        waypoints = encounter.route();
        if (canRetreat() && getPersistentData().getBoolean(WARDEN_RETREAT)) {
            waypoints = List.of(objective);
        }
        Faction faction = encounter.faction();
        entityData.set(FACTION, faction.ordinal());
        group = encounter.group();
        waypointIndex = getRandom().nextInt(waypoints.size());
        nextPatrol = tickCount + 12 + getRandom().nextInt(tactics.patrolPause);
        nextRivalScan = tickCount + 44 + getRandom().nextInt(84);
        minX = encounter.minX();
        maxX = encounter.maxX();
        // Raid drops collect worn armor along with the gunner's carried loot.
        for (EquipmentSlot slot : ARMOR_SLOTS) setDropChance(slot, 0);
        if (!fresh) {
            if (weapon instanceof RaidConfig.Gun gun) {
                gun.applyFireMode(getMainHandItem());
                IGunOperator.fromLivingEntity(this).draw(this::getMainHandItem);
            }
            return;
        }
        String nameKey = duty == RaidEncounters.Duty.REGULAR
                ? "entity.craftov.gunner." + profile.name().toLowerCase(Locale.ROOT).replace(' ', '_')
                : "entity.craftov." + duty.name().toLowerCase(Locale.ROOT);
        setCustomName(Component.translatableWithFallback(nameKey, profile.name()).withStyle(faction.color));
        setCanPickUpLoot(false);
        int health = Craftov.scaledNpcHealth(profile.health());
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(tactics.sight);
        setHealth(health);
        var gun = weapon instanceof RaidConfig.Gun firearm ? firearm : null;
        boolean cinder = RaidDestination.CINDER.dimension.equals(level().dimension());
        // Reserve the magazine slot before rolling multi-attachment loadouts.
        boolean reserveIncendiarySlot = cinder && gun != null && gun.secondaryAttachments() != null;
        var held = reserveIncendiarySlot ? gun.createWeapon(registryAccess(), getRandom(), rollIncendiaryMagazine())
                : weapon.createWeapon(registryAccess(), getRandom());
        setItemInHand(InteractionHand.MAIN_HAND, held);
        if (weapon instanceof RaidConfig.Crossbow && duty != RaidEncounters.Duty.SNOW_FIREBALL) {
            var tier = CrossbowLoadout.at(level().dimension(), encounter.pos().getX());
            var arrow = tier == null ? new ItemStack(Items.ARROW) : tier.equip(getMainHandItem(), registryAccess(), getRandom());
            inventory.addItem(arrow.copyWithCount(RaidConfig.crossbowArrowBudget(getRandom())));
        }
        setDropChance(EquipmentSlot.MAINHAND, 0);
        if (isBomber()) {
            inventory.setItem(BOMBER_WEAPON_SLOT, new ItemStack(Items.CROSSBOW));
        }
        if (getRandom().nextInt(100) < healingPotionChance(profile.type())) {
            var potion = HEALING_POTIONS.get(getRandom().nextInt(HEALING_POTIONS.size()));
            var stack = PotionContents.createItemStack(Items.POTION, potion);
            stack.setCount(Math.min(rollHealingPotionCount(), stack.getMaxStackSize()));
            inventory.addItem(stack);
        }
        setDropChance(EquipmentSlot.OFFHAND, 0);
        equipArmor(profile.armor(), profile.health());
        if (gun != null) {
            if (cinder && !reserveIncendiarySlot) {
                var incendiary = rollIncendiaryMagazine();
                if (!incendiary.isEmpty() && held.getItem() instanceof IGun gunItem) {
                    gunItem.installAttachment(registryAccess(), held, incendiary);
                }
            }
            IGunOperator.fromLivingEntity(this).draw(this::getMainHandItem);
        }
    }

    private ItemStack rollIncendiaryMagazine() {
        return getRandom().nextInt(100) < INCENDIARY_EQUIP_PERCENT ? INCENDIARY_MAGAZINE.create() : ItemStack.EMPTY;
    }

    private void equipArmor(int armor, int health) {
        boolean iron = armor == 2;
        boolean snowHeavy = duty.snow() && iron && health >= 36;
        switch (duty) {
            case BRIDGE_GUARD, FURNACE_WARDEN, WARDEN_ESCORT ->
                    setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET));
            case BOMBER -> setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
            default -> {
                if (armor > 0 && (snowHeavy || getRandom().nextInt(100) < 50)) {
                    setItemSlot(EquipmentSlot.HEAD, new ItemStack(iron ? Items.IRON_HELMET : Items.LEATHER_HELMET));
                }
            }
        }
        if (armor == 0) return;
        setItemSlot(EquipmentSlot.CHEST, new ItemStack(iron ? Items.IRON_CHESTPLATE : Items.LEATHER_CHESTPLATE));
        if (snowHeavy || getRandom().nextInt(100) < 30) {
            setItemSlot(EquipmentSlot.LEGS, new ItemStack(iron ? Items.IRON_LEGGINGS : Items.LEATHER_LEGGINGS));
        }
        if (getRandom().nextInt(100) < 30) {
            setItemSlot(EquipmentSlot.FEET, new ItemStack(iron ? Items.IRON_BOOTS : Items.LEATHER_BOOTS));
        }
    }

    private int healingPotionChance(RaidConfig.Threat threat) {
        return switch (duty) {
            case FURNACE_WARDEN -> 40;
            case SNOW_COMMANDER -> 0;
            case SNOW_BREACHER, SNOW_OBSERVER, SNOW_LAB_CLOSE, SNOW_LAB_HEAVY, SNOW_LAB_SUPPORT, SNOW_LAB_LEADER -> 28;
            case MERCENARY -> 35;
            case BRIDGE_GUARD, WARDEN_ESCORT -> 30;
            case BOMBER -> 25;
            case REGULAR, BELL_SENTRY, BRIDGE_SENTRY, CINDER_AMBUSH, SNOW_PATROL, SNOW_AMBUSH, SNOW_FACILITY,
                    SNOW_INNER, SNOW_STAIR, SNOW_FIREBALL, SNOW_LAB, SNOW_LAB_GUARD -> switch (threat) {
                case LOOKOUT -> 10;
                case PATROL -> 15;
                case WARDEN, MARKSMAN -> 25;
            };
        };
    }

    private int rollHealingPotionCount() {
        int roll = getRandom().nextInt(100);
        if (roll < 60) return 1;
        if (roll < 85) return 2;
        if (roll < 95) return 3;
        return 4;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new BellGoal());
        goalSelector.addGoal(0, new RetreatGoal());
        goalSelector.addGoal(1, new SnowOrderGoal());
        goalSelector.addGoal(1, new HealGoal());
        goalSelector.addGoal(2, new CombatGoal());
        bridgeWatch = new BridgeWatchGoal();
        goalSelector.addGoal(3, bridgeWatch);
        goalSelector.addGoal(5, new SquadPatrolGoal());
        goalSelector.addGoal(5, new PatrolGoal());
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    int group() {
        return group;
    }

    static int shotHearingRange(int hearing, int soundReduction) {
        return Math.max(0, hearing - soundReduction);
    }

    boolean canHearShot(Vec3 point, int soundReduction, int stealth) {
        if (tactics == null || isNoAi()) return false;
        int hearing = (int) Math.round(heardRange(shotHearingRange(tactics.hearing, soundReduction), stealth));
        return hearing > 0 && distanceToSqr(point) <= hearing * hearing;
    }

    void hearShot(Vec3 point) {
        if (isBridgeSentry()) {
            if (bridgeSector(point)) return;
            bridgeFlankAlertUntil = tickCount + CONTACT_MEMORY;
        }
        if (tickCount < nextNoise) return;
        nextNoise = tickCount + 8;
        reaction.raiseAlert(40, tickCount);
        if (!hasVisibleContact()) remember(point, false);
    }

    RaidEncounters.Garrison garrison() {
        return garrison;
    }

    boolean engaged() {
        return getTarget() != null || trackingContact() || hasVisibleContact()
                || hurtTime > 0 || getLastHurtByMob() != null;
    }

    boolean scoutingGunfire() {
        return garrisonAlert != null && garrisonAlert.scout()
                && (tickCount < garrisonAlert.expiresAt() || returningFromGunfire());
    }

    private boolean returningFromGunfire() {
        return tickCount < gunfireReturnUntil && distanceToSqr(Vec3.atBottomCenterOf(post)) > 4;
    }

    boolean canScoutGunfire() {
        return duty != RaidEncounters.Duty.BELL_SENTRY && !canRetreat() && !trackingContact() && !hasVisibleContact();
    }

    void hearGarrisonShot(Vec3 point, boolean scout) {
        if (scout) {
            gunfireReturnUntil = tickCount + CONTACT_MEMORY + GUNFIRE_RETURN_TICKS;
        } else if (scoutingGunfire()) {
            gunfireReturnUntil = Math.min(gunfireReturnUntil, tickCount + GUNFIRE_RETURN_TICKS);
        }
        garrisonAlert = new GarrisonAlert(point, scout, tickCount + CONTACT_MEMORY);
        reaction.raiseAlert(40, tickCount);
    }

    private GarrisonAlert activeGarrisonAlert() {
        return garrisonAlert != null && tickCount < garrisonAlert.expiresAt() ? garrisonAlert : null;
    }

    boolean canHearPlayer(Vec3 point) {
        return tactics != null && !isNoAi() && outsideShelter(point, 19);
    }

    double noiseStrength(GunnerHearing.Sound sound, Vec3 origin, int stealth) {
        return GunnerHearing.strength(level(), origin, getEyePosition(),
                heardRange(sound.rangeFor(tactics.hearing), stealth));
    }

    private static double heardRange(double range, int stealth) {
        return stealth == 0 ? range : range * (1 - stealth / 100.0);
    }

    boolean acceptsNoise(UUID source, double strength) {
        return noiseContact == null || noiseContact.replaceableBy(source, strength, tickCount);
    }

    boolean isInvestigatingNoise(UUID source) {
        return noiseContact != null && noiseContact.active(tickCount)
                && noiseContact.investigate() && noiseContact.source().equals(source);
    }

    void hearPlayer(UUID source, Vec3 point, GunnerHearing.Sound sound, double strength, boolean investigate) {
        noiseContact = new GunnerHearing.Contact(source, point, investigate, strength, tickCount, tickCount + sound.memory);
        reaction.raiseAlert(sound.investigates(strength) ? sound.alert : Math.min(35, sound.alert), tickCount);
        if (isBridgeSentry() && !bridgeSector(point)) {
            bridgeFlankAlertUntil = Math.max(bridgeFlankAlertUntil, noiseContact.expiresAt());
        }
    }

    private GunnerHearing.Contact acousticContact() {
        return noiseContact != null && noiseContact.canFollow(tickCount, trackingContact(), lastCombatContactAt)
                ? noiseContact : null;
    }

    CinderBridgeGarrison.Post fortressPost() {
        return fortressPost;
    }

    void watchFortressDoor(int fromRoom) {
        var watch = fortressPost.watchToward(fromRoom);
        if (watch != null) receiveReport(Vec3.atBottomCenterOf(watch), false);
    }

    boolean isFriendlyTo(YardGunner other) {
        return attitudeTo(other) == Attitude.ALLIED;
    }

    private Attitude attitudeTo(YardGunner other) {
        var ownFaction = faction();
        return ownFaction == null ? Attitude.ALLIED : ownFaction.attitudeTo(other.faction());
    }

    boolean isBomber() {
        return duty == RaidEncounters.Duty.BOMBER;
    }

    private boolean isMercenary() {
        return duty == RaidEncounters.Duty.MERCENARY;
    }

    boolean isBridgeSentry() {
        return duty == RaidEncounters.Duty.BRIDGE_SENTRY;
    }

    private boolean bridgeSector(Vec3 point) {
        int towardBridge = Integer.signum(objective.getX() - post.getX());
        return (point.x - (objective.getX() + 0.5)) * towardBridge >= -0.5
                && Math.abs(point.z - (objective.getZ() + 0.5)) <= 4.5;
    }

    private boolean bridgePlayer(LivingEntity target) {
        return isBridgeSentry() && target instanceof Player && bridgeSector(target.position());
    }

    private boolean isRival(YardGunner other) {
        var attitude = attitudeTo(other);
        if (attitude == Attitude.ALLIED) return false;
        if (attitude == Attitude.NEUTRAL) {
            if (isMercenary()) return gunnerSquad != null && gunnerSquad.aggressors.contains(other.getUUID());
            return getPersistentData().hasUUID(MERCENARY_AGGRESSOR)
                    && getPersistentData().getUUID(MERCENARY_AGGRESSOR).equals(other.getUUID());
        }
        return !other.isBomber()
                || (getPersistentData().hasUUID(BOMBER_AGGRESSOR)
                    && getPersistentData().getUUID(BOMBER_AGGRESSOR).equals(other.getUUID()));
    }

    void respondToHit(LivingEntity attacker) {
        if (attacker == null) return;
        if (attacker instanceof PolarBear bear) {
            if (tactics == null || bear.getTarget() != this) return;
            getPersistentData().putUUID(BEAR_AGGRESSOR, bear.getUUID());
            raiseImmediateAlarm(bear.position(), true, true);
            return;
        }
        if (attacker instanceof YardGunner other) {
            var attitude = attitudeTo(other);
            if (attitude == Attitude.ALLIED) return;
            if (other.isBomber()) noteBomberHit(other.getUUID());
            if (attitude == Attitude.NEUTRAL) {
                if (gunnerSquad != null) gunnerSquad.aggressors.add(other.getUUID());
                else getPersistentData().putUUID(MERCENARY_AGGRESSOR, other.getUUID());
            }
        }
        if (tactics == null) return;
        boolean rival = attacker instanceof YardGunner;
        raiseImmediateAlarm(attacker.position(), rival, true);
        if (!isEligible(attacker)) return;
    }

    boolean hostileToShooter(net.minecraft.world.entity.Entity owner) {
        if (owner instanceof Player player) {
            return !player.isSpectator() && !player.isCreative()
                    && !(player instanceof ServerPlayer serverPlayer && Craftov.isDowned(serverPlayer));
        }
        return owner instanceof YardGunner other && other != this && !isFriendlyTo(other);
    }

    void gunnerNearMiss(Vec3 source, boolean rival, net.minecraft.world.entity.Entity owner) {
        if (tactics == null || !isAlive() || !hostileToShooter(owner) || tickCount < nextNearMiss) return;
        nextNearMiss = tickCount + 8;
        reaction.raiseAlert(85, tickCount);
        if (!hasVisibleContact()) remember(source, rival);
        threat.nearMiss(source, rival, tickCount);
        faceThreat(source);
        posture.requestStand();
        radio(source, rival, true);
    }

    private void raiseImmediateAlarm(Vec3 point, boolean rival, boolean hit) {
        reaction.raiseAlert(hit ? 100 : 80, tickCount);
        if (!hasVisibleContact()) remember(point, rival);
        threat.hit(point, rival, tickCount);
        faceThreat(point);
        posture.requestStand();
        radio(point, rival, true);
    }

    private void faceThreat(Vec3 point) {
        if (point != null) getLookControl().setLookAt(point.x, point.y + 1.2, point.z, 45, 45);
    }

    private void receiveUrgentReport(Vec3 point, boolean rival) {
        reaction.raiseAlert(80, tickCount);
        if (!hasVisibleContact()) remember(point, rival);
        threat.receivedAlarm(point, rival, tickCount);
        faceThreat(point);
    }

    private void receiveCasualtyReport(Vec3 point, boolean rival) {
        reaction.raiseAlert(100, tickCount);
        if (!hasVisibleContact()) remember(point, rival);
        threat.casualty(point, rival, tickCount);
        faceThreat(point);
        posture.requestStand();
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && tactics != null) alertAlliesOnDeath(source);
        super.die(source);
    }

    private void alertAlliesOnDeath(DamageSource source) {
        var killer = source == null ? null : source.getEntity();
        Vec3 point = killer == null ? position() : killer.position();
        boolean rival = killer instanceof YardGunner || killer instanceof PolarBear;
        for (YardGunner ally : level().getEntitiesOfClass(YardGunner.class, getBoundingBox().inflate(RADIO_RANGE),
                other -> other != this && other.isAlive() && other.tactics != null
                        && (other.group == group || garrison != null && garrison.equals(other.garrison))
                        && other.distanceToSqr(this) <= RADIO_RANGE * RADIO_RANGE)) {
            ally.receiveCasualtyReport(point, rival);
        }
    }

    void noteBomberHit(UUID bomber) {
        if (!isBomber()) {
            reaction.raiseAlert(80, tickCount);
            getPersistentData().putUUID(BOMBER_AGGRESSOR, bomber);
            if (gunnerSquad != null) gunnerSquad.aggressors.add(bomber);
        }
    }

    private void remember(Vec3 point, boolean rival) {
        lastContact = point;
        rivalContact = rival;
        lastCombatContactAt = tickCount;
        contactUntil = tickCount + (rival ? 100 : CONTACT_MEMORY);
    }

    private void receiveReport(Vec3 point, boolean rival) {
        reaction.raiseAlert(25, tickCount);
        if (garrison != null && !rival) {
            if (!scoutingGunfire() && !hasVisibleContact()) {
                garrisonAlert = new GarrisonAlert(point, false, tickCount + CONTACT_MEMORY);
            }
            return;
        }
        if (!hasVisibleContact()) remember(point, rival);
    }

    private void radio(Vec3 point, boolean rival) {
        radio(point, rival, false);
    }

    private void radio(Vec3 point, boolean rival, boolean urgent) {
        if (duty == RaidEncounters.Duty.BELL_SENTRY && !getPersistentData().getBoolean(BELL_RUNG)) return;
        if (urgent) {
            if (tickCount < nextUrgentRadio) return;
            nextUrgentRadio = tickCount + 10;
            nextRadio = tickCount + 65;
        } else {
            if (tickCount < nextRadio) return;
            nextRadio = tickCount + 65;
        }
        for (YardGunner ally : level().getEntitiesOfClass(YardGunner.class, getBoundingBox().inflate(RADIO_RANGE),
                ally -> ally != this && (ally.group == group || garrison != null && garrison.equals(ally.garrison))
                        && ally.tactics != null && ally.isAlive()
                        && ally.distanceToSqr(this) <= RADIO_RANGE * RADIO_RANGE)) {
            if (urgent) ally.receiveUrgentReport(point, rival);
            else ally.receiveReport(point, rival);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tactics == null) return;
        if (reloadUntil != 0 && tickCount >= reloadUntil && !isUsingItem()) refillMagazine();
        reaction.forgetExpiredSight(tickCount);
        contactSounds.forgetExpired(tickCount);
        LivingEntity previous = getTarget();
        LivingEntity candidate = reaction.subject(tickCount);
        if ((tickCount + getId()) % 5 == 0) candidate = seekTarget(candidate);
        else if (!canNotice(candidate)) candidate = null;

        if (automaticFire != null) {
            long now = level().getGameTime();
            warningShots.forgetExpired(now, contact -> WarningShots.contactEnded(contact, level()));
            if (candidate != null) warningShots.observe(candidate, now);
        }

        LivingEntity target = null;
        if (candidate != null) {
            Vec3 point = candidate.position();
            boolean rival = candidate instanceof YardGunner || candidate instanceof PolarBear;
            remember(point, rival);
            if (candidate instanceof Player player) {
                alertPlayer(player, contactSounds.observe(player, tickCount));
            }
            double reactionSpeed = bridgePlayer(candidate) ? 2 * tactics.reactionSpeed : tactics.reactionSpeed;
            if (snowAlerted) reaction.raiseAlert(65, tickCount);
            if (reaction.observe(candidate, point, tickCount, reactionSpeed)) {
                target = candidate;
                if (previous != target && !(candidate instanceof PolarBear)) radio(point, rival);
            }
        }
        if (previous != target) setTarget(target);
        updateGunnerPosture();
    }

    private boolean isHoldingPost() {
        var alert = activeGarrisonAlert();
        return alert != null && !alert.scout()
                || duty == RaidEncounters.Duty.SNOW_STAIR
                || snowAlerted && duty.laboratory() && garrison != null;
    }

    private void updateGunnerPosture() {
        boolean current = isProne();
        posture.sync(current);
        boolean periodic = (tickCount + getId()) % 5 == 0;
        if (!periodic && !posture.standRequested()) return;
        LivingEntity target = getTarget();
        boolean hasContact = target != null || trackingContact();
        Vec3 threatPoint = target != null ? target.position() : lastContact;
        Vec3 threatEye = target != null ? target.getEyePosition()
                : lastContact == null ? null : lastContact.add(0, 1.5, 0);
        if (periodic) {
            int allies = 0;
            int prone = 0;
            double radiusSqr = 14 * 14;
            for (YardGunner other : level().getEntitiesOfClass(YardGunner.class, getBoundingBox().inflate(14),
                    other -> other != this && other.isAlive() && !isRival(other)
                            && other.distanceToSqr(this) <= radiusSqr)) {
                allies++;
                if (other.isProne()) prone++;
            }
            nearbyAllies = allies;
            nearbyProne = prone;
        }
        boolean canStand = !current
                || level().noBlockCollision(this, getDimensions(Pose.STANDING).makeBoundingBox(position()));
        boolean lowCover = hasContact && threatEye != null
                && !clearSightAt(threatEye, blockPosition(), GunnerPosture.PRONE_EYE)
                && clearSightAt(threatEye, blockPosition(), getStandingEyeHeight());
        boolean sniper = threatType == RaidConfig.Threat.MARKSMAN
                || weapon != null && weapon.style() == RaidConfig.WeaponStyle.BOLT_ACTION;
        boolean allowed = tactics != null && !isProneForbiddenDuty() && !isHoldingPost()
                && (sniper || gunnerDestination() != RaidDestination.YARD && lowCover);
        boolean moving = getNavigation().isInProgress()
                || getDeltaMovement().horizontalDistanceSqr() > 0.03;
        double distanceSq = threatPoint == null ? Double.MAX_VALUE : distanceToSqr(threatPoint);
        boolean hurtRecently = hurtTime > 0;
        boolean wantProne = posture.update(new GunnerPosture.Situation(allowed, hasContact, sniper, lowCover,
                distanceSq, moving, hurtRecently, canStand, nearbyAllies, nearbyProne, onGround(),
                reloadUntil != 0, tickCount));
        if (wantProne == current) return;
        if (!wantProne && !canStand) return;
        setPose(wantProne ? Pose.SWIMMING : Pose.STANDING);
    }

    private boolean isProneForbiddenDuty() {
        return isBridgeSentry() || isBomber() || duty == RaidEncounters.Duty.BELL_SENTRY
                || duty == RaidEncounters.Duty.SNOW_STAIR || duty == RaidEncounters.Duty.SNOW_FIREBALL
                || duty == RaidEncounters.Duty.SNOW_COMMANDER || canRetreat();
    }

    private float getStandingEyeHeight() {
        return getDimensions(Pose.STANDING).eyeHeight();
    }

    private boolean clearSightAt(Vec3 from, BlockPos pos, double eyeHeight) {
        return clearSight(from, Vec3.atBottomCenterOf(pos).add(0, eyeHeight, 0));
    }

    private void playContactSound(Holder<SoundEvent> sound, float volume) {
        var position = getEyePosition();
        level().playSound(null, position.x, position.y, position.z, sound.value(), SoundSource.HOSTILE, volume, 1.0F);
    }

    private boolean withinContactSoundRange(Player player) {
        return distanceToSqr(player) <= CONTACT_SOUND_RANGE * CONTACT_SOUND_RANGE;
    }

    private void alertPlayer(Player player, GunnerContactSounds.Contact contact) {
        if (!isSilent() && withinContactSoundRange(player) && contact.voice(tickCount)) {
            playContactSound(GunnerSounds.alert(duty, faction()), 0.46F);
        }
    }

    private boolean prepareContactShot(LivingEntity target, boolean gunReady) {
        if (isSilent() || !(target instanceof Player player)) return true;
        var contact = contactSounds.get(player);
        if (contact == null) return true;
        alertPlayer(player, contact);
        boolean expectsRaise = gunReady && withinContactSoundRange(player);
        if (expectsRaise && contact.raise(tickCount)) playContactSound(GunnerSounds.RAISE_GUN, 0.34F);
        return contact.canFire(tickCount, expectsRaise);
    }

    private void firedAt(LivingEntity target) {
        reaction.fired(tickCount);
        if (target instanceof Player player) {
            var contact = contactSounds.get(player);
            if (contact != null) contact.fired();
        }
    }

    private static boolean hasLoadedGun(ItemStack held) {
        var gun = IGun.getIGunOrNull(held);
        return gun != null && (gun.hasBulletInBarrel(held) || gun.getCurrentAmmoCount(held) > 0);
    }

    private LivingEntity seekTarget(LivingEntity current) {
        LivingEntity best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        boolean bestPlayerBlocked = false;
        var data = getPersistentData();
        if (data.hasUUID(BEAR_AGGRESSOR) && level() instanceof net.minecraft.server.level.ServerLevel server
                && server.getEntity(data.getUUID(BEAR_AGGRESSOR)) instanceof PolarBear bear && canNotice(bear)) {
            best = bear;
            bestScore = distanceToSqr(bear) * (bear == current ? 0.65 : 1);
        }
        for (Player player : level().players()) {
            double distance = distanceToSqr(player);
            double score = player == current ? distance * 0.65 : distance;
            if ((!bestPlayerBlocked && score >= bestScore) || !canNotice(player)) continue;
            if (player != current && !isBridgeSentry() && !trackingContact() && distance > 12 * 12) {
                Vec3 direction = player.position().subtract(position()).normalize();
                var noise = acousticContact();
                var alert = activeGarrisonAlert();
                Vec3 heard = alert != null ? alert.point() : noise == null ? null : noise.point();
                Vec3 facing = heard == null ? getViewVector(1) : heard.subtract(position()).normalize();
                if (facing.dot(direction) < -0.25) continue;
            }
            boolean blocked = !canJoinFire(player, distance);
            if (best instanceof Player && blocked && (!bestPlayerBlocked || score >= bestScore)) continue;
            best = player;
            bestScore = score;
            bestPlayerBlocked = blocked;
        }

        LivingEntity rival = null;
        if (current instanceof YardGunner && canNotice(current)) {
            rival = current;
        } else if (bestScore > 12 * 12 && tickCount >= nextRivalScan) {
            nextRivalScan = tickCount + 14 + getRandom().nextInt(8);
            rival = findRival();
        }
        return rival != null && distanceToSqr(rival) * 1.35 < bestScore ? rival : best;
    }

    private GunnerFireSlots<Mob> fireSlots(LivingEntity target) {
        return target instanceof ServerPlayer player && !isBomber() && !bridgePlayer(target)
                ? Craftov.fireSlots(player) : null;
    }

    boolean keepsFireSlot(LivingEntity target) {
        return isAlive() && !isRemoved() && !isNoAi() && getTarget() == target && reloadUntil == 0
                && ((ServerLevel) level()).isPositionEntityTicking(blockPosition())
                && distanceToSqr(target) <= tactics.fireRange * tactics.fireRange && canNotice(target);
    }

    private boolean canJoinFire(LivingEntity target, double distance) {
        var slots = fireSlots(target);
        return slots == null || distance <= tactics.fireRange * tactics.fireRange
                && slots.available(this, level().getGameTime(), source -> Craftov.keepsFireSlot(source, target),
                        duty.snow() && automaticFire != null);
    }

    private boolean claimFireSlot(LivingEntity target) {
        return claimFireSlot(target, false);
    }

    private boolean claimFireSlot(LivingEntity target, boolean suppression) {
        var slots = fireSlots(target);
        return slots == null || slots.claim(this, level().getGameTime(), source -> Craftov.keepsFireSlot(source, target), suppression);
    }

    private YardGunner findRival() {
        YardGunner closest = null;
        double distanceToClosest = RIVAL_SIGHT * RIVAL_SIGHT + 1;
        for (YardGunner candidate : level().getEntitiesOfClass(YardGunner.class,
                getBoundingBox().inflate(RIVAL_SIGHT), this::isRival)) {
            double distance = distanceToSqr(candidate);
            if (distance >= distanceToClosest || !canNotice(candidate)) continue;
            Vec3 direction = candidate.position().subtract(position()).normalize();
            if (distance > 8 * 8 && getViewVector(1).dot(direction) < -0.25) continue;
            closest = candidate;
            distanceToClosest = distance;
        }
        return closest;
    }

    private boolean isEligible(LivingEntity entity) {
        if (entity == null || !entity.isAlive()) return false;
        if (getMainHandItem().is(Items.CROSSBOW)
                && !CrossbowLoadout.canTargetWithArrow(carriedArrows(), entity.hasEffect(MobEffects.LEVITATION))) return false;
        if (entity instanceof PolarBear bear) {
            var data = getPersistentData();
            return bear.getTarget() == this && data.hasUUID(BEAR_AGGRESSOR)
                    && data.getUUID(BEAR_AGGRESSOR).equals(bear.getUUID());
        }
        if (!ArenaWorld.inside(gunnerDestination(), entity.position())) return false;
        if (entity instanceof Player player) return !player.isSpectator() && !player.isCreative()
                && !(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer && Craftov.isDowned(serverPlayer))
                && outsideShelter(player.position(), 19);
        return entity instanceof YardGunner other && isRival(other);
    }

    private boolean canNotice(LivingEntity target) {
        if (tactics == null || !isEligible(target)) return false;
        if (duty == RaidEncounters.Duty.SNOW_STAIR && !Craftov.snowStairTarget(target)) return false;
        if (duty == RaidEncounters.Duty.SNOW_FIREBALL && !Craftov.snowFireballTarget(target)) return false;
        boolean locked = reaction.hasLock(target, target.position(), tickCount);
        double range = target instanceof YardGunner ? (locked ? RIVAL_ENGAGEMENT_RANGE : RIVAL_SIGHT)
                : (locked ? tactics.sight : tactics.acquisitionRange);
        if (isBridgeSentry() && target instanceof Player player) {
            if (bridgePlayer(player)) {
                if (!bridgeWatch.exposed()) return false;
                range = player.isCrouching() ? 50 : 70;
            } else {
                if (tickCount >= bridgeFlankAlertUntil) return false;
                var noise = acousticContact();
                range = noise != null && !bridgeSector(noise.point()) ? 24 : 12;
            }
            return distanceToSqr(target) <= range * range
                    && CombatSight.hasSightTo(level(), getEyePosition(), target, this);
        }
        if (!locked && target instanceof Player player) {
            range *= 1 - Ornaments.value(player, Ornaments.Effect.STEALTH) / 100.0;
        }
        return distanceToSqr(target) <= range * range
                && CombatSight.hasSightTo(level(), getEyePosition(), target, this);
    }

    private boolean hasVisibleContact() {
        return canNotice(reaction.subject(tickCount));
    }

    private boolean canDrinkSafely() {
        return tactics != null && hurtTime == 0 && !hasVisibleContact()
                && level().players().stream().noneMatch(this::canNotice);
    }

    private static boolean isHealingPotion(ItemStack stack) {
        return stack.is(Items.POTION) && stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY)
                .potion().filter(HEALING_POTIONS::contains).isPresent();
    }

    private int healingPotionSlot() {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (isHealingPotion(inventory.getItem(slot))) return slot;
        }
        return -1;
    }

    private void stowOffhand() {
        setItemInHand(InteractionHand.OFF_HAND, inventory.addItem(getOffhandItem()));
    }

    private boolean isDrinkingPotion() {
        return isUsingItem() && getUsedItemHand() == InteractionHand.OFF_HAND
                && getUseItem() == getOffhandItem() && getUseItem().is(Items.POTION);
    }

    @Override
    public ItemStack getProjectile(ItemStack stack) {
        if (!stack.is(Items.CROSSBOW)) return super.getProjectile(stack);
        var arrows = carriedArrows();
        return arrows.isEmpty() ? new ItemStack(Items.ARROW) : arrows.copyWithCount(1);
    }

    ItemStack carriedArrows() {
        for (ItemStack stack : inventory.getItems()) {
            if (stack.is(Items.ARROW) || stack.is(Items.TIPPED_ARROW)) return stack;
        }
        return ItemStack.EMPTY;
    }

    @Override
    protected void completeUsingItem() {
        boolean drinking = isDrinkingPotion();
        ItemStack offhand = getOffhandItem();
        if (drinking && !canDrinkSafely()) {
            stopUsingItem();
            stowOffhand();
            return;
        }
        super.completeUsingItem();
        // Vanilla PotionItem applies its effects to mobs but only consumes the player's stack.
        if (drinking && getOffhandItem() == offhand) {
            offhand.shrink(1);
            stowOffhand();
            ItemStack bottle = inventory.addItem(new ItemStack(Items.GLASS_BOTTLE));
            if (!bottle.isEmpty()) spawnAtLocation(bottle);
        }
    }

    private boolean trackingContact() {
        return lastContact != null && tickCount < contactUntil;
    }

    private int chaseMargin() {
        return rivalContact ? RIVAL_CHASE_MARGIN : CHASE_MARGIN;
    }

    private boolean canMove(Vec3 point, boolean pursuing) {
        return canMove(point, pursuing, movementArea);
    }

    private boolean canMove(Vec3 point, boolean pursuing, RaidLayout.Rect area) {
        int margin = pursuing ? chaseMargin() : 0;
        double dx = point.x - post.getX() - 0.5;
        double dz = point.z - post.getZ() - 0.5;
        int leash = isBridgeSentry() ? 8 : tactics.leash;
        return point.x >= minX - margin && point.x < maxX + margin
                && dx * dx + dz * dz <= leash * leash && ArenaWorld.inside(gunnerDestination(), point)
                && outsideShelter(point, 74) && (area == null
                || area.contains(Mth.floor(point.x), Mth.floor(point.z)));
    }

    private boolean outsideShelter(Vec3 point, int radius) {
        if (deployment == null) return true;
        double dx = point.x - deployment.getX() - 0.5;
        double dz = point.z - deployment.getZ() - 0.5;
        return dx * dx + dz * dz >= radius * radius;
    }

    private RaidDestination gunnerDestination() {
        return duty.snow() ? RaidDestination.SNOW : RaidDestination.YARD;
    }

    private Vec3 chaseDestination(Vec3 point) {
        int edge = gunnerDestination().edge;
        int margin = chaseMargin();
        double x = Mth.clamp(point.x, Math.max(1.5, minX - margin + 0.5),
                Math.min(edge - 1.5, maxX + margin - 0.5));
        double z = Mth.clamp(point.z, 1.5, edge - 1.5);
        Vec3 fromPost = new Vec3(x - post.getX() - 0.5, 0, z - post.getZ() - 0.5);
        double length = fromPost.horizontalDistance();
        if (length > tactics.leash - 2) fromPost = fromPost.scale((tactics.leash - 2) / length);
        return new Vec3(post.getX() + 0.5 + fromPost.x, point.y, post.getZ() + 0.5 + fromPost.z);
    }

    private boolean navigate(BlockPos destination, double speed, boolean pursuing, boolean partialPath) {
        return navigate(destination, speed, pursuing, partialPath, movementArea);
    }

    private boolean navigate(BlockPos destination, double speed, boolean pursuing, boolean partialPath,
                             RaidLayout.Rect area) {
        if (!canMove(Vec3.atBottomCenterOf(destination), pursuing, area)) return false;
        var path = getNavigation().createPath(destination, 0);
        if (path == null || path.getNodeCount() < 2) return false;
        if (!path.canReach()) {
            if (!partialPath || path.getEndNode() == null
                    || path.getEndNode().asBlockPos().distSqr(destination)
                    >= blockPosition().distSqr(destination) - 3) return false;
        }
        boolean entered = canMove(position(), pursuing, area);
        for (int index = 0; index < path.getNodeCount(); index++) {
            boolean inside = canMove(Vec3.atBottomCenterOf(path.getNode(index).asBlockPos()), pursuing, area);
            if (entered && !inside) return false;
            entered |= inside;
        }
        return entered && getNavigation().moveTo(path, speed);
    }

    private boolean investigate(Vec3 contact, double speed) {
        Vec3 destination = chaseDestination(contact);
        if (navigate(BlockPos.containing(destination), speed, true, true)) return true;
        // A gunshot may come from behind a wall, a rooftop or outside this patrol's pursuit area.
        Vec3 toward = destination.subtract(position());
        Vec3 side = new Vec3(-toward.z, 0, toward.x).normalize().scale(4);
        return navigate(BlockPos.containing(chaseDestination(destination.add(side))), speed, true, true)
                || navigate(BlockPos.containing(chaseDestination(destination.subtract(side))), speed, true, true);
    }

    private void scoutGunfire(Vec3 point) {
        var area = (movementArea == null ? garrison.bounds() : movementArea).expand(GUNFIRE_SCOUT_MARGIN);
        var destination = chaseDestination(point);
        int x = Mth.clamp(Mth.floor(destination.x), area.minX(), area.maxX() - 1);
        int z = Mth.clamp(Mth.floor(destination.z), area.minZ(), area.maxZ() - 1);
        var scoutPost = new BlockPos(x, Mth.floor(destination.y), z);
        navigate(scoutPost, 1.16, true, true, area);
    }

    int snowSkin() { return entityData.get(SNOW_SKIN); }
    boolean bridgeBands() { return entityData.get(BRIDGE_BANDS); }

    private boolean canRetreat() {
        return duty == RaidEncounters.Duty.FURNACE_WARDEN || duty == RaidEncounters.Duty.SNOW_COMMANDER;
    }

    void orderRetreat() {
        if (canRetreat()) {
            getPersistentData().putBoolean(WARDEN_RETREAT, true);
            waypoints = List.of(objective);
        }
    }

    private final class BellGoal extends Goal {
        private int retry;
        private int deadline;
        private Vec3 contact;
        private boolean rival;

        BellGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return duty == RaidEncounters.Duty.BELL_SENTRY && tickCount >= retry && canNotice(getTarget())
                    && !getPersistentData().getBoolean(BELL_RUNG) && level().getBlockState(objective).is(Blocks.BELL);
        }

        @Override
        public boolean canContinueToUse() {
            return tickCount < deadline && !getPersistentData().getBoolean(BELL_RUNG);
        }

        @Override
        public void start() {
            var target = getTarget();
            contact = target.position();
            rival = target instanceof YardGunner;
            getNavigation().stop();
            deadline = tickCount + 90;
            for (var direction : Direction.Plane.HORIZONTAL) {
                if (navigate(objective.relative(direction), 1.23, true, false)) break;
            }
        }

        @Override
        public void tick() {
            if (distanceToSqr(Vec3.atCenterOf(objective)) > 5) return;
            if (!(level().getBlockState(objective).getBlock() instanceof BellBlock bell)
                    || !bell.attemptToRing(YardGunner.this, level(), objective, null)) return;
            getPersistentData().putBoolean(BELL_RUNG, true);
            if (fortressPost != null) {
                int nextRoom = fortressPost.room() + (fortressPost.westWatch() == null ? 1 : -1);
                level().getEntitiesOfClass(YardGunner.class, getBoundingBox().inflate(32),
                        ally -> ally.isAlive() && ally.fortressPost != null
                                && ally.fortressPost.bridge() == fortressPost.bridge()
                                && ally.fortressPost.room() == nextRoom).stream()
                        .sorted(Comparator.comparingDouble(YardGunner.this::distanceToSqr)).limit(2)
                        .forEach(ally -> ally.watchFortressDoor(fortressPost.room()));
                return;
            }
            var nearby = level().getEntitiesOfClass(YardGunner.class, getBoundingBox().inflate(RADIO_RANGE),
                    ally -> ally.duty == RaidEncounters.Duty.REGULAR && ally.isAlive() && ally.faction() == faction()
                            && ally.distanceToSqr(YardGunner.this) <= RADIO_RANGE * RADIO_RANGE
                            && !ally.hasVisibleContact());
            if (!nearby.isEmpty()) {
                var closest = nearby.stream().min(Comparator.comparingDouble(YardGunner.this::distanceToSqr))
                        .orElseThrow();
                for (var ally : nearby) {
                    if (ally.group != closest.group) continue;
                    ally.reaction.raiseAlert(25, ally.tickCount);
                    ally.remember(contact, rival);
                }
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
            retry = tickCount + 60;
        }
    }

    private final class RetreatGoal extends Goal {
        private static final String COMPLETED = "craftov_warden_retreated";
        private int deadline;
        private int nextMove;

        RetreatGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return canRetreat() && getPersistentData().getBoolean(WARDEN_RETREAT)
                    && !getPersistentData().getBoolean(COMPLETED);
        }

        @Override
        public boolean canContinueToUse() {
            return tickCount < deadline && distanceToSqr(Vec3.atBottomCenterOf(objective)) > 4;
        }

        @Override
        public void start() {
            deadline = tickCount + 90;
            nextMove = tickCount;
            level().playSound(null, blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 2.0F, 0.8F);
        }

        @Override
        public void tick() {
            if (tickCount >= nextMove && getNavigation().isDone()) {
                navigate(objective, 1.2, false, true);
                nextMove = tickCount + 10;
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
            getPersistentData().putBoolean(COMPLETED, true);
        }
    }

    boolean snowLaboratory() { return duty.laboratory(); }

    void snowAlert(Vec3 contact, boolean near) {
        snowAlerted = true;
        reaction.raiseAlert(80, tickCount);
        if (near && garrison != null) hearGarrisonShot(contact, false);
    }

    void faceSnowStairs(Direction facing) {
        setYRot(facing.toYRot());
        setYHeadRot(facing.toYRot());
        setYBodyRot(facing.toYRot());
    }

    void snowMoveTo(List<BlockPos> destinations, boolean reserve) {
        if (destinations.equals(snowOrders)) return;
        snowOrders = destinations;
        snowOrderIndex = reserve && getPersistentData().getBoolean("craftov_snow_reserve_turn") ? 1 : 0;
        snowReserveOrder = reserve;
        snowOrderUntil = tickCount + (reserve ? 600 : 120);
        getNavigation().stop();
    }

    private final class SnowOrderGoal extends Goal {
        private int nextMove;

        SnowOrderGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override public boolean canUse() {
            if (snowOrderIndex >= snowOrders.size()) return false;
            if (tickCount >= snowOrderUntil) {
                snowOrderIndex = snowOrders.size();
                return false;
            }
            return !snowReserveOrder || !hasVisibleContact();
        }

        @Override public void stop() { getNavigation().stop(); }

        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override public void tick() {
            if (snowOrderIndex >= snowOrders.size()) return;
            var destination = snowOrders.get(snowOrderIndex);
            if (distanceToSqr(Vec3.atBottomCenterOf(destination)) < 3) {
                snowOrderIndex++;
                getNavigation().stop();
                if (snowOrderIndex < snowOrders.size()) {
                    if (snowReserveOrder) getPersistentData().putBoolean("craftov_snow_reserve_turn", true);
                    return;
                }
                post = destination;
                waypoints = List.of(post);
                if (snowReserveOrder) {
                    var point = new RaidLayout.Point(post.getX(), post.getZ());
                    movementArea = RaidLayout.Rect.between(point, point).expand(16);
                    minX = movementArea.minX();
                    maxX = movementArea.maxX();
                    squadPatrol = false;
                }
                return;
            }
            if (tickCount >= nextMove && getNavigation().isDone()) {
                nextMove = tickCount + 12;
                var path = getNavigation().createPath(destination, 0);
                if (path != null && (path.canReach() || path.getEndNode() != null
                        && path.getEndNode().asBlockPos().distSqr(destination) < blockPosition().distSqr(destination) - 4)) {
                    getNavigation().moveTo(path, 1.25);
                }
            }
        }
    }

    private final class HealGoal extends Goal {
        HealGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            ItemStack offhand = getOffhandItem();
            return getHealth() < getMaxHealth() * 0.5F && !hasEffect(MobEffects.REGENERATION)
                    && (isHealingPotion(offhand) || offhand.isEmpty() && healingPotionSlot() >= 0) && canDrinkSafely();
        }

        @Override
        public boolean canContinueToUse() {
            return isDrinkingPotion() && canDrinkSafely();
        }

        @Override
        public void start() {
            getNavigation().stop();
            if (getOffhandItem().isEmpty()) {
                int slot = healingPotionSlot();
                if (slot < 0) return;
                setItemInHand(InteractionHand.OFF_HAND, inventory.removeItemNoUpdate(slot));
            }
            startUsingItem(InteractionHand.OFF_HAND);
        }

        @Override
        public void stop() {
            stopUsingItem();
            if (isHealingPotion(getOffhandItem())) stowOffhand();
        }
    }

    private final class PatrolGoal extends Goal {
        PatrolGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return tactics != null && !squadPatrol && !isBridgeSentry() && tickCount >= nextPatrol
                    && getTarget() == null && !trackingContact();
        }

        @Override
        public boolean canContinueToUse() {
            return !getNavigation().isDone() && getTarget() == null && !trackingContact();
        }

        @Override
        public void start() {
            nextPatrol = tickCount + tactics.patrolPause + getRandom().nextInt(tactics.patrolPause);
            if ((returningFromGunfire() || distanceToSqr(Vec3.atBottomCenterOf(post)) > 16 * 16)
                    && navigate(post, 0.9, false, false)) return;
            for (int i = 0; i < waypoints.size(); i++) {
                waypointIndex = (waypointIndex + 1) % waypoints.size();
                var destination = waypoints.get(waypointIndex);
                if (distanceToSqr(Vec3.atBottomCenterOf(destination)) > 4
                        && navigate(destination, 0.76, false, false)) return;
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
            nextPatrol = tickCount + tactics.patrolPause / 2 + getRandom().nextInt(tactics.patrolPause);
        }
    }

    static final class GunnerSquad {
        private static final int REGROUP_DISTANCE = 12;
        private static final int REGROUP_TIMEOUT = 100;
        private final Map<UUID, YardGunner> members = new LinkedHashMap<>();
        private final Set<UUID> aggressors = new HashSet<>();
        private UUID leader;
        private int waypoint;
        private long regroupUntil;

        void attach(YardGunner gunner, boolean patrol) {
            members.put(gunner.getUUID(), gunner);
            gunner.gunnerSquad = this;
            gunner.squadPatrol = patrol;
        }

        private YardGunner leader(ServerLevel level) {
            var current = members.get(leader);
            if (available(level, current)) return current;
            for (var member : members.values()) {
                if (!available(level, member)) continue;
                leader = member.getUUID();
                regroupUntil = 0;
                return member;
            }
            return null;
        }

        private boolean readyToAdvance(ServerLevel level, YardGunner current) {
            boolean separated = false;
            for (var member : members.values()) {
                if (member == current || !available(level, member)) continue;
                if (member.getTarget() != null || member.trackingContact()) return false;
                separated |= member.distanceToSqr(current) > REGROUP_DISTANCE * REGROUP_DISTANCE;
            }
            if (!separated) {
                regroupUntil = 0;
                return true;
            }
            if (regroupUntil == 0) regroupUntil = level.getGameTime() + REGROUP_TIMEOUT;
            return level.getGameTime() >= regroupUntil;
        }

        private static boolean available(ServerLevel level, YardGunner member) {
            return member != null && member.isAlive() && level.isPositionEntityTicking(member.blockPosition());
        }
    }

    private final class SquadPatrolGoal extends Goal {
        SquadPatrolGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return squadPatrol && tickCount >= nextPatrol && getTarget() == null && !trackingContact();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if ((tickCount + getId()) % 8 != 0 || !(level() instanceof ServerLevel level)) return;
            var squad = gunnerSquad;
            var leader = squad.leader(level);
            if (leader == null) return;
            if (leader != YardGunner.this) {
                if (distanceToSqr(leader) > 5 * 5) navigate(leader.blockPosition(), 1.0, false, true);
                else getNavigation().stop();
                return;
            }
            if (!getNavigation().isDone()) return;
            if (!canMove(position(), false) && navigate(post, 0.9, false, true)) return;
            if (!squad.readyToAdvance(level, leader)) return;
            squad.waypoint %= waypoints.size();
            for (int i = 0; i < waypoints.size(); i++) {
                var destination = waypoints.get(squad.waypoint);
                if (distanceToSqr(Vec3.atBottomCenterOf(destination)) > 4
                        && navigate(destination, 0.76, false, false)) {
                    squad.regroupUntil = 0;
                    return;
                }
                squad.waypoint = (squad.waypoint + 1) % waypoints.size();
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }

    private boolean moveAround(LivingEntity target, boolean cover) {
        BlockPos current = blockPosition();
        Vec3 eye = target.getEyePosition();
        if (cover) {
            var spot = findCoverSpot(eye, true, 4, getEyeHeight(), getStandingEyeHeight());
            if (spot != null) {
                if (spot.cover().equals(current) || distanceToSqr(Vec3.atBottomCenterOf(spot.cover())) < 4) {
                    coverSpot = spot.cover();
                    peekSpot = spot.peek();
                    nextPeek = tickCount + 30;
                    getNavigation().stop();
                    return true;
                }
                if (navigate(spot.cover(), 1.18, true, false)) {
                    coverSpot = spot.cover();
                    peekSpot = spot.peek();
                    nextPeek = tickCount + 30;
                    return true;
                }
            }
        }
        var positions = new java.util.ArrayList<BlockPos>();
        var feet = new java.util.ArrayList<Vec3>();
        for (int[] offset : COVER_OFFSETS) {
            BlockPos candidate = current.offset(offset[0], 0, offset[1]);
            if (!coverStandable(candidate)) continue;
            Vec3 destinationEye = Vec3.atBottomCenterOf(candidate).add(0, getEyeHeight(), 0);
            boolean hidden = !clearSight(eye, destinationEye);
            if (hidden != cover) continue;
            positions.add(candidate);
            feet.add(Vec3.atBottomCenterOf(candidate));
        }
        if (positions.isEmpty()) return false;
        int pick = cover ? getRandom().nextInt(positions.size())
                : GunnerCrossfire.pick(feet, target.position(), nearbyAllyPositions(target), 28.0, 2.4);
        if (pick < 0) pick = 0;
        return navigate(positions.get(pick), cover ? 1.18 : 1.0, true, false);
    }

    private boolean coverStandable(BlockPos pos) {
        return canMove(Vec3.atBottomCenterOf(pos), true)
                && level().isEmptyBlock(pos) && level().isEmptyBlock(pos.above())
                && level().getBlockState(pos.below()).isFaceSturdy(level(), pos.below(), Direction.UP)
                && (!(level() instanceof ServerLevel server) || RaidEncounters.isWalkable(server, pos));
    }

    private boolean hardBlocked(Vec3 threatEye, BlockPos pos, double eyeHeight) {
        Vec3 eye = Vec3.atBottomCenterOf(pos).add(0, eyeHeight, 0);
        var hit = level().clip(new ClipContext(threatEye, eye, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this));
        if (hit.getType() == HitResult.Type.MISS) return false;
        var state = level().getBlockState(hit.getBlockPos());
        return state.isSolidRender(level(), hit.getBlockPos())
                || state.isFaceSturdy(level(), hit.getBlockPos(), hit.getDirection());
    }

    private GunnerCover.Spot findCoverSpot(Vec3 threatEye, boolean wantPeek, int radius,
                                           double coverEyeHeight, double peekEyeHeight) {
        if (threatEye == null) return null;
        return GunnerCover.find(new GunnerCover.Probe() {
            @Override public boolean standable(BlockPos pos) {
                return coverStandable(pos);
            }

            @Override public boolean blocked(BlockPos pos, double eyeHeight) {
                return hardBlocked(threatEye, pos, eyeHeight);
            }
        }, blockPosition(), radius, coverEyeHeight, peekEyeHeight, wantPeek, 24);
    }

    private boolean moveToReloadCover(LivingEntity target) {
        var spot = findCoverSpot(target.getEyePosition(), true, 4, getEyeHeight(), getStandingEyeHeight());
        if (spot == null) {
            coverSpot = null;
            peekSpot = null;
            return false;
        }
        coverSpot = spot.cover();
        peekSpot = spot.peek();
        nextPeek = tickCount + 30;
        if (spot.cover().equals(blockPosition())
                || distanceToSqr(Vec3.atBottomCenterOf(spot.cover())) < 4) {
            getNavigation().stop();
            return true;
        }
        if (navigate(spot.cover(), 1.18, true, false)) return true;
        // A corner may be reachable with a partial path even when the exact tile is crowded.
        return navigate(spot.cover(), 1.12, true, true);
    }

    private List<Vec3> nearbyAllyPositions(LivingEntity target) {
        if (crossfireCacheTick == tickCount && crossfireCacheTarget == target) return crossfireCacheAllies;
        crossfireCacheTick = tickCount;
        crossfireCacheTarget = target;
        double range = 26 * 26;
        crossfireCacheAllies = level().getEntitiesOfClass(YardGunner.class, getBoundingBox().inflate(26),
                        ally -> ally != this && ally.isAlive() && !isRival(ally)
                                && ally.distanceToSqr(target) <= range)
                .stream().map(YardGunner::position).toList();
        return crossfireCacheAllies;
    }

    private List<Vec3> nearbyAllyPositions(Vec3 point) {
        double range = 26 * 26;
        return level().getEntitiesOfClass(YardGunner.class, getBoundingBox().inflate(26),
                        ally -> ally != this && ally.isAlive() && !isRival(ally)
                                && ally.position().distanceToSqr(point) <= range)
                .stream().map(YardGunner::position).toList();
    }

    private void respondToThreat(Vec3 source, boolean urgent) {
        if (tickCount < nextThreatMove) return;
        nextThreatMove = tickCount + 10 + getRandom().nextInt(5);
        getLookControl().setLookAt(source.x, source.y + 1.2, source.z, 45, 45);
        if (reloadUntil != 0 || urgent && getHealth() < getMaxHealth() * 0.55F) {
            var spot = findCoverSpot(source.add(0, 1.5, 0), true, 4, getEyeHeight(), getStandingEyeHeight());
            if (spot != null) {
                coverSpot = spot.cover();
                peekSpot = spot.peek();
                nextPeek = tickCount + 30;
                if (spot.cover().equals(blockPosition()) || navigate(spot.cover(), 1.18, true, false)) {
                    if (spot.cover().equals(blockPosition())) getNavigation().stop();
                    return;
                }
            }
        }
        Vec3 away = position().subtract(source);
        away = new Vec3(away.x, 0, away.z);
        if (away.lengthSqr() < 1.0e-6) away = new Vec3(1, 0, 0);
        away = away.normalize();
        Vec3 side = new Vec3(-away.z, 0, away.x);
        int sign = GunnerCrossfire.chooseSide(position(), source, nearbyAllyPositions(source),
                getRandom().nextBoolean() ? 1 : -1);
        Vec3[] candidates = {
            position().add(side.scale(3.0 * sign)),
            position().add(away.scale(3.0)).add(side.scale(2.0 * sign)),
            position().add(away.scale(4.0)),
            position().add(side.scale(-3.0 * sign)),
        };
        for (Vec3 candidate : candidates) {
            BlockPos destination = BlockPos.containing(candidate);
            if (navigate(destination, 1.18, true, true)) return;
        }
        getNavigation().stop();
    }

    private boolean clearSight(Vec3 from, Vec3 to) {
        return CombatSight.hasSight(level(), from, to, this);
    }

    private boolean clearOfAllies(Vec3 from, Vec3 to) {
        for (YardGunner ally : level().getEntitiesOfClass(YardGunner.class, new AABB(from, to).inflate(0.5),
                ally -> ally != this && ally.isAlive() && !isRival(ally))) {
            if (ally.getBoundingBox().inflate(0.12).clip(from, to).isPresent()) return false;
        }
        return true;
    }

    private void refillMagazine() {
        if (weapon instanceof RaidConfig.Gun gun && gun.loadMagazine(primaryWeapon())) {
            playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 0.45F, 1.6F);
        }
        reloadUntil = 0;
    }

    ItemStack primaryWeapon() {
        ItemStack main = getMainHandItem();
        return isBomber() && main.is(Items.CROSSBOW) ? inventory.getItem(BOMBER_WEAPON_SLOT) : main;
    }

    void collectCarriedLoot(List<ItemStack> loot) {
        ItemStack weapon = primaryWeapon();
        var gunItem = IGun.getIGunOrNull(weapon);
        if (RaidDestination.CINDER.dimension.equals(level().dimension()) && gunItem != null
                && INCENDIARY_MAGAZINE.id().equals(gunItem.getAttachmentId(weapon, AttachmentType.EXTENDED_MAG))
                && getRandom().nextInt(100) >= INCENDIARY_DROP_PERCENT) {
            gunItem.unloadAttachment(registryAccess(), weapon, AttachmentType.EXTENDED_MAG);
        }
        loot.add(getMainHandItem());
        loot.add(getOffhandItem());
        loot.addAll(inventory.getItems());
        inventory.clearContent();
        setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            if (stack.isDamageableItem()) stack.setDamageValue(getRandom().nextInt(stack.getMaxDamage()));
            loot.add(stack);
            setItemSlot(slot, ItemStack.EMPTY);
        }
    }

    private void restoreBomberWeapons(RaidConfig.Enemy profile) {
        ItemStack offhand = getOffhandItem();
        if (inventory.getItem(BOMBER_WEAPON_SLOT).isEmpty()
                && (offhand.is(Items.CROSSBOW) || getMainHandItem().is(Items.CROSSBOW)
                        && profile.weaponFor(offhand) instanceof RaidConfig.Gun)) {
            inventory.setItem(BOMBER_WEAPON_SLOT, offhand);
            setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        }
        if (getMainHandItem().is(Items.CROSSBOW) && profile.weaponFor(primaryWeapon()) instanceof RaidConfig.Gun) {
            swapBomberWeapons();
        }
    }

    private void readyPrimaryWeapon() {
        if (isBomber() && getMainHandItem().is(Items.CROSSBOW) && !primaryWeapon().isEmpty()) {
            swapBomberWeapons();
            IGunOperator.fromLivingEntity(this).draw(this::getMainHandItem);
        }
    }

    private void swapBomberWeapons() {
        ItemStack previousMain = getMainHandItem();
        setItemInHand(InteractionHand.MAIN_HAND, inventory.getItem(BOMBER_WEAPON_SLOT));
        inventory.setItem(BOMBER_WEAPON_SLOT, previousMain);
    }

    private GunnerFire.Burst automaticBurst(RaidConfig.Gun gun, CommonGunIndex index) {
        if (!gun.automatic() || firingStyle != GunnerFire.Style.BURSTS) return GunnerFire.Burst.NONE;
        return switch (gun.style()) {
            case SMG -> GunnerFire.Burst.COMPACT;
            case SUPPORT -> GunnerFire.Burst.SUPPORT;
            default -> switch (index.getType()) {
                case "pistol", "smg" -> GunnerFire.Burst.COMPACT;
                case "mg" -> GunnerFire.Burst.SUPPORT;
                default -> GunnerFire.Burst.RIFLE;
            };
        };
    }

    @Override
    public float adjustNpcShotSpread(float spread) {
        if (firingSuppressionShot) return 0;
        return firingSpreadOffset == 0 ? spread : Math.max(0, spread + firingSpreadOffset);
    }

    private void turnToward(Vec3 point, float maxYaw, float maxPitch) {
        Vec3 delta = point.subtract(getEyePosition());
        if (delta.lengthSqr() < 1.0E-6) return;
        float yaw = GunnerAim.approachYaw(getYRot(), GunnerAim.yaw(delta), maxYaw);
        float pitch = GunnerAim.approachPitch(getXRot(), GunnerAim.pitch(delta), maxPitch);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        setXRot(pitch);
    }

    private boolean canFireToward(float yaw) {
        return GunnerAim.canFireToward(getYRot(), getYHeadRot(), yaw);
    }

    private void faceShot(float pitch, float yaw) {
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        setXRot(pitch);
    }

    private ShootResult fireAutomatic(IGunOperator operator, CommonGunIndex index, LivingEntity target,
                                      Vec3 directAim, long now, long interval,
                                      GunnerFire.Burst burst, double directShare, int directLimit) {
        int stairPhase = duty == RaidEncounters.Duty.SNOW_STAIR ? Craftov.snowStairPhase() : -1;
        if (stairPhase >= 0 && (stairPhase < 10 + (getId() & 1) * 6 || stairPhase >= 40)) return null;
        var held = getMainHandItem();
        var gunItem = IGun.getIGunOrNull(held);
        if (gunItem != null && gunItem.getCurrentAmmoCount(held) == 0 && !gunItem.hasBulletInBarrel(held)) {
            return ShootResult.NO_AMMO;
        }
        long time = automaticFire.shotTime(now);
        // Automatic gunners are already in combat: no forced opening suppression burst.
        var engagement = warningShots.forShot(target, level().getGameTime(), getRandom()::nextDouble, true);
        double share = engagement.directShare(directShare);
        boolean direct = engagement.wantsDirect(share) && automaticFire.hasDirectSlot(time, directLimit);
        var slots = fireSlots(target);
        if (direct && duty.snow() && slots != null) {
            direct = slots.available(this, level().getGameTime(), source -> Craftov.keepsFireSlot(source, target));
        }
        Vec3 eye = getEyePosition();
        if (direct && !clearOfAllies(eye, directAim)) {
            if (!duty.snow()) return null;
            direct = false;
        }
        Vec3 direction;
        if (direct) {
            direction = directAim.subtract(eye);
        } else {
            direction = suppressionDirection(eye, directAim);
            if (direction == null) return null;
        }
        if (direction.lengthSqr() < 1.0E-6) return null;
        float pitch = GunnerAim.pitch(direction);
        float yaw = GunnerAim.yaw(direction);
        if (direct) {
            pitch += (getRandom().nextFloat() - 0.5F) * tactics.spread;
            yaw += (getRandom().nextFloat() - 0.5F) * tactics.spread;
        }
        if (!canFireToward(yaw)) return ShootResult.COOL_DOWN;
        if (!claimFireSlot(target, duty.snow() && !direct)) return null;
        faceShot(pitch, yaw);
        float shotPitch = pitch;
        float shotYaw = yaw;
        ShootResult result;
        firingSuppressionShot = !direct;
        if (direct && weapon instanceof RaidConfig.Gun gun && gun.fireMode() != gun.legacyFireMode()) {
            var data = index.getGunData();
            var type = InaccuracyType.getInaccuracyType(this);
            float before = modeInaccuracy(data.getFireModeAdjustData(gun.legacyFireMode()), type);
            float after = modeInaccuracy(data.getFireModeAdjustData(gun.fireMode()), type);
            firingSpreadOffset = data.getInaccuracy(type, before) - data.getInaccuracy(type, after);
        }
        try {
            result = operator.shoot(() -> shotPitch, () -> shotYaw, time - operator.getDataHolder().baseTimestamp);
        } finally {
            firingSuppressionShot = false;
            firingSpreadOffset = 0;
        }
        if (result == ShootResult.SUCCESS) {
            engagement.fired(share, direct);
            automaticFire.fired(time, interval, burst, direct);
            firedAt(target);
            swing(InteractionHand.MAIN_HAND);
        } else if (result == ShootResult.NEED_BOLT) {
            operator.bolt();
            automaticFire.retry(now);
        } else if (result == ShootResult.COOL_DOWN || result == ShootResult.IS_DRAWING
                || result == ShootResult.IS_BOLTING) {
            automaticFire.retry(now);
        }
        return result;
    }

    private static double legacyDamageRatio(CommonGunIndex index, RaidConfig.Gun gun, double distance) {
        if (gun.fireMode() == gun.legacyFireMode()) return 1;
        var data = index.getGunData();
        double base = index.getBulletData().getDamageAmount();
        var extra = index.getBulletData().getExtraDamage();
        if (extra != null && extra.getDamageAdjust() != null) {
            for (var pair : extra.getDamageAdjust()) {
                if (distance < pair.getDistance()) {
                    base = pair.getDamage();
                    break;
                }
            }
        }
        double before = base + modeDamage(data.getFireModeAdjustData(gun.legacyFireMode()));
        double after = base + modeDamage(data.getFireModeAdjustData(gun.fireMode()));
        return before > 0 && after > 0 ? before / after : 1;
    }

    private static float modeDamage(GunFireModeAdjustData adjustment) {
        return adjustment == null ? 0 : adjustment.getDamageAmount();
    }

    private static float modeInaccuracy(GunFireModeAdjustData adjustment, InaccuracyType type) {
        if (adjustment == null) return 0;
        return type == InaccuracyType.AIM ? adjustment.getAimInaccuracy() : adjustment.getOtherInaccuracy();
    }

    private Vec3 suppressionDirection(Vec3 eye, Vec3 aim) {
        if (aim.subtract(eye).lengthSqr() < 1.0E-6) return null;
        double radius = 0.85 * (0.4 + 0.95 * getRandom().nextDouble());
        double angle = Math.PI * 2 * getRandom().nextDouble();
        double side = Math.cos(angle) * radius;
        double vertical = Math.sin(angle) * radius * 0.75;
        // Deliberately a simple random offset, not a guaranteed-safe trajectory:
        // the round may hit the target or cover, and is never cancelled for doing so.
        return GunnerAim.offsetAim(eye, aim, side, vertical);
    }

    private final class BridgeWatchGoal extends Goal {
        private static final int POST_VOLLEY_MIN_COVER = 80;
        private enum Phase { RETURN, COVER, PEEK, WATCH, FIRING, PAUSE }

        private Phase phase = Phase.RETURN;
        private int deadline;
        private int nextMove;
        private int coverTicks = 12;
        private Player volleyTarget;
        private BridgeSuppressionAim suppressionAim;
        private boolean strafeTowardBridge;
        private int rounds;
        private long interval;
        private long nextRound;
        private boolean needsReload;

        BridgeWatchGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return isBridgeSentry() && weapon instanceof RaidConfig.Gun
                    && (getTarget() == null || bridgePlayer(getTarget()));
        }

        @Override
        public boolean requiresUpdateEveryTick() { return true; }

        boolean exposed() { return phase == Phase.PEEK || phase == Phase.WATCH || phase == Phase.FIRING; }

        @Override
        public void start() {
            phase = Phase.RETURN;
            nextMove = tickCount;
        }

        @Override
        public void stop() {
            phase = Phase.RETURN;
            volleyTarget = null;
            IGunOperator.fromLivingEntity(YardGunner.this).aim(false);
            getNavigation().stop();
        }

        @Override
        public void tick() {
            var operator = IGunOperator.fromLivingEntity(YardGunner.this);
            switch (phase) {
                case RETURN -> {
                    if (!approach(post, 1.12)) return;
                    if (needsReload) {
                        refillMagazine();
                        needsReload = false;
                    }
                    phase = Phase.COVER;
                    deadline = tickCount + coverTicks;
                }
                case COVER -> {
                    if (reloadUntil != 0) return;
                    operator.aim(true);
                    lookTowardBridge();
                    var noise = acousticContact();
                    boolean heardCrossing = coverTicks < POST_VOLLEY_MIN_COVER && noise != null
                            && noise.strength() >= 8 && bridgeSector(noise.point());
                    if (tickCount < (heardCrossing ? deadline - coverTicks + 12 : deadline)) return;
                    phase = Phase.PEEK;
                    nextMove = tickCount;
                    deadline = tickCount + 40;
                }
                case PEEK -> {
                    operator.aim(true);
                    lookTowardBridge();
                    if (approach(waypoints.get(1), 1.35)) {
                        phase = Phase.WATCH;
                        deadline = tickCount + 12;
                    } else if (tickCount >= deadline) {
                        returnToCover(operator, false);
                    }
                }
                case WATCH -> {
                    var target = getTarget();
                    if (bridgePlayer(target) && canNotice(target) && reloadUntil == 0) {
                        beginVolley((Player) target, operator);
                    } else if (tickCount >= deadline) {
                        returnToCover(operator, false);
                    } else {
                        lookTowardBridge();
                    }
                }
                case FIRING -> fireRound(operator);
                case PAUSE -> {
                    if (tickCount >= deadline) returnToCover(operator, true);
                }
            }
        }

        private void lookTowardBridge() {
            var target = getTarget();
            if (bridgePlayer(target)) getLookControl().setLookAt(target, 32, 35);
            else {
                var noise = acousticContact();
                Vec3 look = noise == null ? Vec3.atBottomCenterOf(objective) : noise.point();
                getLookControl().setLookAt(look.x, look.y + 1.2, look.z, 32, 35);
            }
        }

        private boolean approach(BlockPos destination, double speed) {
            var current = blockPosition();
            if (current.equals(destination)
                    && distanceToSqr(Vec3.atBottomCenterOf(destination)) < 0.22 * 0.22) {
                getNavigation().stop();
                return true;
            }
            // The post tiles share a level footing. Step between them without searching around the wall.
            if (waypoints.contains(current)
                    && level() instanceof ServerLevel server && RaidEncounters.isWalkable(server, destination)) {
                getNavigation().stop();
                getMoveControl().setWantedPosition(destination.getX() + 0.5, destination.getY(),
                        destination.getZ() + 0.5, speed);
                return false;
            }
            if (tickCount >= nextMove && getNavigation().isDone()) {
                navigate(destination, speed, false, false);
                nextMove = tickCount + 6;
            }
            return false;
        }

        private void beginVolley(Player target, IGunOperator operator) {
            var gun = (RaidConfig.Gun) weapon;
            var index = TimelessAPI.getCommonGunIndex(gun.item().id()).orElseThrow();
            interval = index.getGunData().getShootInterval(YardGunner.this, gun.fireMode(), getMainHandItem());
            var bullet = index.getBulletData();
            var cache = operator.getCacheProperty();
            Float ammoSpeed = cache == null ? null : cache.getCache(GunProperties.AMMO_SPEED);
            double speed = (ammoSpeed == null ? bullet.getSpeed() : ammoSpeed)
                    * AmmoConfig.GLOBAL_BULLET_SPEED_MODIFIER.get() / 20;
            suppressionAim = new BridgeSuppressionAim(speed, bullet.getGravity(), 1 - bullet.getFriction());
            rounds = Math.min(gun.magazine(), gun.style() == RaidConfig.WeaponStyle.SUPPORT ? 40 : 30);
            volleyTarget = target;
            strafeTowardBridge = true;
            nextRound = GunTime.nowMillis();
            phase = Phase.FIRING;
        }

        private void fireRound(IGunOperator operator) {
            if (!bridgePlayer(volleyTarget) || !canNotice(volleyTarget)) {
                pause(operator);
                return;
            }
            operator.aim(true);
            strafe(volleyTarget.getEyePosition());
            var eye = getEyePosition();
            var target = CombatSight.aimPoint(volleyTarget, eye, level(), YardGunner.this);
            if (!clearSight(eye, target)) target = volleyTarget.getEyePosition();
            if (!clearSight(eye, target)) {
                pause(operator);
                return;
            }
            getLookControl().setLookAt(volleyTarget, 32, 35);
            long now = GunTime.nowMillis();
            if (now < nextRound) return;
            if (!prepareContactShot(volleyTarget, hasLoadedGun(getMainHandItem()))) return;

            Vec3 direction;
            double directChance = Math.min(0.90, BridgeSuppressionAim.directShotChance(distanceTo(volleyTarget))
                    * Craftov.directFireScale());
            if (getRandom().nextFloat() < directChance) {
                if (!clearOfAllies(eye, target)) return;
                direction = target.subtract(eye);
            } else {
                // TaCZ spawns bullets at the midpoint of the shooter's previous and current positions.
                Vec3 muzzle = eye.lerp(new Vec3(xOld, yOld + getEyeHeight(), zOld), 0.5);
                Vec3 targetEye = volleyTarget.getEyePosition();
                double offset = 0.72 + 0.24 * getRandom().nextDouble();
                if (getRandom().nextBoolean()) offset = -offset;
                Vec3 pass = BridgeSuppressionAim.passingPoint(muzzle, targetEye, offset);
                if (!clearPassingShot(muzzle, targetEye, pass)) {
                    pass = BridgeSuppressionAim.passingPoint(muzzle, targetEye, -offset);
                    if (!clearPassingShot(muzzle, targetEye, pass)) return;
                }
                Vec3 motion = getDeltaMovement();
                if (onGround()) motion = motion.multiply(1, 0, 1);
                direction = suppressionAim.direction(muzzle, pass, motion);
            }
            // Carry sub-tick timing forward so automatic fire follows the gun's own interval.
            long shotTime = Math.max(nextRound, now - 49);
            float pitch = GunnerAim.pitch(direction);
            float yaw = GunnerAim.yaw(direction);
            if (!canFireToward(yaw)) return;
            faceShot(pitch, yaw);
            var result = operator.shoot(() -> pitch, () -> yaw, shotTime - operator.getDataHolder().baseTimestamp);
            if (result == ShootResult.SUCCESS) {
                firedAt(volleyTarget);
                swing(InteractionHand.MAIN_HAND);
                needsReload = true;
                nextRound = shotTime + interval;
                if (--rounds == 0) pause(operator);
            } else if (result == ShootResult.COOL_DOWN || result == ShootResult.IS_DRAWING
                    || result == ShootResult.IS_BOLTING) {
                nextRound = now + 1;
            } else if (result == ShootResult.NEED_BOLT) {
                operator.bolt();
                nextRound = now + 1;
            } else {
                if (result == ShootResult.NO_AMMO) needsReload = true;
                pause(operator);
            }
        }

        private boolean clearPassingShot(Vec3 muzzle, Vec3 targetEye, Vec3 pass) {
            return clearSight(muzzle, pass) && clearSight(targetEye, pass) && clearOfAllies(muzzle, pass);
        }

        private void strafe(Vec3 targetEye) {
            var firing = waypoints.get(1);
            var center = Vec3.atBottomCenterOf(firing);
            int towardBridge = Integer.signum(firing.getZ() - post.getZ());
            var near = center.add(0, 0, -0.36 * towardBridge);
            if (!clearSight(near.add(0, getEyeHeight(), 0), targetEye)) near = center;
            var far = center.add(0, 0, 0.16 * towardBridge);
            var step = waypoints.getLast();
            if (!step.equals(firing) && level() instanceof ServerLevel server && RaidEncounters.isWalkable(server, step)) {
                var end = Vec3.atBottomCenterOf(step);
                if (clearSight(end.add(0, getEyeHeight(), 0), targetEye)) far = end;
            }
            Vec3 destination = strafeTowardBridge ? far : near;
            if (distanceToSqr(destination) < 0.19 * 0.19) {
                strafeTowardBridge = !strafeTowardBridge;
                destination = strafeTowardBridge ? far : near;
            }
            getMoveControl().setWantedPosition(destination.x, destination.y, destination.z, 0.9);
        }

        private void pause(IGunOperator operator) {
            operator.aim(false);
            volleyTarget = null;
            phase = Phase.PAUSE;
            deadline = tickCount + getRandom().nextIntBetweenInclusive(20, 40);
        }

        private void returnToCover(IGunOperator operator, boolean afterVolley) {
            operator.aim(false);
            phase = Phase.RETURN;
            nextMove = tickCount;
            coverTicks = afterVolley ? getRandom().nextIntBetweenInclusive(POST_VOLLEY_MIN_COVER, 120)
                    : getRandom().nextIntBetweenInclusive(40, 60);
        }
    }

    private final class CombatGoal extends Goal {
        private static final int STRAFE_TICKS = 20;
        private int nextShot;
        private int shotsInBurst;
        private int nextMove;
        private LivingEntity burstTarget;
        private Path strafePath;
        private int strafeUntil;
        private int nextStrafe;
        private int strafeSide;
        private int nextLob;
        private int lobAt;
        private Vec3 lobTarget;

        CombatGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (isBridgeSentry()) return getTarget() != null && !bridgePlayer(getTarget());
            return tactics != null && (getTarget() != null || trackingContact()
                    || activeGarrisonAlert() != null || acousticContact() != null || reloadUntil != 0);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            nextMove = tickCount;
            shotsInBurst = 0;
            burstTarget = null;
            nextStrafe = tickCount;
            strafeSide = 0;
        }

        @Override
        public void stop() {
            if (weapon instanceof RaidConfig.Gun) IGunOperator.fromLivingEntity(YardGunner.this).aim(false);
            if (isChargingCrossbow()) stopUsingItem();
            lobTarget = null;
            if (getTarget() == null && !trackingContact() && activeGarrisonAlert() == null
                    && acousticContact() == null && reloadUntil == 0) reaction.resetAim();
            if (automaticFire != null) automaticFire.interruptBurst();
            readyPrimaryWeapon();
            strafePath = null;
            getNavigation().stop();
        }

        private boolean isChargingCrossbow() {
            return isUsingItem() && getUsedItemHand() == InteractionHand.MAIN_HAND && getUseItem().is(Items.CROSSBOW);
        }

        private boolean canStrafeAgainst(LivingEntity target) {
            return target instanceof Player && weapon instanceof RaidConfig.Gun && switch (duty) {
                case MERCENARY, WARDEN_ESCORT, SNOW_INNER, SNOW_BREACHER -> true;
                default -> false;
            };
        }

        private void delayStrafe() {
            nextStrafe = tickCount + getRandom().nextIntBetweenInclusive(18, 32);
        }

        private void endStrafe() {
            if (strafePath == null) return;
            getNavigation().stop();
            strafePath = null;
            delayStrafe();
        }

        private void tryStrafe(ServerLevel server, LivingEntity target, Vec3 aim) {
            Vec3 toward = target.position().subtract(position());
            Vec3 side = new Vec3(-toward.z, 0, toward.x).normalize();
            int fallback = strafeSide == 0 ? (getRandom().nextBoolean() ? 1 : -1) : strafeSide;
            strafeSide = GunnerCrossfire.chooseSide(position(), target.position(),
                    nearbyAllyPositions(target), fallback);
            if (tryStrafeSide(server, aim, side.scale(strafeSide))) {
                strafeSide = -strafeSide;
            } else if (!tryStrafeSide(server, aim, side.scale(-strafeSide))) {
                delayStrafe();
            }
        }

        private boolean tryStrafeSide(ServerLevel server, Vec3 aim, Vec3 side) {
            for (int stride = 3; stride >= 2; stride--) {
                BlockPos destination = BlockPos.containing(position().add(side.scale(stride)));
                Vec3 feet = Vec3.atBottomCenterOf(destination);
                if (destination.equals(blockPosition()) || !canMove(feet, true)
                        || !RaidEncounters.isWalkable(server, destination)
                        || !clearSight(feet.add(0, getEyeHeight(), 0), aim)) continue;

                var path = getNavigation().createPath(destination, 0);
                if (isLateralPath(server, path, side) && getNavigation().moveTo(path, 1.25)) {
                    strafePath = path;
                    strafeUntil = tickCount + STRAFE_TICKS;
                    return true;
                }
            }
            return false;
        }

        private boolean isLateralPath(ServerLevel server, Path path, Vec3 side) {
            if (path == null || !path.canReach() || path.getNodeCount() < 2 || path.getNodeCount() > 5) return false;
            double lastProgress = Double.NEGATIVE_INFINITY;
            for (int index = 0; index < path.getNodeCount(); index++) {
                var node = path.getNode(index);
                var pos = node.asBlockPos();
                var center = Vec3.atBottomCenterOf(pos);
                var offset = center.subtract(position());
                double progress = offset.dot(side);
                double drift = Math.abs(offset.x * side.z - offset.z * side.x);
                // Allow for the block grid, but reject routes that detour or change elevation.
                if (pos.getY() != getBlockY() || drift > 1.0 || progress + 0.01 < lastProgress
                        || node.type != PathType.WALKABLE || !canMove(center, true)
                        || !RaidEncounters.isWalkable(server, pos)) return false;
                lastProgress = progress;
            }
            return true;
        }

        private void repositionForShot(LivingEntity target) {
            endStrafe();
            if (tickCount >= nextMove) {
                nextMove = tickCount + 15;
                moveAround(target, false);
            }
            nextShot = tickCount + 4;
        }

        private Boolean fireArrow(CrossbowItem crossbow, ItemStack held, Vec3 aim, LivingEntity target,
                                  boolean tracked) {
            var muzzle = getEyePosition().add(0, CrossbowAim.MUZZLE_OFFSET, 0);
            var movement = tracked ? target.getKnownMovement() : Vec3.ZERO;
            if (target.onGround()) movement = movement.multiply(1, 0, 1);
            var shot = CrossbowAim.solve(muzzle, aim, movement);
            if (shot == null) return false;
            var start = muzzle;
            var velocity = shot.direction().scale(CrossbowAim.SPEED);
            for (int tick = 0; tick < shot.ticks(); tick++) {
                var end = start.add(velocity.scale(Math.min(1, shot.ticks() - tick)));
                if (!clearSight(start, end) || !clearOfAllies(start, end)) return false;
                start = end;
                velocity = CrossbowAim.FLIGHT.nextVelocity(velocity);
            }
            if (!canFireToward(shot.yaw())) return null;
            if (!claimFireSlot(target)) return false;
            // With a target argument vanilla replaces these angles with its mob aim heuristic.
            faceShot(shot.pitch(), shot.yaw());
            crossbow.performShooting(level(), YardGunner.this, InteractionHand.MAIN_HAND, held,
                    CrossbowAim.SPEED, CrossbowAim.INACCURACY, null);
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (bridgePlayer(target)) return;
            LivingEntity candidate = reaction.subject(tickCount);
            boolean noticed = canNotice(candidate);
            boolean visible = noticed && target == candidate;
            boolean occluded = !visible && !isBridgeSentry() && candidate != null
                    && !WarningShots.contactEnded(candidate, level())
                    && reaction.canFireAtLastKnown(candidate, tickCount)
                    && reloadUntil == 0 && !threat.active(tickCount)
                    && !(coverSpot != null && peekSpot != null && trackingContact());
            Vec3 lastKnown = occluded ? reaction.lastPosition(candidate, tickCount) : null;
            if (occluded && lastKnown != null) target = candidate;
            else occluded = false;
            if (isBomber() && lobTnt(noticed)) return;
            ItemStack held = getMainHandItem();
            var operator = weapon instanceof RaidConfig.Gun ? IGunOperator.fromLivingEntity(YardGunner.this) : null;
            if (isChargingCrossbow() && getTicksUsingItem() >= CrossbowItem.getChargeDuration(held, YardGunner.this)) {
                releaseUsingItem();
                nextShot = tickCount + 8;
            }
            double distance = visible ? distanceToSqr(target)
                    : occluded ? distanceToSqr(lastKnown) : Double.POSITIVE_INFINITY;
            boolean firingRange = distance <= tactics.fireRange * tactics.fireRange;
            int minimumRange = isBomber() ? 7 : 4;
            boolean tooClose = distance < minimumRange * minimumRange;
            var noise = acousticContact();
            var alert = activeGarrisonAlert();
            boolean holdingPost = isHoldingPost();
            if (operator != null) {
                operator.aim(reloadUntil == 0 && (firingRange || occluded
                        || !noticed && (alert != null || noise != null || trackingContact())));
            }
            if (!trackingContact() && target == null) {
                coverSpot = null;
                peekSpot = null;
            }
            if (coverSpot != null && peekSpot != null && reloadUntil == 0 && !holdingPost && trackingContact()) {
                if (distanceToSqr(Vec3.atBottomCenterOf(peekSpot)) < 4) {
                    coverSpot = null;
                    peekSpot = null;
                } else if (!hasVisibleContact() && tickCount >= nextPeek
                        && distanceToSqr(Vec3.atBottomCenterOf(coverSpot)) < 9) {
                    nextPeek = tickCount + 30;
                    nextMove = tickCount + 30;
                    navigate(peekSpot, 1.08, true, false);
                }
            }

            if (!visible && !occluded) {
                nextSnowFireball = 0;
                endStrafe();
                if (noticed) {
                    if (holdingPost || trackingContact()) getNavigation().stop();
                    getLookControl().setLookAt(candidate, 32, 35);
                } else if (threat.active(tickCount)) {
                    Vec3 source = threat.source(tickCount);
                    faceThreat(source);
                    if (holdingPost) getNavigation().stop();
                    else respondToThreat(source, threat.urgent(tickCount));
                } else if (alert != null) {
                    respondToGarrisonAlert(alert);
                } else if (noise != null) {
                    investigateNoise(noise);
                } else if (trackingContact()) {
                    getLookControl().setLookAt(lastContact.x, lastContact.y + 1.2, lastContact.z);
                    if (reloadUntil != 0 && coverSpot != null) {
                        if (tickCount >= nextMove && getNavigation().isDone()) {
                            nextMove = tickCount + 15;
                            navigate(coverSpot, 1.18, true, false);
                        }
                    } else if (tickCount >= nextMove) {
                        nextMove = tickCount + 14 + getRandom().nextInt(8);
                        if (distanceToSqr(lastContact) > 5) investigate(lastContact, 1.16);
                    }
                }
                return;
            }

            if (occluded) {
                nextSnowFireball = 0;
                endStrafe();
                getNavigation().stop();
            }
            Vec3 facingPoint = occluded ? lastKnown.add(0, Math.max(0.8, target.getEyeHeight() * 0.75), 0)
                    : target.getEyePosition();
            turnToward(facingPoint, 28.0F, 35.0F);
            if (burstTarget != target) {
                endStrafe();
                burstTarget = target;
                shotsInBurst = 0;
                if (automaticFire != null) automaticFire.interruptBurst();
            }
            boolean aimed = occluded ? reaction.canFireAtLastKnown(target, tickCount)
                    : reaction.aim(target, tickCount, tactics.warmup, tactics.reactionSpeed);
            int approachRange = tactics.preferredRange + 3;
            boolean shouldApproach = distance > approachRange * approachRange;
            boolean strafeInRange = visible && firingRange && !tooClose && !shouldApproach && canStrafeAgainst(target);
            boolean waitingToFire = reloadUntil == 0 && firingRange && !canJoinFire(target, distance);
            if (holdingPost || occluded) getNavigation().stop();
            boolean canStrafe = visible && !occluded && !holdingPost && (strafeInRange && aimed || waitingToFire)
                    && onGround() && reloadUntil == 0 && canMove(position(), true);
            if (strafePath != null && (!canStrafe || tickCount >= strafeUntil
                    || getNavigation().getPath() != strafePath || strafePath.isDone()
                    || !RaidEncounters.isWalkable((ServerLevel) level(), strafePath.getNextNodePos()))) endStrafe();
            if (reloadUntil != 0) return;

            if (visible && !holdingPost && waitingToFire && !tooClose && strafePath == null
                    && tickCount >= nextMove) {
                nextMove = tickCount + 14 + getRandom().nextInt(8);
                Vec3 aim = CombatSight.aimPoint(target, getEyePosition(), level(), YardGunner.this);
                if (!clearSight(getEyePosition(), aim)) aim = target.getEyePosition();
                if (!tryStrafeDeniedSlot((ServerLevel) level(), target, aim)) moveAround(target, false);
            }
            if (visible && !holdingPost && (!waitingToFire || tooClose) && tickCount >= nextMove
                    && (shouldApproach || tooClose)) {
                nextMove = tickCount + 17 + getRandom().nextInt(7);
                Vec3 offset = target.position().subtract(position());
                Vec3 toward = new Vec3(offset.x, 0, offset.z).normalize();
                if (tooClose) {
                    Vec3 point = position().subtract(toward.scale(4));
                    navigate(BlockPos.containing(point), 1.07, true, false);
                } else {
                    double step = Math.min(23, Math.max(5, offset.horizontalDistance() - tactics.preferredRange + 2));
                    Vec3 point = position().add(toward.scale(step));
                    var allies = nearbyAllyPositions(target);
                    if (GunnerCrossfire.crowded(point, target.position(), allies, 28.0, 2.4)) {
                        int side = GunnerCrossfire.chooseSide(position(), target.position(), allies,
                                getRandom().nextBoolean() ? 1 : -1);
                        point = GunnerCrossfire.rotateAround(point, target.position(), 35.0 * side);
                    }
                    investigate(new Vec3(point.x, target.getY(), point.z), 1.13);
                }
            }
            boolean canShootHere = firingRange && !waitingToFire && !(isBomber() && tooClose);
            boolean gunReady = operator != null && canShootHere && hasLoadedGun(held);
            if (!occluded && duty == RaidEncounters.Duty.SNOW_FIREBALL && aimed && canShootHere
                    && distance >= 7 * 7 && Craftov.snowFireballTarget(target) && nextSnowFireball == 0
                    && tickCount >= nextShot) {
                nextSnowFireball = tickCount + 16;
                level().playSound(null, blockPosition(), SoundEvents.CROSSBOW_LOADING_START.value(), SoundSource.HOSTILE, 1, 0.8F);
            }
            boolean contactReady = prepareContactShot(target, gunReady);
            boolean readyToShoot = aimed && canShootHere && tickCount >= nextShot && contactReady;
            boolean startStrafe = canStrafe && strafePath == null && tickCount >= nextStrafe
                    && getNavigation().isDone();
            if (!readyToShoot && !startStrafe && strafePath == null) return;

            Vec3 eye = getEyePosition();
            Vec3 aim;
            if (occluded) {
                aim = lastKnown.add(0, Math.max(0.8, target.getEyeHeight() * 0.75), 0);
            } else {
                aim = CombatSight.aimPoint(target, eye, level(), YardGunner.this);
                if (!clearSight(eye, aim)) aim = target.getEyePosition();
            }
            boolean canTrySuppression = duty.snow() && automaticFire != null;
            if (visible && (!clearSight(eye, aim) || !canTrySuppression && !clearOfAllies(eye, aim))) {
                if (readyToShoot && !holdingPost) repositionForShot(target);
                else endStrafe();
                if (startStrafe) delayStrafe();
                return;
            }
            if (startStrafe && level() instanceof ServerLevel server) tryStrafe(server, target, aim);
            if (!readyToShoot) return;
            if (!canFireToward(GunnerAim.yaw(aim.subtract(eye)))) return;

            if (held.getItem() instanceof CrossbowItem crossbow) {
                if (duty == RaidEncounters.Duty.SNOW_FIREBALL) {
                    if (!occluded) fireSnowFireball(target, aim);
                    return;
                }
                if (!CrossbowItem.isCharged(held)) {
                    if (!isUsingItem()) startUsingItem(InteractionHand.MAIN_HAND);
                    return;
                }
                Boolean arrow = fireArrow(crossbow, held, aim, target, visible);
                if (arrow == null) return;
                if (!arrow) {
                    if (visible && !holdingPost) repositionForShot(target);
                    return;
                }
                firedAt(target);
                swing(InteractionHand.MAIN_HAND);
                nextShot = tickCount + tactics.shotInterval;
                return;
            }
            if (operator == null) return;
            if (automaticFire != null && weapon instanceof RaidConfig.Gun gun) {
                fireAutomaticMagazine(operator, gun, target, aim, holdingPost, Math.sqrt(distance));
                return;
            }

            Vec3 offset = aim.subtract(eye);
            float pitch = GunnerAim.pitch(offset);
            float yaw = GunnerAim.yaw(offset);
            float pitchError = (getRandom().nextFloat() - 0.5F) * tactics.spread;
            float yawError = (getRandom().nextFloat() - 0.5F) * tactics.spread;
            float shotPitch = pitch + pitchError;
            float shotYaw = yaw + yawError;
            if (!canFireToward(shotYaw)) return;
            if (!claimFireSlot(target)) return;
            faceShot(shotPitch, shotYaw);
            ShootResult result = operator.shoot(() -> shotPitch, () -> shotYaw);
            if (result == ShootResult.SUCCESS) {
                firedAt(target);
                swing(InteractionHand.MAIN_HAND);
                if (++shotsInBurst == tactics.burst) {
                    shotsInBurst = 0;
                    nextShot = tickCount + tactics.shotInterval + 12 + getRandom().nextInt(6);
                    if (!holdingPost && distance >= 16 && !strafeInRange) {
                        moveAround(target, false);
                        nextMove = tickCount + 13;
                    }
                } else {
                    nextShot = tickCount + tactics.shotInterval;
                }
            } else if (result == ShootResult.NO_AMMO) {
                startReload(target, tactics.reload, holdingPost);
            } else if (result == ShootResult.NEED_BOLT) {
                operator.bolt();
                nextShot = tickCount + 4;
            }
        }

        private void fireSnowFireball(LivingEntity target, Vec3 aim) {
            if (nextSnowFireball == 0 || tickCount < nextSnowFireball) return;
            nextSnowFireball = 0;
            if (distanceToSqr(target) < 7 * 7 || !Craftov.snowFireballTarget(target) || !claimFireSlot(target)) return;
            if (RaidExplosives.launchSnowFireball(YardGunner.this, aim)) {
                firedAt(target);
                swing(InteractionHand.MAIN_HAND);
                nextShot = tickCount + getRandom().nextIntBetweenInclusive(44, 64);
            }
        }

        private void respondToGarrisonAlert(GarrisonAlert alert) {
            var point = alert.point();
            getLookControl().setLookAt(point.x, point.y + 1.2, point.z, 40, 35);
            boolean moving = alert.scout() ? distanceToSqr(point) > 5 : returningFromGunfire();
            if (!moving) {
                getNavigation().stop();
            } else if (tickCount >= nextMove) {
                nextMove = tickCount + 12;
                if (alert.scout()) scoutGunfire(point);
                else navigate(post, 0.9, false, false);
            }
        }

        private void investigateNoise(GunnerHearing.Contact noise) {
            Vec3 point = noise.point();
            getLookControl().setLookAt(point.x, point.y + 1.2, point.z, 40, 35);
            if (!noise.investigate() || distanceToSqr(point) <= 5) {
                getNavigation().stop();
            } else if (tickCount >= nextMove) {
                nextMove = tickCount + 12;
                investigate(point, 1.26);
            }
        }

        private void fireAutomaticMagazine(IGunOperator operator, RaidConfig.Gun gun, LivingEntity target, Vec3 aim,
                                           boolean holdingPost, double distance) {
            long now = GunTime.nowMillis();
            if (!automaticFire.ready(now)) return;
            var index = TimelessAPI.getCommonGunIndex(gun.item().id()).orElseThrow();
            var data = index.getGunData();
            long interval = data.getShootInterval(YardGunner.this, gun.fireMode(), getMainHandItem());
            int legacyRpm = data.getRoundsPerMinute(gun.legacyFireMode());
            long legacyInterval = interval * data.getRoundsPerMinute(gun.fireMode()) / legacyRpm;
            var burst = automaticBurst(gun, index);
            double budget = legacyDamageRatio(index, gun, distance);
            if (duty.snow()) {
                budget *= switch (gun.item().id().getPath()) {
                    case "hk_mp5a5" -> 0.83;
                    case "mk18" -> 0.76;
                    case "qbz_191" -> 0.94;
                    case "pkm" -> 0.86;
                    default -> 1.0;
                };
            }
            var plan = GunnerFire.magazinePlan(gun.magazine(), interval, burst, legacyInterval, tactics.shotInterval,
                    tactics.burst, tactics.reload, budget);
            double directScale = Craftov.directFireScale();
            double share = plan.directShare();
            int directLimit = plan.directLimit();
            if (duty.snow()) {
                boolean support = duty == RaidEncounters.Duty.SNOW_STAIR || duty == RaidEncounters.Duty.SNOW_LAB_SUPPORT;
                double farShare = Math.min(share, support ? 0.16 : 0.25);
                share = GunnerFire.scaledDirectShare(
                        GunnerFire.snowDirectShare(distance, farShare, support ? 0.55 : 0.60), directScale);
                directLimit = GunnerFire.snowDirectLimit(interval, tactics.burst, share);
            } else {
                share = GunnerFire.scaledDirectShare(share, directScale);
                directLimit = GunnerFire.directLimitFor(interval, tactics.burst, share);
            }
            var result = fireAutomatic(operator, index, target, aim, now, interval, burst, share, directLimit);
            if (result == ShootResult.NO_AMMO) {
                startReload(target, plan.reloadTicks(), holdingPost);
            } else if (result == null && !holdingPost && strafePath == null && tickCount >= nextMove) {
                nextMove = tickCount + 15;
                moveAround(target, false);
            }
        }

        private void startReload(LivingEntity target, int ticks, boolean holdingPost) {
            endStrafe();
            reloadUntil = tickCount + ticks;
            nextShot = reloadUntil + 3;
            shotsInBurst = 0;
            if (automaticFire != null) automaticFire.interruptBurst();
            if (!holdingPost && !moveToReloadCover(target)) moveAround(target, true);
        }

        private boolean tryStrafeDeniedSlot(ServerLevel server, LivingEntity target, Vec3 aim) {
            Vec3 toward = target.position().subtract(position());
            Vec3 side = new Vec3(-toward.z, 0, toward.x).normalize();
            int fallback = getRandom().nextBoolean() ? 1 : -1;
            int chosen = GunnerCrossfire.chooseSide(position(), target.position(),
                    nearbyAllyPositions(target), fallback);
            if (tryStrafeSide(server, aim, side.scale(chosen))) {
                strafeSide = -chosen;
                return true;
            }
            if (tryStrafeSide(server, aim, side.scale(-chosen))) {
                strafeSide = chosen;
                return true;
            }
            return false;
        }

        private boolean lobTnt(boolean visible) {
            if (lobTarget != null) {
                getLookControl().setLookAt(lobTarget.x, lobTarget.y + 3, lobTarget.z);
                if (!visible && tickCount < lobAt) return true;
                if (!visible) {
                    var arc = RaidExplosives.lob(YardGunner.this, lobTarget);
                    if (arc != null && RaidExplosives.launchTnt(YardGunner.this, arc.velocity(), arc.fuse())) {
                        reaction.fired(tickCount);
                        swing(InteractionHand.MAIN_HAND);
                        nextLob = tickCount + 110;
                    }
                }
                lobTarget = null;
                readyPrimaryWeapon();
                nextShot = Math.max(nextShot, tickCount + tactics.warmup);
                return true;
            }
            if (visible || tickCount < nextLob || !trackingContact() || acousticContact() != null
                    || !inventory.getItem(BOMBER_WEAPON_SLOT).is(Items.CROSSBOW)
                    || clearSight(getEyePosition(), lastContact.add(0, 1, 0))) return false;
            nextLob = tickCount + 20;
            if (RaidExplosives.lob(YardGunner.this, lastContact) == null) return false;
            getNavigation().stop();
            IGunOperator.fromLivingEntity(YardGunner.this).aim(false);
            swapBomberWeapons();
            level().playSound(null, blockPosition(), SoundEvents.CROSSBOW_LOADING_START.value(),
                    SoundSource.HOSTILE, 0.8F, 0.8F);
            lobTarget = lastContact;
            lobAt = tickCount + 22;
            return true;
        }
    }
}
