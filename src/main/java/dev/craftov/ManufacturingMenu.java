package dev.craftov;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class ManufacturingMenu extends AbstractContainerMenu {
    private static final int TOP = 54;
    private static final int FIRST_RECIPE = 9;
    private static final int PAGE_SIZE = 36;
    private static final int BREWING = 0;
    private static final int GUNSMITH = 2;
    private static final int STARTER = 4;
    private static final int HELP = 8;
    private static final int BACK = 45;
    private static final int NEXT = 53;

    private final SimpleContainer display = new SimpleContainer(TOP);
    private final ServerPlayer viewer;
    private final RaidServer game;
    private final Manufacturing manufacturing;
    private final Manufacturing.Station station;
    private final List<Manufacturing.Recipe> recipes;
    private final int page;
    private MenuState rendered;

    private record MenuState(int learned, boolean brewing, boolean gunsmith, int fuel,
                             boolean starter, List<Boolean> availability) {}

    ManufacturingMenu(int id, Inventory inventory, ServerPlayer viewer, RaidServer game,
                      Manufacturing manufacturing, Manufacturing.Station station, int page) {
        super(MenuType.GENERIC_9x6, id);
        this.viewer = viewer;
        this.game = game;
        this.manufacturing = manufacturing;
        this.station = station;
        this.page = page;
        recipes = manufacturing.recipes().stream()
                .filter(recipe -> station == Manufacturing.Station.INDEX || recipe.station() == station).toList();
        for (int slot = 0; slot < TOP; slot++) {
            addSlot(new Slot(display, slot, 8 + slot % 9 * 18, 18 + slot / 9 * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }
            });
        }
        for (int slot = 0; slot < 27; slot++) {
            addSlot(new Slot(inventory, slot + 9, 8 + slot % 9 * 18, 140 + slot / 9 * 18));
        }
        for (int slot = 0; slot < 9; slot++) {
            addSlot(new Slot(inventory, slot, 8 + slot * 18, 198));
        }
        refresh();
    }

    private void refresh() {
        TeamData team = game.team();
        int learned = (int) recipes.stream().filter(recipe -> team.learnedRecipes.contains(recipe.id())).count();
        var state = new MenuState(learned, team.brewingInstalled, team.gunsmithInstalled,
                team.brewingFuel, manufacturing.canClaimStarter(team),
                recipes.stream().map(recipe -> recipe.available(team)).toList());
        if (state.equals(rendered)) return;
        rendered = state;
        if (station == Manufacturing.Station.INDEX) {
            display.setItem(BREWING, label(Items.BREWING_STAND, Manufacturing.Station.BREWING.title(),
                    line(team.brewingInstalled ? "station_ready" : "brewing_offer", Manufacturing.BREWING_PRICE)));
            display.setItem(GUNSMITH, label(Items.SMITHING_TABLE, Manufacturing.Station.GUNSMITH.title(),
                    line(team.gunsmithInstalled ? "station_ready" : "gunsmith_offer", Manufacturing.GUNSMITH_PRICE)));
            display.setItem(STARTER, state.starter ? label(Items.CHEST, line("starter_pickup")) : ItemStack.EMPTY);
            display.setItem(HELP, label(Items.KNOWLEDGE_BOOK, line("progress", state.learned(), recipes.size()),
                    line("register_hint"), line("workbench_hint")));
        } else if (station == Manufacturing.Station.BREWING) {
            display.setItem(HELP, label(Items.BLAZE_POWDER, line("fuel_status", team.brewingFuel), line("fuel_hint")));
        } else {
            display.setItem(HELP, label(Items.PAPER, line("craft_hint")));
        }
        display.setItem(BACK, page > 0 ? label(Items.ARROW, line("back")) : ItemStack.EMPTY);
        display.setItem(NEXT, (page + 1) * PAGE_SIZE < recipes.size()
                ? label(Items.ARROW, line("next")) : ItemStack.EMPTY);
        for (int index = 0; index < PAGE_SIZE && page * PAGE_SIZE + index < recipes.size(); index++) {
            display.setItem(FIRST_RECIPE + index, icon(team, recipes.get(page * PAGE_SIZE + index)));
        }
    }

    private ItemStack icon(TeamData team, Manufacturing.Recipe recipe) {
        var stack = recipe.output().create();
        var details = new ArrayList<Component>();
        boolean learned = team.learnedRecipes.contains(recipe.id());
        details.add(line(learned ? "learned" : "locked"));
        details.add(line("book.station", recipe.station().title()));
        if (!recipe.station().installed(team)) details.add(line("station_missing"));
        if (!recipe.available(team)) details.add(line("milestone", QuestBook.title(recipe.requires())));
        if (!learned) {
            details.add(recipe.source().hint());
            if (recipe.fieldPrice() > 0) details.add(line("field_book", recipe.fieldPrice()));
            if (recipe.basePrice() > 0) details.add(line("base_book", recipe.basePrice()));
        }
        details.add(line("output_count", recipe.output().count()));
        for (var input : recipe.inputs()) {
            details.add(line("ingredient", input.count(), input.displayName()));
            if (input.id().equals(Craftov.id("refined_alloy"))) details.add(line("source.refined_alloy"));
            if (input.id().equals(Craftov.id("heat_catalyst"))) details.add(line("source.heat_catalyst"));
        }
        if (station != Manufacturing.Station.INDEX && learned) details.add(line("craft_hint"));
        stack.limitSize(stack.getMaxStackSize());
        BaseMenu.decorate(stack, details.toArray(Component[]::new));
        return stack;
    }

    private static ItemStack label(Item item, Component title, Component... details) {
        var stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, title.copy().withStyle(style -> style.withItalic(false)));
        BaseMenu.decorate(stack, details);
        return stack;
    }

    private static Component line(String key, Object... args) {
        return Component.translatable("manufacturing.craftov." + key, args);
    }

    @Override
    public boolean stillValid(Player player) {
        return player == viewer && game.validMenu(viewer, manufacturing.position(station))
                && station.installed(game.team());
    }

    @Override
    public void broadcastChanges() {
        if (stillValid(viewer)) refresh();
        super.broadcastChanges();
    }

    @Override
    public void clicked(int slot, int button, ClickType click, Player player) {
        if (!stillValid(player)) return;
        if (slot < 0 || slot >= TOP) {
            super.clicked(slot, button, click, player);
            return;
        }
        if (click != ClickType.PICKUP || button != 0 || !getCarried().isEmpty()) return;
        if (slot == BACK && page > 0) {
            game.openManufacturing(viewer, station, page - 1);
        } else if (slot == NEXT && (page + 1) * PAGE_SIZE < recipes.size()) {
            game.openManufacturing(viewer, station, page + 1);
        } else if (slot >= FIRST_RECIPE && slot < FIRST_RECIPE + PAGE_SIZE) {
            int index = page * PAGE_SIZE + slot - FIRST_RECIPE;
            if (index >= recipes.size()) return;
            var recipe = recipes.get(index);
            if (station == Manufacturing.Station.INDEX) manufacturing.buyBook(viewer, game.team(), recipe);
            else manufacturing.craft(viewer, game.team(), station, recipe);
        } else if (station == Manufacturing.Station.INDEX) {
            switch (slot) {
                case BREWING -> manufacturing.install(viewer, game.team(), Manufacturing.Station.BREWING);
                case GUNSMITH -> manufacturing.install(viewer, game.team(), Manufacturing.Station.GUNSMITH);
                case STARTER -> manufacturing.claimStarter(viewer, game.team());
                default -> { }
            }
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }
}
