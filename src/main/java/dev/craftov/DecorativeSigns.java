package dev.craftov;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

final class DecorativeSigns {
    private static final ResourceLocation FONT = ResourceLocation.withDefaultNamespace("alt");
    private static final String ORIGINAL_TEXT = "craftov:original_sign_text";
    private static final String PREVIOUS_TITLE = "craftov:previous_sign_title";
    private static final String FRONT = "front_text";
    private static final String BACK = "back_text";
    private static final String[] SHORT_WORDS = {"vel", "tor", "kes", "nor", "vek", "rai", "sul", "mer"};
    private static final String[] WORDS = {"dara", "ven", "tala", "vosh", "mera", "orin", "sai", "tera"};

    static final StructureProcessor PROCESSOR = new StructureProcessor() {
        @Override
        public StructureTemplate.StructureBlockInfo process(LevelReader world, BlockPos origin, BlockPos reference,
                StructureTemplate.StructureBlockInfo local, StructureTemplate.StructureBlockInfo placed,
                StructurePlaceSettings placement, StructureTemplate template) {
            if (!(placed.state().getBlock() instanceof SignBlock) || placed.nbt() == null
                    || placed.nbt().getBoolean("craftov:preserve_sign_text")) return placed;
            var data = placed.nbt().copy();
            decorateSide(data, FRONT, world.registryAccess());
            decorateSide(data, BACK, world.registryAccess());
            return new StructureTemplate.StructureBlockInfo(placed.pos(), placed.state(), data);
        }

        @Override
        protected StructureProcessorType<?> getType() { return StructureProcessorType.NOP; }
    };

    private DecorativeSigns() {}

    static void migrateBase(ServerLevel level, RaidConfig.Base base, TeamData team) {
        if (BaseLayout.redesigned(base)) {
            updateRedesignedBase(level, base);
            return;
        }
        if (team.baseSignsMigrated) return;
        var template = level.getStructureManager().get(base.structure()).orElseThrow();
        migrate(level, template.getBoundingBox(new StructurePlaceSettings(), base.origin()));
        if (team.storageGalleryColumns > 0) {
            migrate(level, BaseStorage.galleryBounds(base, team.storageGalleryColumns));
        }
        team.baseSignsMigrated = true;
        team.setDirty();
    }

    private static void updateRedesignedBase(ServerLevel level, RaidConfig.Base base) {
        var template = level.getStructureManager().get(base.structure()).orElseThrow();
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        for (var entry : template.filterBlocks(base.origin(), new StructurePlaceSettings(), Blocks.OAK_WALL_SIGN)) {
            var data = entry.nbt();
            if (data == null || !data.contains(PREVIOUS_TITLE)
                    || !(level.getBlockEntity(entry.pos()) instanceof SignBlockEntity sign)
                    || !sign.isWaxed() || sign.getBlockState() != entry.state()) continue;
            var front = sign.getFrontText();
            var previous = new SignText().setMessage(1, Component.translatable(data.getString(PREVIOUS_TITLE)));
            if (!Arrays.equals(front.getMessages(false), previous.getMessages(false))
                    || !Arrays.equals(front.getMessages(true), previous.getMessages(true))) continue;
            SignText.DIRECT_CODEC.parse(ops, data.getCompound(FRONT)).result().ifPresent(text ->
                    sign.setText(text.setColor(front.getColor()).setHasGlowingText(front.hasGlowingText()), true));
        }
    }

    private static void migrate(ServerLevel level, BoundingBox bounds) {
        var registries = level.registryAccess();
        for (var pos : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ())) {
            if (!(level.getBlockEntity(pos) instanceof SignBlockEntity sign)) continue;
            var front = decorate(sign.getFrontText(), registries);
            var back = decorate(sign.getBackText(), registries);
            if (front == sign.getFrontText() && back == sign.getBackText()) continue;
            var persistent = sign.getPersistentData();
            if (!persistent.contains(ORIGINAL_TEXT)) {
                var saved = sign.saveCustomOnly(registries);
                var original = new CompoundTag();
                original.put(FRONT, saved.getCompound(FRONT));
                original.put(BACK, saved.getCompound(BACK));
                persistent.put(ORIGINAL_TEXT, original);
            }
            sign.setText(front, true);
            sign.setText(back, false);
        }
    }

    private static void decorateSide(CompoundTag data, String side, HolderLookup.Provider registries) {
        if (!data.contains(side)) return;
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        SignText.DIRECT_CODEC.parse(ops, data.getCompound(side)).result().ifPresent(text ->
                SignText.DIRECT_CODEC.encodeStart(ops, decorate(text, registries)).result()
                        .ifPresent(encoded -> data.put(side, encoded)));
    }

    private static SignText decorate(SignText text, HolderLookup.Provider registries) {
        for (int line = 0; line < SignText.LINES; line++) {
            var original = text.getMessage(line, false);
            var filtered = text.getMessage(line, true);
            var inscription = decorate(original, registries);
            var filteredInscription = original.equals(filtered) ? inscription : decorate(filtered, registries);
            if (inscription != original || filteredInscription != filtered) {
                text = text.setMessage(line, inscription, filteredInscription);
            }
        }
        return text;
    }

    private static Component decorate(Component text, HolderLookup.Provider registries) {
        if (text.getStyle().getFont().equals(FONT) || text.getString().isBlank()) return text;
        // Seed from the serialized component so repeated signs match across languages.
        var random = RandomSource.create(Component.Serializer.toJson(text, registries).hashCode());
        String inscription = SHORT_WORDS[random.nextInt(SHORT_WORDS.length)] + " " + WORDS[random.nextInt(WORDS.length)];
        return Component.literal(inscription).setStyle(text.getStyle().withFont(FONT));
    }
}
