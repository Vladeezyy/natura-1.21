package com.progwml6.natura.gametest;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import com.progwml6.natura.Natura;
import com.progwml6.natura.common.NaturaBlocks;
import com.progwml6.natura.common.block.RedwoodLeavesBlock;
import com.progwml6.natura.library.NaturaWood;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * In-game checks of the port against the 1.12 behaviour (numbers from the 1.12 source), run headless with
 * {@code ./gradlew runGameTestServer}.
 */
public final class NaturaGameTests {
    private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();
    private static final String STRUCTURE = Natura.MODID + ":gametest_area";

    static {
        TESTS.put("every_block_has_loot", NaturaGameTests::everyBlockHasLoot);
        TESTS.put("strength", NaturaGameTests::strength);
        TESTS.put("flammability", NaturaGameTests::flammability);
        TESTS.put("leaves_sapling_chance", NaturaGameTests::leavesSaplingChance);
        TESTS.put("bookshelf_drops_books", NaturaGameTests::bookshelfDrops);
        TESTS.put("redwood_leaves_decay", NaturaGameTests::redwoodLeavesDecay);
        TESTS.put("fusewood_explodes", NaturaGameTests::fusewoodExplodes);
        TESTS.put("recipes", NaturaGameTests::recipes);
        TESTS.put("every_recipe_crafts", NaturaGameTests::everyRecipeCrafts);
        TESTS.put("workbench_menu", NaturaGameTests::workbenchMenu);
        TESTS.put("crops", NaturaGameTests::crops);
        TESTS.put("grown_crops_do_not_tick", NaturaGameTests::grownCropsDoNotTick);
        TESTS.put("berry_bushes", NaturaGameTests::berryBushes);
        TESTS.put("saguaro", NaturaGameTests::saguaro);
        TESTS.put("food", NaturaGameTests::food);
        TESTS.put("seed_bag", NaturaGameTests::seedBag);
        TESTS.put("plants_on_colored_grass", NaturaGameTests::coloredGrass);
        TESTS.put("tempt", NaturaGameTests::tempt);
        TESTS.put("heat_sand_and_glass", NaturaGameTests::heatSandAndGlass);
        TESTS.put("glowshrooms", NaturaGameTests::glowshrooms);
        TESTS.put("respawn_obelisk", NaturaGameTests::obelisk);
        TESTS.put("netherrack_furnace", NaturaGameTests::furnace);
        TESTS.put("blaze_rails_and_hopper", NaturaGameTests::railsAndHopper);
        TESTS.put("blaze_rail_carts", NaturaGameTests::railCarts);
        TESTS.put("clouds", NaturaGameTests::clouds);
        TESTS.put("tools", NaturaGameTests::tools);
        TESTS.put("kama", NaturaGameTests::kama);
        TESTS.put("flint_and_blaze", NaturaGameTests::flintAndBlaze);
        TESTS.put("imp_armor", NaturaGameTests::impArmor);
        TESTS.put("mob_stats", NaturaGameTests::mobStats);
        TESTS.put("spawn_eggs", NaturaGameTests::spawnEggs);
        TESTS.put("heatscar_babies", NaturaGameTests::heatscarBabies);
        TESTS.put("nitro_creeper", NaturaGameTests::nitroCreeper);
        TESTS.put("imp_breeding", NaturaGameTests::impBreeding);
        TESTS.put("mob_spawns", NaturaGameTests::mobSpawns);
        TESTS.put("worldgen_features", NaturaGameTests::worldgenFeatures);
        TESTS.put("worldgen_veins", NaturaGameTests::worldgenVeins);
        TESTS.put("worldgen_berry_bushes", NaturaGameTests::worldgenBushes);
    }

    /** Public: Fabric makes an instance of the fabric-gametest entrypoint. */
    public NaturaGameTests() {}

    /** The trees: every one in a batch of its own (26.x: its own test environment), the bigger ones reach into the neighbouring test areas. */
    public static final List<String> TREES = List.of("maple", "silverbell", "amaranth", "tiger", "willow", "eucalyptus", "hopseed", "sakura", "redwood",
            "ghostwood", "fusewood", "darkwood", "bloodwood");

    /** The tests by name (the trees are "tree_<name>"); the loaders register them (26.x: a test function registry and test instances). */
    public static Map<String, Consumer<GameTestHelper>> tests() {
        Map<String, Consumer<GameTestHelper>> all = new LinkedHashMap<>(TESTS);
        for (String tree : TREES) {
            all.put("tree_" + tree, helper -> saplingGrows(helper, tree));
        }
        return java.util.Collections.unmodifiableMap(all);
    }

    /** The test's batch: the trees each their own one, the others "default". */
    public static String batch(String name) {
        return name.startsWith("tree_") ? name : "default";
    }

    /** The structure every test runs in. */
    public static net.minecraft.resources.Identifier structure() {
        return net.minecraft.resources.Identifier.parse(STRUCTURE);
    }

    /** Runs one test by name (the Fabric @GameTest methods). */
    public static void run(String name, GameTestHelper helper) {
        tests().get(name).accept(helper);
    }

    // --- helpers --------------------------------------------------------------------------------------------------

    /** A survival mock player that can open menus. */
    static ServerPlayer player(GameTestHelper helper) {
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "test-player"), false);
        // a subclass: NeoForge 26.x config sync skips those (a plain ServerPlayer without a configuration phase crashes it)
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {};
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        com.progwml6.natura.platform.Services.PLATFORM.configureMockConnection(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 1, 2)));
        player.snapTo(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(Natura.MODID, id));
    }

    private static List<ItemStack> drops(GameTestHelper helper, BlockState state, ItemStack tool) {
        LootParams.Builder params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .withParameter(LootContextParams.TOOL, tool);
        return state.getDrops(params);
    }

    private static ItemStack enchanted(GameTestHelper helper, ItemStack stack, net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key, int level) {
        var holder = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        stack.enchant(holder, level);
        return stack;
    }

    // --- tests ----------------------------------------------------------------------------------------------------

    private static void everyBlockHasLoot(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        for (var holder : NaturaBlocks.BLOCKS.getEntries()) {
            Block block = holder.get();
            LootTable table = block.getLootTable().map(key -> helper.getLevel().getServer().reloadableRegistries().getLootTable(key)).orElse(LootTable.EMPTY);
            if (table == LootTable.EMPTY) {
                missing.add(holder.getId().getPath());
            }
        }
        helper.assertTrue(missing.isEmpty(), "no loot table: " + missing);
        helper.succeed();
    }

    /** 1.12 effective numbers: hardness / explosion resistance. */
    private static void strength(GameTestHelper helper) {
        Object[][] expected = {
                {"maple_planks", 2.0F, 2.0F}, {"maple_slab", 2.0F, 2.0F}, {"maple_stairs", 2.0F, 2.0F}, {"maple_log", 1.5F, 3.0F},
                {"fusewood_log", 3.5F, 24.0F}, {"bloodwood_log", 8.0F, 8.0F}, {"redwood_heart", 2.0F, 2.0F}, {"maple_fence", 2.0F, 3.0F},
                {"maple_fence_gate", 2.0F, 3.0F}, {"maple_door", 3.0F, 3.0F}, {"maple_trapdoor", 3.0F, 3.0F}, {"maple_button", 0.5F, 0.5F},
                {"maple_pressure_plate", 0.5F, 0.5F}, {"maple_bookshelf", 1.5F, 1.5F}, {"maple_workbench", 2.5F, 2.5F}, {"maple_leaves", 0.2F, 0.2F}};
        for (Object[] e : expected) {
            Block block = block((String) e[0]);
            float hardness = block.defaultBlockState().getDestroySpeed(helper.getLevel(), BlockPos.ZERO);
            helper.assertTrue(hardness == (float) e[1] && block.getExplosionResistance() == (float) e[2],
                    e[0] + ": " + hardness + " / " + block.getExplosionResistance());
        }
        helper.assertTrue(block("bloodwood_log").defaultBlockState().getSounds().orElse(null) == net.minecraft.world.level.block.sounds.BlockSoundSets.METAL, "bloodwood sounds");
        helper.succeed();
    }

    private static void flammability(GameTestHelper helper) {
        FireBlock fire = (FireBlock) Blocks.FIRE;
        Object[][] expected = {{"maple_planks", 20}, {"maple_log", 20}, {"redwood_bark", 20}, {"maple_slab", 20}, {"ghostwood_slab", 20},
                {"maple_leaves", 60}, {"redwood_leaves", 20}, {"ghostwood_planks", 0}, {"ghostwood_log", 0}, {"bloodwood_leaves", 0},
                {"maple_stairs", 0}, {"maple_fence", 0}, {"maple_bookshelf", 0}, {"maple_door", 0}};
        for (Object[] e : expected) {
            int flammability = fire.getBurnOdds(block((String) e[0]).defaultBlockState());
            helper.assertTrue(flammability == (int) e[1], e[0] + " burns " + flammability);
        }
        helper.succeed();
    }

    /** 1 in 25 without fortune (maple), 1 in 20 for darkwood; fruit leaves drop potash apples instead; never apples or sticks. */
    private static void leavesSaplingChance(GameTestHelper helper) {
        int saplings = 0, other = 0;
        BlockState maple = block("maple_leaves").defaultBlockState();
        for (int i = 0; i < 10000; i++) {
            for (ItemStack stack : drops(helper, maple, ItemStack.EMPTY)) {
                if (stack.is(block("maple_sapling").asItem())) saplings++;
                else other++;
            }
        }
        helper.assertTrue(saplings > 320 && saplings < 480 && other == 0, "maple leaves: " + saplings + " saplings, " + other + " other");
        List<ItemStack> sheared = drops(helper, maple, new ItemStack(Items.SHEARS));
        helper.assertTrue(sheared.size() == 1 && sheared.get(0).is(maple.getBlock().asItem()), "shears give the leaves");
        int dark = 0;
        for (int i = 0; i < 10000; i++) {
            dark += drops(helper, block("darkwood_leaves").defaultBlockState(), ItemStack.EMPTY).size();
        }
        helper.assertTrue(dark > 420 && dark < 580, "darkwood leaves: " + dark + " saplings");
        helper.succeed();
    }

    private static void bookshelfDrops(GameTestHelper helper) {
        BlockState shelf = NaturaBlocks.WOODS.get(NaturaWood.MAPLE).bookshelf().get().defaultBlockState();
        for (ItemStack tool : new ItemStack[] {ItemStack.EMPTY, enchanted(helper, new ItemStack(Items.DIAMOND_AXE), Enchantments.SILK_TOUCH, 1)}) {
            List<ItemStack> drops = drops(helper, shelf, tool);
            helper.assertTrue(drops.size() == 1 && drops.get(0).is(Items.BOOK) && drops.get(0).getCount() == 3, "bookshelf drops " + drops);
        }
        helper.assertTrue(shelf.is(net.minecraft.tags.BlockTags.ENCHANTMENT_POWER_PROVIDER), "bookshelf powers enchanting");
        helper.succeed();
    }

    /** A redwood leaf checks once a log nearby broke, and decays without a log in the 9x9x9 cube. */
    private static void redwoodLeavesDecay(GameTestHelper helper) {
        BlockPos leafPos = new BlockPos(3, 2, 3);
        BlockPos barkPos = new BlockPos(3, 1, 3);
        BlockState leaf = block("redwood_leaves").defaultBlockState();
        helper.setBlock(barkPos, block("redwood_bark"));
        helper.setBlock(new BlockPos(6, 1, 6), block("redwood_heart"));
        helper.setBlock(leafPos, leaf);
        helper.assertTrue(!helper.getBlockState(leafPos).getValue(RedwoodLeavesBlock.CHECK_DECAY), "no check before a break");
        helper.setBlock(barkPos, Blocks.AIR);
        BlockState after = helper.getBlockState(leafPos);
        helper.assertTrue(after.getValue(RedwoodLeavesBlock.CHECK_DECAY) && after.isRandomlyTicking(), "a broken log starts the check");
        // the heart 3 blocks away keeps it
        after.randomTick(helper.getLevel(), helper.absolutePos(leafPos), helper.getLevel().getRandom());
        helper.assertTrue(helper.getBlockState(leafPos).is(leaf.getBlock()) && !helper.getBlockState(leafPos).getValue(RedwoodLeavesBlock.CHECK_DECAY),
                "a log in the cube keeps the leaf");
        helper.setBlock(new BlockPos(6, 1, 6), Blocks.AIR);
        BlockState checking = helper.getBlockState(leafPos);
        checking.randomTick(helper.getLevel(), helper.absolutePos(leafPos), helper.getLevel().getRandom());
        helper.assertTrue(helper.getBlockState(leafPos).isAir(), "no log left: the leaf decays");
        BlockState persistent = leaf.setValue(BlockStateProperties.PERSISTENT, true).setValue(RedwoodLeavesBlock.CHECK_DECAY, true);
        helper.assertTrue(!persistent.isRandomlyTicking(), "placed leaves never decay");
        helper.succeed();
    }

    /** Harvesting fusewood: an explosion that hurts and breaks no blocks (Normal difficulty 1.75). */
    private static void fusewoodExplodes(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        Difficulty before = server.getWorldData().getDifficulty();
        server.setDifficulty(Difficulty.NORMAL, true);
        ServerPlayer player = player(helper);
        BlockPos log = new BlockPos(2, 1, 3);
        helper.setBlock(log, block("fusewood_log"));
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.DIRT);
        // a pig next to it takes the damage (the just joined test player is still spawn-invulnerable)
        var pig = helper.spawn(net.minecraft.world.entity.EntityTypes.PIG, new BlockPos(2, 1, 4));
        float health = pig.getHealth();
        player.gameMode.destroyBlock(helper.absolutePos(log));
        server.setDifficulty(before, true);
        helper.assertTrue(helper.getBlockState(log).isAir(), "the log is harvested");
        helper.assertTrue(helper.getBlockState(new BlockPos(3, 1, 3)).is(Blocks.DIRT), "the explosion breaks no blocks");
        helper.assertTrue(pig.getHealth() < health, "the explosion hurts: " + health + " -> " + pig.getHealth());
        player.discard();
        helper.succeed();
    }

    private static ItemStack craft(GameTestHelper helper, int width, int height, ItemStack... grid) {
        CraftingInput input = CraftingInput.of(width, height, List.of(grid));
        var level = helper.getLevel();
        return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).map(r -> r.value().assemble(input))
                .orElse(ItemStack.EMPTY);
    }

    private static void recipes(GameTestHelper helper) {
        ItemStack log = new ItemStack(block("maple_log"));
        ItemStack planks = new ItemStack(block("maple_planks"));
        ItemStack out = craft(helper, 1, 1, log);
        helper.assertTrue(out.is(planks.getItem()) && out.getCount() == 4, "log -> 4 planks: " + out);
        out = craft(helper, 2, 2, planks, ItemStack.EMPTY, ItemStack.EMPTY, planks);
        helper.assertTrue(out.is(NaturaBlocks.WOODS.get(NaturaWood.MAPLE).stick().get()) && out.getCount() == 4, "diagonal planks -> 4 maple sticks: " + out);
        out = craft(helper, 2, 3, planks, planks, planks, planks, planks, planks);
        helper.assertTrue(out.is(block("maple_door").asItem()) && out.getCount() == 3, "6 planks -> 3 doors: " + out);
        var level = helper.getLevel();
        var heart = new SingleRecipeInput(new ItemStack(block("redwood_heart")));
        var smelt = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, heart, level);
        helper.assertTrue(smelt.isPresent() && smelt.get().value().assemble(heart).is(Items.CHARCOAL), "redwood heart -> charcoal");
        // vanilla recipes take the Natura wood through the tags
        out = craft(helper, 1, 2, planks, planks);
        helper.assertTrue(out.is(Items.STICK), "two planks -> vanilla sticks: " + out);
        // a choice of berry tags per slot (26.x: item tags of their own)
        var berries = com.progwml6.natura.common.NaturaItems.BERRIES;
        out = craft(helper, 2, 2, new ItemStack(com.progwml6.natura.common.NaturaItems.BOWLS.get("ghostwood").get()), new ItemStack(berries.get("raspberry").get()),
                new ItemStack(berries.get("blueberry").get()), new ItemStack(berries.get("blackberry").get()));
        helper.assertTrue(out.is(com.progwml6.natura.common.NaturaItems.SOUPS.get("berry_medley").get()), "bowl and three berries -> berry medley: " + out);
        helper.succeed();
    }

    /**
     * Every crafting recipe of Natura, with every item each of its ingredients takes, in a crafting table as a player
     * does it: the items into the grid of the menu, the result out of the result slot. No other recipe may win.
     */
    private static void everyRecipeCrafts(GameTestHelper helper) {
        var level = helper.getLevel();
        ServerPlayer player = player(helper);
        BlockPos pos = new BlockPos(2, 1, 3);
        List<String> failures = new ArrayList<>();
        int crafted = 0;
        for (Block table : List.of(Blocks.CRAFTING_TABLE, NaturaBlocks.WOODS.get(NaturaWood.MAPLE).workbench().get())) {
            helper.setBlock(pos, table);
            player.openMenu(helper.getBlockState(pos).getMenuProvider(level, helper.absolutePos(pos)));
            var menu = player.containerMenu;
            for (var holder : level.recipeAccess().getRecipes()) {
                if (!holder.id().identifier().getNamespace().equals(Natura.MODID) || !(holder.value() instanceof net.minecraft.world.item.crafting.CraftingRecipe recipe)) {
                    continue;
                }
                int width = recipe instanceof net.minecraft.world.item.crafting.ShapedRecipe shaped ? shaped.getWidth() : 3;
                var slots = recipe.placementInfo().slotsToIngredientIndex();
                var ingredients = recipe.placementInfo().ingredients().stream().map(i -> i.items().map(item -> new ItemStack(item.value())).toArray(ItemStack[]::new)).toList();
                int variants = ingredients.stream().mapToInt(i -> i.length).max().orElse(0);
                ItemStack expected = recipe.display().get(0).result().resolveForFirstStack(net.minecraft.world.item.crafting.display.SlotDisplayContext.fromLevel(level));
                if (variants == 0 || expected.isEmpty()) {
                    failures.add(holder.id().identifier().getPath() + " takes nothing or makes nothing");
                }
                for (int v = 0; v < variants; v++) {
                    List<ItemStack> grid = new ArrayList<>(java.util.Collections.nCopies(9, ItemStack.EMPTY));
                    for (int i = 0; i < slots.size(); i++) {
                        if (slots.getInt(i) >= 0) {
                            ItemStack[] items = ingredients.get(slots.getInt(i));
                            grid.set(i / width * 3 + i % width, items[v % items.length].copyWithCount(1));
                        }
                    }
                    String from = grid.toString();
                    for (int i = 0; i < 9; i++) {
                        menu.getSlot(1 + i).set(grid.get(i));
                    }
                    menu.clicked(0, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
                    ItemStack out = menu.getCarried();
                    crafted++;
                    if (!ItemStack.isSameItemSameComponents(out, expected) || out.getCount() != expected.getCount()) {
                        failures.add(holder.id().identifier().getPath() + " from " + from + " gave " + out + " not " + expected);
                    }
                    menu.setCarried(ItemStack.EMPTY);
                }
            }
            player.closeContainer();
        }
        player.discard();
        Natura.LOG.info("every_recipe_crafts: {} crafted, {} failures: {}", crafted, failures.size(), failures);
        helper.assertTrue(crafted > 500 && failures.isEmpty(), crafted + " crafted, failed: " + failures);
        helper.succeed();
    }

    /**
     * The sapling grows its 1.12 tree: the log where the sapling stood (bloodwood: hanging from the netherrack above),
     * leaves with a vanilla distance below 7 so they stay. The redwood needs 40 redwood saplings in the 7x7 square.
     */
    private static void saplingGrows(GameTestHelper helper, String tree) {
        // the bloodwood hangs 8-15 blocks down from its ceiling: high enough to stay above the ground
        BlockPos pos = new BlockPos(4, tree.equals("bloodwood") ? 22 : 2, 4);
        boolean nether = tree.equals("ghostwood") || tree.equals("fusewood") || tree.equals("darkwood") || tree.equals("bloodwood");
        BlockState soil = nether ? Blocks.NETHERRACK.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
        var sapling = (com.progwml6.natura.common.block.NaturaSaplingBlock) block(tree + "_sapling");
        BlockState grown = sapling.defaultBlockState().setValue(net.minecraft.world.level.block.SaplingBlock.STAGE, 1);
        if (tree.equals("bloodwood")) {
            helper.setBlock(pos.above(), soil);
        } else if (tree.equals("redwood")) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    helper.setBlock(pos.offset(x, -1, z), soil);
                    helper.setBlock(pos.offset(x, 0, z), grown);
                }
            }
            // 39 saplings are not enough
            helper.setBlock(pos.offset(3, 0, 3), Blocks.AIR);
            for (int i = 0; i < 9; i++) helper.setBlock(pos.offset(-3 + i % 7, 0, i < 7 ? -3 : -2), Blocks.AIR);
            sapling.advanceTree(helper.getLevel(), helper.absolutePos(pos), grown, helper.getLevel().getRandom());
            helper.assertTrue(helper.getBlockState(pos).is(sapling) && helper.getBlockState(pos.offset(3, 0, 2)).is(sapling), "39 redwood saplings stay saplings");
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    helper.setBlock(pos.offset(x, 0, z), grown);
                }
            }
        } else {
            helper.setBlock(pos.below(), soil);
        }
        helper.setBlock(pos, grown);
        BlockState here = helper.getBlockState(pos);
        sapling.advanceTree(helper.getLevel(), helper.absolutePos(pos), here, helper.getLevel().getRandom());
        String log = switch (tree) {
            case "redwood" -> "redwood_heart";
            case "bloodwood" -> "bloodwood_log";
            default -> tree + "_log";
        };
        helper.assertTrue(helper.getBlockState(pos).is(block(log)), tree + ": " + log + " where the sapling was, found " + helper.getBlockState(pos));
        int leaves = 0, decaying = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-16, -24, -16), pos.offset(16, tree.equals("redwood") ? 160 : 40, 16))) {
            BlockState state = helper.getBlockState(p);
            boolean own = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().startsWith(tree);
            if (own && state.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock && !state.getValue(BlockStateProperties.PERSISTENT)) {
                leaves++;
                if (state.getValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE) >= 7 && !tree.equals("redwood")) decaying++;
            }
        }
        helper.assertTrue(leaves > 0, tree + ": no leaves");
        helper.assertTrue(decaying == 0, tree + ": " + decaying + " of " + leaves + " leaves would decay");
        helper.succeed();
    }

    /** Barley: planted on farmland, bone meal adds 2-5 stages, picked when ripe (back to stage 1, one barley). */
    /** A grown crop gets no random ticks (as vanilla crops), a growing one does. */
    private static void grownCropsDoNotTick(GameTestHelper helper) {
        for (var block : new net.minecraft.world.level.block.Block[] {NaturaBlocks.BARLEY_CROP.get(), NaturaBlocks.COTTON_CROP.get()}) {
            var crop = (com.progwml6.natura.common.block.NaturaCropBlock) block;
            if (!crop.withAge(0).isRandomlyTicking() || crop.withAge(crop.getMaxAge()).isRandomlyTicking()) {
                helper.fail(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block) + ": growing should tick, grown should not");
                return;
            }
        }
        helper.succeed();
    }

    private static void crops(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos.below(), Blocks.FARMLAND);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(com.progwml6.natura.common.NaturaItems.BARLEY_SEEDS.get(), 2));
        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(helper.absolutePos(pos.below())), net.minecraft.core.Direction.UP,
                helper.absolutePos(pos.below()), false);
        player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
        var crop = (com.progwml6.natura.common.block.NaturaCropBlock) block("barley_crop");
        helper.assertTrue(helper.getBlockState(pos).is(crop) && player.getMainHandItem().getCount() == 1, "barley seeds plant barley on farmland");
        crop.performBonemeal(helper.getLevel(), helper.getLevel().getRandom(), helper.absolutePos(pos), helper.getBlockState(pos), net.minecraft.world.level.block.BonemealSource.INTERACTION);
        int age = helper.getBlockState(pos).getValue(crop.getAgeProperty());
        helper.assertTrue(age >= 2, "bone meal grows at least two stages: " + age);
        helper.setBlock(pos, crop.defaultBlockState().setValue(crop.getAgeProperty(), 3));
        List<ItemStack> ripe = drops(helper, helper.getBlockState(pos), ItemStack.EMPTY);
        helper.assertTrue(ripe.get(0).is(com.progwml6.natura.common.NaturaItems.BARLEY.get()), "a ripe crop drops barley: " + ripe);
        helper.getBlockState(pos).useWithoutItem(helper.getLevel(), player, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(helper.absolutePos(pos)),
                net.minecraft.core.Direction.UP, helper.absolutePos(pos), false));
        helper.assertTrue(helper.getBlockState(pos).getValue(crop.getAgeProperty()) == 1, "picked barley goes back to stage 1");
        helper.assertTrue(player.getInventory().countItem(com.progwml6.natura.common.NaturaItems.BARLEY.get()) == 1, "the picked barley is in the inventory");
        player.discard();
        helper.succeed();
    }

    private static void berryBushes(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos pos = new BlockPos(2, 1, 3);
        var bush = (com.progwml6.natura.common.block.NaturaBerryBushBlock) block("raspberry_bush");
        helper.setBlock(pos, bush.defaultBlockState().setValue(com.progwml6.natura.common.block.NaturaBerryBushBlock.AGE, 2));
        for (int i = 0; i < 20; i++) {
            bush.performBonemeal(helper.getLevel(), helper.getLevel().getRandom(), helper.absolutePos(pos), helper.getBlockState(pos), net.minecraft.world.level.block.BonemealSource.INTERACTION);
        }
        helper.assertTrue(helper.getBlockState(pos).getValue(com.progwml6.natura.common.block.NaturaBerryBushBlock.AGE) == 2, "bone meal never ripens a bush");
        helper.assertTrue(helper.getBlockState(pos.above()).is(bush), "bone meal on a grown bush starts one above");
        helper.setBlock(pos, bush.defaultBlockState().setValue(com.progwml6.natura.common.block.NaturaBerryBushBlock.AGE, 3));
        helper.getBlockState(pos).useWithoutItem(helper.getLevel(), player, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(helper.absolutePos(pos)),
                net.minecraft.core.Direction.UP, helper.absolutePos(pos), false));
        helper.assertTrue(helper.getBlockState(pos).getValue(com.progwml6.natura.common.block.NaturaBerryBushBlock.AGE) == 2
                && player.getInventory().countItem(com.progwml6.natura.common.NaturaItems.BERRIES.get("raspberry").get()) == 1, "picking a ripe bush gives a raspberry");
        player.discard();
        helper.succeed();
    }

    /** A baby saguaro on sand grows into a connected saguaro; it hurts what touches it. */
    private static void saguaro(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(7, 1, 7))) {
            helper.setBlock(p, Blocks.SAND);
        }
        helper.setBlock(pos, block("saguaro_baby"));
        var gen = new com.progwml6.natura.world.tree.SaguaroGenerator(block("saguaro").defaultBlockState(), true, true);
        gen.generateSaguaro(new java.util.Random(1), new com.progwml6.natura.world.tree.TreeWorld(helper.getLevel()), helper.absolutePos(pos));
        BlockState trunk = helper.getBlockState(pos);
        helper.assertTrue(trunk.is(block("saguaro")), "the baby became a saguaro: " + trunk);
        helper.assertTrue(trunk.getValue(net.minecraft.world.level.block.PipeBlock.UP) && trunk.getValue(net.minecraft.world.level.block.PipeBlock.DOWN),
                "the trunk connects up and to the sand");
        helper.setBlock(pos.offset(3, 2, 0), Blocks.AIR);
        helper.setBlock(new BlockPos(1, 2, 1), block("saguaro_baby"));
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.GLASS);
        helper.assertTrue(helper.getBlockState(new BlockPos(1, 2, 1)).isAir(), "a baby saguaro without sand breaks");
        helper.succeed();
    }

    /** 1.12 food numbers; soups give their bowl back. */
    private static void food(GameTestHelper helper) {
        var items = com.progwml6.natura.common.NaturaItems.class;
        Object[][] expected = {{"raspberry", 1, 16}, {"impmeat_cooked", 8, 32}, {"potash_apple", 4, 1}, {"cactus_juice", 1, 12}, {"berry_medley", 5, 32},
                {"bloodwood_glowshroom_stew", 3, 32}, {"ghostwood_glowshroom_stew", 6, 32}};
        for (Object[] e : expected) {
            var item = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(Natura.MODID, (String) e[0]));
            var stack = new ItemStack(item);
            var food = stack.get(net.minecraft.core.component.DataComponents.FOOD);
            var consumable = stack.get(net.minecraft.core.component.DataComponents.CONSUMABLE);
            helper.assertTrue(food != null && consumable != null && food.nutrition() == (int) e[1] && consumable.consumeTicks() == (int) e[2], e[0] + ": " + food);
        }
        ServerPlayer player = player(helper);
        player.getFoodData().setFoodLevel(10);
        ItemStack stew = new ItemStack(com.progwml6.natura.common.NaturaItems.SOUPS.get("ghostwood_mushroom_stew").get());
        helper.assertTrue(stew.getMaxStackSize() == 1, "stews stack to one");
        stew.finishUsingItem(helper.getLevel(), player);
        helper.assertTrue(player.getInventory().countItem(com.progwml6.natura.common.NaturaItems.BOWLS.get("ghostwood").get()) == 1, "the ghostwood bowl comes back");
        new ItemStack(com.progwml6.natura.common.NaturaItems.BERRIES.get("duskberry").get()).finishUsingItem(helper.getLevel(), player);
        helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION) && player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS),
                "a duskberry gives night vision and blindness");
        player.discard();
        helper.succeed();
    }

    private static void seedBag(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(1, 1, 1), new BlockPos(3, 1, 3))) {
            helper.setBlock(p, Blocks.FARMLAND);
        }
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.DIRT);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(com.progwml6.natura.common.NaturaItems.COTTON_SEED_BAG.get(), 2));
        BlockPos centre = helper.absolutePos(new BlockPos(2, 1, 2));
        player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(centre), net.minecraft.core.Direction.UP, centre, false)));
        int planted = 0;
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(3, 2, 3))) {
            if (helper.getBlockState(p).is(block("cotton_crop"))) planted++;
        }
        helper.assertTrue(planted == 8 && player.getMainHandItem().getCount() == 1, "the bag plants the 8 farmland blocks and is used once: " + planted);
        player.discard();
        helper.succeed();
    }

    private static void coloredGrass(GameTestHelper helper) {
        for (String grass : new String[] {"topiary_grass", "bluegrass", "autumnal_grass"}) {
            helper.setBlock(new BlockPos(2, 1, 2), block(grass));
            helper.assertTrue(block("bluebells").defaultBlockState().canSurvive(helper.getLevel(), helper.absolutePos(new BlockPos(2, 2, 2)))
                    && block("maple_sapling").defaultBlockState().canSurvive(helper.getLevel(), helper.absolutePos(new BlockPos(2, 2, 2))),
                    "plains plants grow on " + grass);
        }
        helper.succeed();
    }

    private static void tempt(GameTestHelper helper) {
        var cow = helper.spawn(net.minecraft.world.entity.EntityTypes.COW, new BlockPos(2, 1, 2));
        var chicken = helper.spawn(net.minecraft.world.entity.EntityTypes.CHICKEN, new BlockPos(4, 1, 4));
        boolean cowTempted = cow.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof net.minecraft.world.entity.ai.goal.TemptGoal t
                && t.toString() != null);
        helper.assertTrue(cowTempted && chicken.goalSelector.getAvailableGoals().stream().filter(g -> g.getGoal() instanceof net.minecraft.world.entity.ai.goal.TemptGoal).count() >= 2,
                "cows and chickens get the Natura tempt goals");
        helper.succeed();
    }

    private static void heatSandAndGlass(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 1, 2), block("heat_sand"));
        var pig = helper.spawn(net.minecraft.world.entity.EntityTypes.PIG, new BlockPos(2, 2, 2));
        float health = pig.getHealth();
        helper.getBlockState(new BlockPos(2, 1, 2)).entityInside(helper.getLevel(), helper.absolutePos(new BlockPos(2, 1, 2)), pig, net.minecraft.world.entity.InsideBlockEffectApplier.NOOP, true);
        helper.assertTrue(pig.getHealth() < health, "heat sand burns a pig");
        BlockState soul = block("soul_glass").defaultBlockState();
        helper.assertTrue(soul.getCollisionShape(helper.getLevel(), BlockPos.ZERO).isEmpty(), "soul glass has no collision");
        soul.entityInside(helper.getLevel(), helper.absolutePos(new BlockPos(4, 1, 4)), pig, net.minecraft.world.entity.InsideBlockEffectApplier.NOOP, true);
        helper.assertTrue(pig.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "soul glass slows");
        helper.assertTrue(drops(helper, soul, ItemStack.EMPTY).isEmpty()
                && drops(helper, soul, enchanted(helper, new ItemStack(Items.DIAMOND_PICKAXE), Enchantments.SILK_TOUCH, 1)).size() == 1, "glass only with silk touch");
        helper.assertTrue(block("heat_glass").getExplosionResistance() == 1800.0F, "nether glass resists 1800");
        helper.succeed();
    }

    private static void glowshrooms(GameTestHelper helper) {
        BlockState large = block("green_large_glowshroom").defaultBlockState();
        int[] counts = new int[3];
        for (int i = 0; i < 3000; i++) {
            List<ItemStack> d = drops(helper, large, ItemStack.EMPTY);
            int n = d.isEmpty() ? 0 : d.get(0).getCount();
            helper.assertTrue(n <= 2 && (d.isEmpty() || d.get(0).is(block("green_glowshroom").asItem())), "a huge glowshroom drops 0-2 small ones");
            counts[n]++;
        }
        helper.assertTrue(counts[1] > 200 && counts[1] < 400 && counts[2] > 200 && counts[2] < 400, "1 in 10 one, 1 in 10 two: " + java.util.Arrays.toString(counts));
        helper.assertTrue(large.getLightEmission() == 9 && large.getDestroySpeed(helper.getLevel(), BlockPos.ZERO) == 0.0F, "glows 9, breaks at once");
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos.below(), Blocks.NETHERRACK);
        var small = (com.progwml6.natura.common.block.NaturaGlowshroomBlock) block("blue_glowshroom");
        // a tall one (stem 5-6) reaches the test area's barrier ceiling and does not grow: try a few times
        for (int i = 0; i < 20 && !helper.getBlockState(pos).is(block("blue_large_glowshroom")); i++) {
            helper.setBlock(pos, small);
            small.performBonemeal(helper.getLevel(), helper.getLevel().getRandom(), helper.absolutePos(pos), helper.getBlockState(pos), net.minecraft.world.level.block.BonemealSource.INTERACTION);
        }
        helper.assertTrue(helper.getBlockState(pos).is(block("blue_large_glowshroom"))
                && helper.getBlockState(pos).getValue(com.progwml6.natura.common.block.LargeGlowshroomBlock.VARIANT) == com.progwml6.natura.common.block.LargeGlowshroomBlock.Variant.STEM,
                "bone meal grows a huge blue glowshroom: " + helper.getBlockState(pos));
        helper.succeed();
    }

    private static void obelisk(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos pos = new BlockPos(2, 1, 3);
        helper.setBlock(pos, block("respawn_obelisk"));
        helper.getBlockState(pos).useWithoutItem(helper.getLevel(), player, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(helper.absolutePos(pos)),
                net.minecraft.core.Direction.UP, helper.absolutePos(pos), false));
        BlockState active = helper.getBlockState(pos);
        helper.assertTrue(active.getValue(com.progwml6.natura.common.block.RespawnObeliskBlock.ACTIVE) && active.getLightEmission() == 7, "the obelisk lights up");
        helper.assertTrue(player.getRespawnConfig() != null && helper.absolutePos(pos).equals(player.getRespawnConfig().respawnData().pos()), "the respawn point is the obelisk");
        var spawn = ((com.progwml6.natura.common.block.RespawnObeliskBlock) active.getBlock()).getRespawnPosition(active, net.minecraft.world.entity.EntityTypes.PLAYER,
                helper.getLevel(), helper.absolutePos(pos), 0);
        helper.assertTrue(spawn.isPresent() && spawn.get().position().y > helper.absolutePos(pos).getY() + 1, "the player respawns on top");
        player.discard();
        helper.succeed();
    }

    private static void furnace(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, block("netherrack_furnace"));
        var be = helper.getBlockEntity(pos, com.progwml6.natura.common.block.NetherrackFurnaceBlockEntity.class);
        be.setItem(0, new ItemStack(Items.RAW_IRON, 2));
        be.setItem(1, new ItemStack(Items.COAL));
        BlockState state = helper.getBlockState(pos);
        net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(pos), state, be);
        var data = new net.minecraft.nbt.CompoundTag();
        var saved = be.saveWithoutMetadata(helper.getLevel().registryAccess());
        helper.assertTrue(saved.getShortOr("lit_time_remaining", (short) 0) >= 3199, "coal burns 3200 ticks (twice the vanilla 1600): " + saved);
        helper.succeed();
    }

    private static void railsAndHopper(GameTestHelper helper) {
        var rail = (com.progwml6.natura.common.block.BlazeRailBlocks.Normal) block("blaze_rail");
        helper.assertTrue(rail.getRailMaxSpeed(rail.defaultBlockState(), helper.getLevel(), BlockPos.ZERO, null) == 0.65F, "blaze rails allow 0.65");
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, block("blaze_hopper"));
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof net.minecraft.world.level.block.entity.HopperBlockEntity, "the blaze hopper is a hopper");
        helper.succeed();
    }

    /** A cart runs faster than 0.4 on blaze rails (0.65); a powered blaze activator rail turns a hopper cart off. */
    private static void railCarts(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            helper.setBlock(new BlockPos(x, 0, 3), Blocks.STONE);
            helper.setBlock(new BlockPos(x, 1, 3), block("blaze_rail"));
        }
        var cart = helper.spawn(net.minecraft.world.entity.EntityTypes.MINECART, new Vec3(0.5, 1.0, 3.5));
        cart.setDeltaMovement(2.0, 0.0, 0.0);
        double start = cart.getX();
        helper.setBlock(new BlockPos(1, 0, 6), Blocks.REDSTONE_BLOCK);
        helper.setBlock(new BlockPos(1, 1, 6), block("blaze_activator_rail"));
        var hopper = helper.spawn(net.minecraft.world.entity.EntityTypes.HOPPER_MINECART, new Vec3(1.5, 1.0, 6.5));
        helper.runAfterDelay(4, () -> {
            double moved = cart.getX() - start;
            helper.assertTrue(moved > 2.2, "a cart on blaze rails moves 0.65 a tick (vanilla 0.4): " + moved + " in 4 ticks");
            helper.assertTrue(helper.getBlockState(new BlockPos(1, 1, 6)).getValue(net.minecraft.world.level.block.PoweredRailBlock.POWERED),
                    "the blaze activator rail is powered");
            helper.assertTrue(!hopper.isEnabled(), "a powered blaze activator rail turns a hopper cart off");
            cart.discard();
            hopper.discard();
            helper.succeed();
        });
    }

    private static void clouds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 3, 2);
        helper.setBlock(pos, block("white_cloud"));
        helper.assertTrue(helper.getBlockState(pos).getCollisionShape(helper.getLevel(), helper.absolutePos(pos)).max(net.minecraft.core.Direction.Axis.Y) <= 1 / 16.0 + 1e-6,
                "a cloud is solid only at the bottom");
        helper.setBlock(pos.above(), block("white_cloud"));
        helper.assertTrue(helper.getBlockState(pos.above()).getCollisionShape(helper.getLevel(), helper.absolutePos(pos.above())).isEmpty(), "a cloud on a cloud has no collision");
        var pig = helper.spawn(net.minecraft.world.entity.EntityTypes.PIG, pos);
        pig.fallDistance = 10;
        pig.setDeltaMovement(0, -1, 0);
        helper.getBlockState(pos).entityInside(helper.getLevel(), helper.absolutePos(pos), pig, net.minecraft.world.entity.InsideBlockEffectApplier.NOOP, true);
        helper.assertTrue(pig.fallDistance == 0 && pig.getDeltaMovement().y > -0.01, "clouds stop the fall");
        BlockPos sulfur = new BlockPos(5, 3, 5);
        helper.setBlock(sulfur, block("sulfur_cloud"));
        ServerPlayer player = player(helper);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
        helper.getBlockState(sulfur).useItemOn(player.getMainHandItem(), helper.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(helper.absolutePos(sulfur)), net.minecraft.core.Direction.UP, helper.absolutePos(sulfur), false));
        helper.assertTrue(helper.getBlockState(sulfur).isAir(), "flint and steel sets off a sulfur cloud");
        player.discard();
        helper.succeed();
    }

    private static ItemStack tool(String id) {
        return new ItemStack(com.progwml6.natura.tools.NaturaTools.TOOLS.get(id).get());
    }

    /** Tiers: bloodwood mines like iron (not obsidian), the bows' 1.12 durability. */
    private static void tools(GameTestHelper helper) {
        ItemStack blood = tool("bloodwood_pickaxe");
        helper.assertTrue(blood.isCorrectToolForDrops(Blocks.DIAMOND_ORE.defaultBlockState()) && !blood.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()),
                "the bloodwood pickaxe mines diamond ore but not obsidian");
        helper.assertTrue(blood.getMaxDamage() == 350 && tool("ghostwood_pickaxe").getMaxDamage() == 59 && tool("fusewood_pickaxe").getMaxDamage() == 250,
                "tool durability: bloodwood 350, ghostwood wood, fusewood iron");
        helper.assertTrue(tool("darkwood_pickaxe").isCorrectToolForDrops(Blocks.IRON_ORE.defaultBlockState())
                && !tool("ghostwood_pickaxe").isCorrectToolForDrops(Blocks.IRON_ORE.defaultBlockState()), "darkwood is stone, ghostwood wood");
        int[] bows = {384, 1501, 162, 28};
        String[] woods = {"ghostwood", "bloodwood", "darkwood", "fusewood"};
        for (int i = 0; i < 4; i++) {
            helper.assertTrue(tool(woods[i] + "_bow").getMaxDamage() == bows[i], woods[i] + " bow durability " + tool(woods[i] + "_bow").getMaxDamage());
        }
        helper.succeed();
    }

    /** The kama shears: leaves drop themselves, sheep get sheared. */
    private static void kama(GameTestHelper helper) {
        List<ItemStack> leaves = drops(helper, block("maple_leaves").defaultBlockState(), tool("bloodwood_kama"));
        helper.assertTrue(leaves.size() == 1 && leaves.get(0).is(block("maple_leaves").asItem()), "a kama gets the leaves: " + leaves);
        helper.assertTrue(tool("ghostwood_kama").getDestroySpeed(Blocks.COBWEB.defaultBlockState()) == 15.0F, "cobweb breaks at 15");
        ServerPlayer player = player(helper);
        var sheep = helper.spawn(net.minecraft.world.entity.EntityTypes.SHEEP, new BlockPos(3, 1, 3));
        ItemStack kama = tool("fusewood_kama");
        kama.interactLivingEntity(player, sheep, net.minecraft.world.InteractionHand.MAIN_HAND);
        helper.assertTrue(sheep.isSheared() && kama.getDamageValue() == 1, "the kama shears a sheep");
        player.discard();
        helper.succeed();
    }

    private static void flintAndBlaze(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos floor = new BlockPos(3, 1, 3);
        helper.setBlock(floor, Blocks.NETHERRACK);
        ItemStack flint = tool("flint_and_blaze");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, flint);
        flint.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(helper.absolutePos(floor)), net.minecraft.core.Direction.UP, helper.absolutePos(floor), false)));
        helper.assertTrue(helper.getBlockState(floor.above()).is(Blocks.FIRE) && flint.getDamageValue() == 1 && flint.getMaxDamage() == 64,
                "flint and blaze lights a fire and wears 1 of 64");
        player.discard();
        helper.succeed();
    }

    private static void impArmor(GameTestHelper helper) {
        int[] defense = {1, 2, 3, 1};
        String[] pieces = {"imp_armor_helmet", "imp_armor_chestplate", "imp_armor_leggings", "imp_armor_boots"};
        for (int i = 0; i < 4; i++) {
            ItemStack armor = new ItemStack(com.progwml6.natura.tools.NaturaTools.TOOLS.get(pieces[i]).get());
            double value = armor.getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,
                    net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY).modifiers().stream()
                    .filter(e -> e.attribute().is(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR)).mapToDouble(e -> e.modifier().amount()).sum();
            var enchantable = armor.get(net.minecraft.core.component.DataComponents.ENCHANTABLE);
            helper.assertTrue(value == defense[i] && enchantable != null && enchantable.value() == 15, pieces[i] + " defense " + value);
        }
        helper.assertTrue(tool("imp_armor_chestplate").getMaxDamage() == 16 * 33, "imp armor durability factor 33");
        helper.succeed();
    }

    /** Every spawn egg places its mob when used on a block, and from a dispenser. */
    private static void spawnEggs(GameTestHelper helper) {
        var eggs = com.progwml6.natura.entities.NaturaEntities.spawnEggs();
        List<net.minecraft.world.entity.EntityType<?>> types = List.of(com.progwml6.natura.entities.NaturaEntities.IMP.get(),
                com.progwml6.natura.entities.NaturaEntities.HEATSCAR_SPIDER.get(), com.progwml6.natura.entities.NaturaEntities.BABY_HEATSCAR_SPIDER.get(),
                com.progwml6.natura.entities.NaturaEntities.NITRO_CREEPER.get());
        ServerPlayer player = player(helper);
        BlockPos floor = new BlockPos(3, 1, 3);
        helper.setBlock(floor, Blocks.STONE);
        for (int i = 0; i < eggs.size(); i++) {
            ItemStack egg = new ItemStack(eggs.get(i).get());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, egg);
            egg.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(helper.absolutePos(floor)), net.minecraft.core.Direction.UP, helper.absolutePos(floor), false)));
            helper.assertTrue(discardMobs(helper, types.get(i)) == 1, types.get(i) + ": the egg used on a block");
        }
        player.discard();
        BlockPos dispenser = new BlockPos(3, 2, 3);
        dispense(helper, dispenser, eggs, types, 0);
    }

    private static void dispense(GameTestHelper helper, BlockPos pos, List<? extends java.util.function.Supplier<net.minecraft.world.item.Item>> eggs,
                                 List<net.minecraft.world.entity.EntityType<?>> types, int index) {
        if (index == eggs.size()) {
            helper.succeed();
            return;
        }
        helper.setBlock(pos.east(), Blocks.AIR);
        helper.setBlock(pos, Blocks.DISPENSER.defaultBlockState().setValue(net.minecraft.world.level.block.DispenserBlock.FACING, net.minecraft.core.Direction.UP));
        ((net.minecraft.world.Container) helper.getLevel().getBlockEntity(helper.absolutePos(pos))).setItem(0, new ItemStack(eggs.get(index).get()));
        helper.setBlock(pos.east(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(discardMobs(helper, types.get(index)) == 1, types.get(index) + ": the egg from a dispenser");
            helper.setBlock(pos, Blocks.AIR);
            dispense(helper, pos, eggs, types, index + 1);
        });
    }

    /** How many mobs of the type stand there; removes every mob. */
    private static int discardMobs(GameTestHelper helper, net.minecraft.world.entity.EntityType<?> type) {
        var area = new net.minecraft.world.phys.AABB(helper.absolutePos(new BlockPos(3, 2, 3))).inflate(3);
        var mobs = helper.getLevel().getEntities((net.minecraft.world.entity.Entity) null, area, e -> e.getType() == type);
        mobs.forEach(net.minecraft.world.entity.Entity::discard);
        // a removed heatscar spider leaves 2-4 babies: gone too, before the baby's own egg is counted
        helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, area).forEach(net.minecraft.world.entity.Entity::discard);
        return mobs.size();
    }

    private static void mobStats(GameTestHelper helper) {
        var imp = helper.spawn(com.progwml6.natura.entities.NaturaEntities.IMP.get(), new BlockPos(2, 1, 2));
        var spider = helper.spawn(com.progwml6.natura.entities.NaturaEntities.HEATSCAR_SPIDER.get(), new BlockPos(5, 1, 5));
        var creeper = helper.spawn(com.progwml6.natura.entities.NaturaEntities.NITRO_CREEPER.get(), new BlockPos(2, 1, 5));
        helper.assertTrue(imp.getMaxHealth() == 40 && imp.fireImmune(), "imps: 40 health, fire proof");
        helper.assertTrue(spider.getMaxHealth() == 50 && spider.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) == 4
                && spider.fireImmune() && spider.getBbWidth() == 2.7F, "heatscar spiders: 50 health, 4 damage, 2.7 wide");
        helper.assertTrue(creeper.fireImmune(), "nitro creepers are fire proof");
        float health = creeper.getHealth();
        var golem = helper.spawn(net.minecraft.world.entity.EntityTypes.IRON_GOLEM, new BlockPos(6, 1, 2));
        creeper.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(golem), 1.0F);
        helper.assertTrue(!creeper.isAlive() || creeper.getHealth() <= 0, "an iron golem kills a nitro creeper in one hit");
        imp.discard();
        spider.discard();
        golem.discard();
        helper.succeed();
    }

    private static void heatscarBabies(GameTestHelper helper) {
        // the game test server is on Peaceful, which removes spiders at once
        var server = helper.getLevel().getServer();
        Difficulty before = server.getWorldData().getDifficulty();
        server.setDifficulty(Difficulty.NORMAL, true);
        var spider = helper.spawn(com.progwml6.natura.entities.NaturaEntities.HEATSCAR_SPIDER.get(), new BlockPos(4, 1, 4));
        spider.kill(helper.getLevel());
        // the babies come when the body goes, after the 20 tick death animation (1.12 setDead)
        helper.runAfterDelay(25, () -> {
            var found = helper.getLevel().getEntities(com.progwml6.natura.entities.NaturaEntities.BABY_HEATSCAR_SPIDER.get(), helper.getBounds().inflate(2), e -> true);
            int babies = found.size();
            helper.assertTrue(babies >= 2 && babies <= 4, "a dead heatscar spider leaves 2-4 babies: " + babies);
            found.forEach(net.minecraft.world.entity.Entity::discard);
            server.setDifficulty(before, true);
            helper.succeed();
        });
    }

    /** Ignited, it blows up within 12 + difficulty ticks (vanilla 30). */
    private static void nitroCreeper(GameTestHelper helper) {
        var creeper = helper.spawn(com.progwml6.natura.entities.NaturaEntities.NITRO_CREEPER.get(), new BlockPos(4, 1, 4));
        creeper.ignite();
        helper.runAfterDelay(18, () -> {
            helper.assertTrue(!creeper.isAlive(), "the nitro creeper exploded within 18 ticks");
            helper.succeed();
        });
    }

    private static void impBreeding(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var imp = helper.spawn(com.progwml6.natura.entities.NaturaEntities.IMP.get(), new BlockPos(3, 1, 3));
        ItemStack stew = new ItemStack(com.progwml6.natura.common.NaturaItems.SOUPS.get("darkwood_glowshroom_stew").get());
        helper.assertTrue(imp.isFood(stew) && !imp.isFood(new ItemStack(com.progwml6.natura.common.NaturaItems.SOUPS.get("darkwood_mushroom_stew").get())),
                "imps breed on glowshroom stews, not mushroom stews");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stew);
        imp.mobInteract(player, net.minecraft.world.InteractionHand.MAIN_HAND);
        helper.assertTrue(imp.isInLove() && player.getInventory().countItem(com.progwml6.natura.common.NaturaItems.BOWLS.get("darkwood").get()) == 1,
                "feeding a stew puts the imp in love and gives the darkwood bowl back");
        imp.discard();
        player.discard();
        helper.succeed();
    }

    /** Imps and nitro creepers spawn in the nether; heatscar spiders only with the config option (off). */
    private static void mobSpawns(GameTestHelper helper) {
        var settings = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(net.minecraft.world.level.biome.Biomes.NETHER_WASTES)
                .value().getAttributes().applyModifier(net.minecraft.world.attribute.EnvironmentAttributes.NATURAL_MOB_SPAWNS,
                        net.minecraft.world.attribute.EnvironmentAttributes.NATURAL_MOB_SPAWNS.defaultValue());
        // 26.3: the spawns are a biome attribute
        var creatureList = settings.getMobsInCategory(net.minecraft.world.entity.MobCategory.CREATURE);
        var monsterList = settings.getMobsInCategory(net.minecraft.world.entity.MobCategory.MONSTER);
        var creatures = creatureList == null ? java.util.List.<net.minecraft.util.random.Weighted<net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData>>of() : creatureList.unwrap();
        var monsters = monsterList == null ? java.util.List.<net.minecraft.util.random.Weighted<net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData>>of() : monsterList.unwrap();
        helper.assertTrue(creatures.stream().anyMatch(s -> s.value().type() == com.progwml6.natura.entities.NaturaEntities.IMP.get()), "imps spawn in the nether wastes");
        helper.assertTrue(monsters.stream().anyMatch(s -> s.value().type() == com.progwml6.natura.entities.NaturaEntities.NITRO_CREEPER.get()),
                "nitro creepers spawn in the nether wastes");
        helper.assertTrue(monsters.stream().noneMatch(s -> s.value().type() == com.progwml6.natura.entities.NaturaEntities.HEATSCAR_SPIDER.get()
                || s.value().type() == com.progwml6.natura.entities.NaturaEntities.BABY_HEATSCAR_SPIDER.get()), "no heatscar spiders by default");
        helper.succeed();
    }

    private static void workbenchMenu(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos pos = new BlockPos(2, 1, 3);
        helper.setBlock(pos, NaturaBlocks.WOODS.get(NaturaWood.REDWOOD).workbench().get());
        BlockState state = helper.getBlockState(pos);
        player.openMenu(state.getMenuProvider(helper.getLevel(), helper.absolutePos(pos)));
        helper.assertTrue(player.containerMenu instanceof net.minecraft.world.inventory.CraftingMenu && player.containerMenu.stillValid(player),
                "the workbench opens a crafting grid that stays open");
        player.closeContainer();
        player.discard();
        helper.succeed();
    }

    /** The nine 1.12 world generators are features added to every biome (NeoForge biome modifiers, Fabric BiomeModifications). */
    private static void worldgenFeatures(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var biomes = access.lookupOrThrow(Registries.BIOME);
        for (var kind : com.progwml6.natura.world.gen.NaturaWorldFeature.Kind.values()) {
            var id = net.minecraft.resources.Identifier.fromNamespaceAndPath(Natura.MODID, kind.getSerializedName());
            for (var biome : List.of(net.minecraft.world.level.biome.Biomes.FOREST, net.minecraft.world.level.biome.Biomes.NETHER_WASTES,
                    net.minecraft.world.level.biome.Biomes.THE_END)) {
                boolean has = biomes.getOrThrow(biome).value().getGenerationSettings().features().stream()
                        .anyMatch(set -> set.stream().anyMatch(f -> f.unwrapKey().map(k -> k.identifier().equals(id)).orElse(false)));
                helper.assertTrue(has, id + " in " + biome.identifier());
            }
        }
        helper.succeed();
    }

    /** 1.12 NetherMinableGenerator veins: tainted soil only replaces netherrack. */
    private static void worldgenVeins(GameTestHelper helper) {
        for (int x = 1; x <= 6; x++) {
            for (int y = 1; y <= 6; y++) {
                for (int z = 1; z <= 6; z++) {
                    helper.setBlock(new BlockPos(x, y, z), x == 1 ? Blocks.STONE : Blocks.NETHERRACK);
                }
            }
        }
        var world = new com.progwml6.natura.world.tree.TreeWorld(helper.getLevel());
        BlockState soil = NaturaBlocks.NETHER.get("tainted_soil").get().defaultBlockState();
        new com.progwml6.natura.world.gen.MinableGenerator(soil, 12, s -> s.is(Blocks.NETHERRACK))
                .generate(world, new java.util.Random(5), helper.absolutePos(new BlockPos(3, 3, 3)).offset(-8, 0, -8));
        int count = 0;
        for (int x = 1; x <= 6; x++) {
            for (int y = 1; y <= 6; y++) {
                for (int z = 1; z <= 6; z++) {
                    BlockState state = helper.getBlockState(new BlockPos(x, y, z));
                    count += state.is(soil.getBlock()) ? 1 : 0;
                    helper.assertTrue(x != 1 || state.is(Blocks.STONE), "only netherrack is replaced");
                }
            }
        }
        helper.assertTrue(count > 0, "a tainted soil vein in the netherrack");
        helper.succeed();
    }

    /** 1.12 berry bush generators: a bush, node or shrub on grass, and on netherrack for the nether ones. */
    private static void worldgenBushes(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), x < 4 ? Blocks.GRASS_BLOCK : Blocks.NETHERRACK);
            }
        }
        var world = new com.progwml6.natura.world.tree.TreeWorld(helper.getLevel());
        new com.progwml6.natura.world.gen.BerryBushGenerator(128, NaturaBlocks.BUSHES.get("raspberry_bush").get().defaultBlockState(), false)
                .generateBush(new java.util.Random(1), world, helper.absolutePos(new BlockPos(1, 2, 3)));
        new com.progwml6.natura.world.gen.BerryBushGenerator(0, NaturaBlocks.BUSHES.get("stingberry_bush").get().defaultBlockState(), true)
                .generateBush(new java.util.Random(1), world, helper.absolutePos(new BlockPos(6, 2, 3)));
        helper.assertBlockPresent(NaturaBlocks.BUSHES.get("raspberry_bush").get(), new BlockPos(1, 2, 3));
        helper.assertBlockPresent(NaturaBlocks.BUSHES.get("stingberry_bush").get(), new BlockPos(6, 2, 3));
        helper.succeed();
    }
}
