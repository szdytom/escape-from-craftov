package dev.craftovweight;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.io.IOException;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

record WeightRules(Tier burdened, Tier overloaded, int immobileAtGrams, Weights items,
                   Weights guns, Weights ammo, Weights attachments, double hungerExhaustionPerBlock)
        implements CustomPacketPayload {
    private static final ResourceLocation FILE = CraftovWeight.id("weight_rules.json");
    private static final Codec<Integer> GRAMS = Codec.DOUBLE.comapFlatMap(value ->
            value >= 0 && value <= Integer.MAX_VALUE && value == Math.rint(value)
                    ? DataResult.success(value.intValue()) : DataResult.error(() -> "Invalid gram value: " + value),
            Integer::doubleValue);

    enum Stage { NORMAL, BURDENED, OVERLOADED, IMMOBILE }

    record Thresholds(long burdened, long overloaded, long immobile) {
        Stage stage(long grams) {
            if (grams >= immobile) return Stage.IMMOBILE;
            if (grams >= overloaded) return Stage.OVERLOADED;
            return grams >= burdened ? Stage.BURDENED : Stage.NORMAL;
        }
    }

    record Tier(int atGrams, double speed, double jump, boolean sprint) {
        private static final Codec<Double> MULTIPLIER = Codec.DOUBLE.validate(value -> value >= 0 && value <= 1
                ? DataResult.success(value) : DataResult.error(() -> "Expected a multiplier in [0, 1]: " + value));
        private static final Codec<Tier> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                GRAMS.fieldOf("at_grams").forGetter(Tier::atGrams),
                MULTIPLIER.fieldOf("speed_multiplier").forGetter(Tier::speed),
                MULTIPLIER.fieldOf("jump_multiplier").forGetter(Tier::jump),
                Codec.BOOL.fieldOf("sprint").forGetter(Tier::sprint)
        ).apply(instance, Tier::new));
    }

    record Weights(int defaultGrams, Map<ResourceLocation, Integer> byId) {
        private static final Codec<Weights> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                GRAMS.fieldOf("default_grams").forGetter(Weights::defaultGrams),
                Codec.unboundedMap(ResourceLocation.CODEC, GRAMS).optionalFieldOf("by_id", Map.of())
                        .forGetter(Weights::byId)
        ).apply(instance, Weights::new));

        int grams(ResourceLocation id) {
            return byId.getOrDefault(id, defaultGrams);
        }
    }

    private static final Tier NORMAL = new Tier(0, 1, 1, true);
    private static final Tier IMMOBILE = new Tier(0, 0, 0, false);
    private static final Type<WeightRules> TYPE = new Type<>(CraftovWeight.id("weight_rules"));
    private static final Codec<WeightRules> CODEC = RecordCodecBuilder.<WeightRules>create(instance -> instance.group(
            Tier.CODEC.fieldOf("burdened").forGetter(WeightRules::burdened),
            Tier.CODEC.fieldOf("overloaded").forGetter(WeightRules::overloaded),
            GRAMS.fieldOf("immobile_at_grams").forGetter(WeightRules::immobileAtGrams),
            Weights.CODEC.fieldOf("items").forGetter(WeightRules::items),
            Weights.CODEC.fieldOf("guns").forGetter(WeightRules::guns),
            Weights.CODEC.fieldOf("ammo").forGetter(WeightRules::ammo),
            Weights.CODEC.fieldOf("attachments").forGetter(WeightRules::attachments),
            Tier.MULTIPLIER.optionalFieldOf("hunger_exhaustion_per_block", 0.08)
                    .forGetter(WeightRules::hungerExhaustionPerBlock)
    ).apply(instance, WeightRules::new)).validate(WeightRules::validate);
    private static final StreamCodec<ByteBuf, WeightRules> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    static WeightRules load(MinecraftServer server) throws IOException {
        var resource = server.getResourceManager().getResource(FILE)
                .orElseThrow(() -> new IOException("Missing " + FILE));
        try (var reader = resource.openAsReader()) {
            return CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader))
                    .getOrThrow(message -> new IOException(FILE + ": " + message));
        }
    }

    private DataResult<WeightRules> validate() {
        if (burdened.atGrams <= 0 || burdened.atGrams >= overloaded.atGrams || overloaded.atGrams >= immobileAtGrams) {
            return DataResult.error(() -> "Require 0 < burdened.at_grams < overloaded.at_grams < immobile_at_grams");
        }
        if (burdened.speed <= 0 || overloaded.speed <= 0 || overloaded.speed > burdened.speed
                || overloaded.jump > burdened.jump || (overloaded.sprint && !burdened.sprint)) {
            return DataResult.error(() -> "Walking speed must stay positive before immobilization, "
                    + "and speed, jump and sprint ability must not increase with weight");
        }
        return DataResult.success(this);
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, STREAM_CODEC, (rules, context) -> WeightClient.setRules(rules));
    }

    @Override
    public Type<WeightRules> type() {
        return TYPE;
    }

    void sendTo(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, this);
    }

    Thresholds thresholds(Player player) {
        double capacity = player.getAttributeValue(WeightContent.CARRY_CAPACITY);
        long first = scaleThreshold(burdened.atGrams, capacity);
        long second = Math.max(first + 1, scaleThreshold(overloaded.atGrams, capacity));
        long last = Math.max(second + 1, scaleThreshold(immobileAtGrams, capacity));
        return new Thresholds(first, second, last);
    }

    private static long scaleThreshold(int grams, double capacity) {
        // A multiplier such as 1.10 can leave a whole-gram threshold one floating-point step above its integer.
        return (long) Math.ceil(Math.nextDown(grams * capacity));
    }

    Tier tier(Stage stage) {
        return switch (stage) {
            case NORMAL -> NORMAL;
            case BURDENED -> burdened;
            case OVERLOADED -> overloaded;
            case IMMOBILE -> IMMOBILE;
        };
    }

    long carriedGrams(Player player) {
        var inventory = player.getInventory();
        long grams = stackGrams(player.containerMenu.getCarried());
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            grams = add(grams, stackGrams(inventory.getItem(slot)));
        }
        for (var source : CraftovWeight.equipmentSources()) {
            grams = add(grams, contentsGrams(source.apply(player)));
        }
        return grams;
    }

    long stackGrams(ItemStack stack) {
        return stack.isEmpty() ? 0 : stackGrams(unitGrams(stack), stack.getCount());
    }

    long unitGrams(ItemStack stack) {
        long grams = items.grams(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (ModList.get().isLoaded("tacz")) grams = TaczWeights.unitGrams(this, stack, grams);
        var container = stack.get(DataComponents.CONTAINER);
        if (container != null) grams = add(grams, contentsGrams(container.nonEmptyItems()));
        var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) grams = add(grams, contentsGrams(bundle.items()));
        var projectiles = stack.get(DataComponents.CHARGED_PROJECTILES);
        if (projectiles != null) grams = add(grams, contentsGrams(projectiles.getItems()));
        return grams;
    }

    private long contentsGrams(Iterable<ItemStack> contents) {
        long grams = 0;
        for (var stack : contents) grams = add(grams, stackGrams(stack));
        return grams;
    }

    // Stacked commands or modded storage can multiply nested contents beyond a long.
    private static long add(long left, long right) {
        return left > Long.MAX_VALUE - right ? Long.MAX_VALUE : left + right;
    }

    static long stackGrams(long grams, int count) {
        return grams > Long.MAX_VALUE / count ? Long.MAX_VALUE : grams * count;
    }
}
