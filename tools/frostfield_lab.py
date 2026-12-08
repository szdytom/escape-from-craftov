"""The Frostfield campus, its ground-floor receiving wing and working laboratories."""

from frostfield_buildings import DIMENSIONS, Interior, LAMP, snow

WHITE = "white_concrete"
PANEL = "light_gray_concrete"
FRAME = "deepslate_bricks"
QUARTZ = "smooth_quartz"
TILE = "stone"
GLASS = "light_blue_stained_glass"
COPPER = "waxed_cut_copper"
IRON = "iron_block"
GRATE = "iron_trapdoor"


def doors(s, x, y, z):
    for dx, hinge in ((0, "left"), (1, "right")):
        for dy, half in ((0, "lower"), (1, "upper")):
            s.block(x + dx, y + dy, z, "iron_door", facing="north", hinge=hinge, half=half)


def bench(s, x0, x1, z0, z1):
    s.box(x0, 1, z0, x1, 1, z1, QUARTZ)
    for x in range(x0 + 1, x1 + 1, 3):
        s.block(x, 1, z0, LAMP)


def room(s, *, rear="window", dark=False, strips=(8,), side_lights=False, floor=TILE):
    w, _, d = s.size
    s.box(0, 0, 0, w - 1, 0, d - 1, floor)
    s.box(0, 1, 0, w - 1, 6, d - 1, "air")
    for z in (0, d - 1):
        s.box(0, 1, z, w - 1, 6, z, "gray_concrete" if dark else WHITE)
        s.box(0, 6, z, w - 1, 6, z, FRAME)
    for x in (0, w - 1):
        s.box(x, 1, 0, x, 6, d - 1, "gray_concrete" if dark else WHITE)
        s.box(x, 5, 0, x, 5, d - 1, FRAME)
        if side_lights:
            s.box(x, 3, 1, x, 3, d - 2, LAMP)
        for z in (1, d - 2):
            s.box(x, 1, z, x, 6, z, FRAME)
            s.block(x, 5, z, COPPER)
    s.box(0, 7, 0, w - 1, 7, d - 1, "polished_deepslate" if dark else WHITE)
    for x in strips:
        s.box(x, 7, 1, x, 7, d - 2, FRAME)
        for z in range(2, d - 1, 4 if dark else 3):
            s.box(x, 7, z, x, 7, min(d - 2, z + 1), "shroomlight" if dark else LAMP)
    if not dark:
        for z in (1, d // 2, d - 2):
            s.box(1, 6, z, w - 2, 6, z, "smooth_stone_slab", type="top")
            for x in strips:
                s.block(x, 6, z, LAMP)
    else:
        for x in (2, w - 3):
            s.box(x, 6, 1, x, 6, d - 2, "polished_blackstone_slab", type="top")
        for z in (3, 7, d - 3):
            s.box(w // 2, 7, z, w // 2, 7, z + 1, "shroomlight")
            s.box(w // 2, 6, z, w // 2, 6, z + 1, "waxed_copper_trapdoor", half="top")
    s.box(7, 1, 0, 9, 4, 0, "air")
    s.box(7, 5, 0, 9, 5, 0, LAMP)
    for z in (2, d-3):
        for x in (1, w-2):
            s.block(x, 7, z, LAMP)
            s.block(0 if x == 1 else w - 1, 4, z, LAMP)
    if rear == "window":
        s.box(4 if dark else 2, 2, d - 1, 12 if dark else 14, 5, d - 1, "glass")
        for x in (2, 14):
            s.box(x, 1, d - 1, x, 6, d - 1, FRAME)
    elif rear == "door":
        doors(s, 7, 1, d - 1)
        s.box(7, 4, d - 1, 9, 4, d - 1, LAMP)


def markers(crates, stops, guards=()):
    ground = lambda pts: tuple((x, 1, z) for x, z in pts)
    return Interior(ground(crates), ground(guards), ground(stops[1:]), ground(stops))


def reception(s):
    room(s, strips=(4, 11))
    for x in (2, 13):
        s.box(x, 1, 10, x, 6, 10, COPPER if x == 13 else FRAME)
    s.box(0, 2, 4, 0, 5, 11, GLASS)
    bench(s, 9, 14, 4, 5)
    bench(s, 13, 14, 6, 8)
    s.block(12, 2, 5, "potted_oxeye_daisy")
    s.block(10, 2, 5, "heavy_weighted_pressure_plate")
    for x in (2, 14):
        s.block(x, 1, 12, "terracotta")
        s.block(x, 2, 12, "azalea_leaves", persistent="true")
    s.box(8, 0, 3, 15, 0, 3, FRAME)
    s.box(8, 0, 3, 8, 0, 9, FRAME)
    s.box(10,1,4,13,1,4,LAMP)
    s.block(12,2,4,"potted_oxeye_daisy")
    s.box(16,2,4,16,6,13,"glass")
    s.box(3,5,14,13,6,14,"glass")
    s.box(3,1,14,13,1,14,QUARTZ)
    s.block(9, 1, 6, LAMP)
    s.block(8, 2, 14, LAMP)
    s.box(9, 1, 4, 10, 1, 9, QUARTZ)
    for z in range(5, 9):
        s.block(9, 1, z, LAMP)
    s.block(10, 2, 5, "potted_oxeye_daisy")
    s.block(10, 2, 8, "lantern")
    for x in (5, 11):
        s.box(x, 1, 14, x, 6, 14, FRAME)
    s.box(6, 5, 14, 10, 5, 14, QUARTZ)
    s.box(6, 4, 14, 10, 4, 14, LAMP)
    for x in (7, 9):
        s.box(x, 1, 14, x, 3, 14, "light_blue_stained_glass")
    return markers(((3,2),(4,2),(14,9),(12,9),(2,7)), ((8,0),(8,3),(7,7),(8,12)))


def sorting(s):
    room(s, rear="plain", strips=(4, 12), side_lights=True)
    for x in (5, 11):
        s.box(x, 0, 0, x, 0, 14, "yellow_terracotta")
    for x in (2, 14):
        for z in (2, 6, 10):
            s.box(x, 1, z, x, 1, z + 1, "spruce_planks")
            s.box(x, 2, z, x, 3, z + 1, "barrel", facing="north")
            s.block(x, 4, z, GRATE, half="top")
        for z in (4, 9):
            s.box(x - 1, 1, z, x - 1, 6, z, FRAME)
    s.box(5, 1, 14, 11, 4, 14, "glass")
    s.box(4, 5, 14, 12, 5, 14, FRAME)
    for x in (5,7,9,11):
        s.block(x, 6, 14, GRATE, half="top", open="true", facing="north")
    s.box(5,1,14,11,4,14,"air")
    for z in (3,7,11):
        s.box(12,1,z,15,1,z,"spruce_planks")
        s.block(12,2,z,"chest",facing="west")
        s.block(14,2,z,"barrel",facing="west")
        s.box(13,3,z,15,3,z,IRON)
        s.block(14,4,z,"chest",facing="west")
    for x in (4,12):
        s.box(x,1,13,x,6,13,FRAME)
    s.box(5,6,13,11,6,13,FRAME)
    for z in (3, 7, 11):
        for x in (5, 11):
            s.block(x, 0, z + 1, LAMP)
    for x in (5, 11):
        s.box(x, 1, 14, x, 5, 14, FRAME)
    return markers(((3,3),(3,6),(4,10),(11,3),(11,7),(13,12)), ((8,0),(8,4),(8,9),(8,13)), ((7,4),(9,11)))


def airlock(s):
    room(s, rear="door", strips=(8,), side_lights=True)
    for z in (3, 9):
        for x in (4, 12):
            s.box(x, 1, z, x, 6, z, LAMP)
            s.box(x - 1 if x == 4 else x + 1, 1, z, x - 1 if x == 4 else x + 1, 6, z, QUARTZ)
        s.box(5, 6, z, 11, 6, z, LAMP)
        for x in range(6, 11):
            s.block(x, 0, z + 1, GRATE, half="top")
        for x in (3,13):
            s.block(x, 1, z + 1, QUARTZ)
            s.block(x, 2, z + 1, "cauldron")
    for z in (5,11):
        for x in (5,11):
            s.box(x,1,z,x,5,z,LAMP)
        s.box(6,5,z,10,5,z,LAMP)
    for x in (4,12):
        s.block(x,1,2,QUARTZ)
        s.block(x,2,2,"cauldron")
        s.block(x,3,2,"dispenser",facing="north")
    s.box(4,1,14,6,5,14,QUARTZ)
    s.box(10,1,14,12,5,14,QUARTZ)
    return markers(((2,6),(3,6),(13,11),(14,11)), ((8,0),(8,3),(8,8),(8,13)))


def changing(s):
    room(s)
    for z in range(2, 13):
        for x in (2,14):
            s.box(x, 1, z, x, 3, z, IRON)
            for y in (1,2,3):
                s.block(x + (1 if x == 2 else -1), y, z, GRATE, facing="east" if x == 2 else "west", open="true")
    s.box(6, 0, 1, 10, 0, 13, "cyan_concrete")
    for z in (4,9):
        s.box(8, 1, z, 8, 1, z+2, "quartz_slab", type="top")
        s.block(8, 1, z+1, QUARTZ)
    for z in range(2,13):
        for y,half in ((1,"lower"),(2,"upper")):
            s.block(12,y,z,"iron_door",half=half,facing="west",hinge="left")
        s.block(12,3,z,GRATE,facing="west",open="true")
        s.box(2,3,z,3,3,z,"quartz_slab",type="top")
    s.box(6,0,1,10,0,13,"cyan_wool")
    for z in (3, 7, 12):
        s.block(8, 0, z, LAMP)
        s.block(8, 1, z, "cyan_carpet")
    return markers(((4,3),(4,7),(4,11),(11,5),(11,10)), ((8,0),(7,3),(7,8),(9,12)))


def triage(s):
    room(s, strips=(8,12), side_lights=True)
    for z in (3,7,11):
        s.box(10, 1, z, 15, 4, z, GLASS)
        s.box(10, 1, z, 10, 1, z+2, QUARTZ)
        for x, part in ((12,"foot"),(13,"head")):
            s.block(x, 1, z+1, "white_bed", part=part, facing="east", occupied="false")
        s.block(9, 1, z+2, "polished_andesite")
        s.block(9, 2, z+2, "flower_pot")
    bench(s, 1, 3, 4, 9)
    for z in (3,7,11):
        s.box(10,1,z,15,4,z,"light_blue_stained_glass_pane")
        s.box(10,1,z,10,1,z+2, "air")
        s.block(9,1,z+2,"smooth_stone_slab",type="top")
        s.block(9,2,z+2,"potted_red_mushroom")
    for z in (3, 7, 11):
        s.box(10, 2, z, 15, 4, z, "glass_pane")
        s.block(10, 1, z + 2, LAMP)
        for x, part in ((11, "foot"), (12, "head")):
            s.block(x, 1, z + 1, "white_bed", part=part, facing="east")
        s.block(13, 1, z + 1, QUARTZ)
        s.block(9, 1, z + 2, "polished_andesite_wall")
        s.block(9, 2, z + 2, "potted_red_mushroom")
    return markers(((2,2),(3,2),(2,11),(3,12),(6,12)), ((8,0),(8,4),(8,8),(8,12)))


def pretreatment(s):
    room(s, strips=(8,), side_lights=True)
    for x in (2,14):
        bench(s, x-1,x+1,3,11)
        s.box(x-1, 4, 4, x+1, 4, 11, "quartz_slab", type="top")
        for z in (4,8):
            s.block(x,2,z, "brewing_stand", has_bottle_0="true")
            s.block(x,2,z+2,"cauldron")
    s.box(4,2,3,4,5,11,GLASS)
    for x in (4,12):
        bench(s,x,x,3,11)
        for z in (4,8):
            s.block(x,2,z,"brewing_stand",has_bottle_0="true",has_bottle_2="true")
            s.block(x,2,z+2,"cauldron")
    s.box(4,3,3,4,5,11,GLASS)
    for z in range(3, 12):
        s.block(4, 2, z, "glass_pane")
        s.box(4, 3, z, 4, 5, z, "glass_pane")
        s.block(13, 4, z, GRATE, facing="west", open="true")
        if z in (4, 8):
            s.block(12, 3, z, LAMP)
    # The preparation aisle is three blocks wide between the wash bench and
    # the glazed screen. The space behind the screen belongs to the wet bay.
    for x in (6, 10):
        s.box(x, 0, 2, x, 0, 12, FRAME)
        s.box(x, 1, 2, x, 1, 12, QUARTZ)
    s.box(6, 2, 3, 6, 5, 11, "glass_pane")
    for z in (4, 8):
        s.block(10, 2, z, "brewing_stand", has_bottle_0="true", has_bottle_2="true")
        s.block(10, 1, z + 1, "cauldron")
    s.box(11, 4, 3, 11, 4, 11, "quartz_slab", type="top")
    for z in (3, 5, 7, 9, 11):
        s.block(11, 3, z, GRATE, open="true", facing="west")
    return markers(((2,12),(3,12),(4,12),(13,12),(14,12),(15,12)), ((8,0),(8,4),(8,8),(8,12)))


def cold(s):
    room(s, rear="door", strips=(4,8,12))
    for x0, x1 in ((1,5),(11,15)):
        for z in (2,7):
            s.box(x0,1,z,x1,1,z+4,QUARTZ)
            s.box(x0,2,z,x1,5,z+4,GLASS)
            s.box(x0+1,2,z+1,x1-1,4,z+3,"packed_ice")
            s.block(x0+2,4,z+2,"blue_ice")
            s.box(x0,6,z,x1,6,z+4,QUARTZ)
            s.block(x1 if x1==5 else x0,5,z+2,LAMP)
    for x in (6,10):
        s.box(x,0,0,x,0,14,FRAME)
    for z in (3,7,11):
        s.block(8,0,z,LAMP)
    for x in (5,11):
        for z in (2,7,12):
            s.box(x,2,z,x,5,z,QUARTZ)
        s.box(x,5,3,x,5,11,LAMP)
    for z in (3,8):
        s.box(3,2,z,4,2,z+2,"blue_ice")
        s.block(4,3,z+2,"packed_ice")
        s.block(12,2,z+1,"blue_ice")
    for z in (3, 5, 8, 10):
        for face, inner in ((5, 4), (11, 12)):
            s.box(face, 2, z, face, 4, z, "glass")
            s.block(inner, 2, z, "blue_ice")
            if z % 2:
                s.block(inner, 3, z, "packed_ice")
    for x in (6, 10):
        s.box(x, 1, 14, x, 6, 14, FRAME)
        s.block(x, 1, 14, COPPER)
    for z in (2, 7, 12):
        for x in (5, 11):
            s.block(x, 2, z, GRATE, open="true", facing="east" if x == 5 else "west")
    return markers(((1,12),(2,12),(3,12),(4,12),(5,12),(11,12),(12,12),(13,12),(14,12),(15,12)),
                   ((8,0),(8,3),(8,7),(8,12)),((8,3),(8,8),(8,12)))


def workshop(s):
    room(s, rear="door", strips=(4,12))
    for z in (4,10):
        s.box(9,1,z,13,1,z+1,"polished_andesite")
        s.block(10,1,z,"smithing_table")
        s.box(10,5,z,12,5,z+1,COPPER)
        s.block(11,6,z,"iron_bars")
        s.block(11,5,z,LAMP)
    for z in range(3,12,3):
        s.block(15,2,z,"barrel", facing="west")
        s.block(15,3,z,"crafting_table")
    for x in (2,3,4):
        s.block(x,1,13,"furnace",facing="north")
        s.block(x,2,13,"blast_furnace",facing="north")
    for z in (4,10):
        s.block(10,6,z,"iron_bars")
        s.block(11,5,z, COPPER)
        s.block(11,5,z+1,LAMP)
        s.block(9,1,z+1,"smithing_table")
        s.block(10,2,z+1,"heavy_weighted_pressure_plate")
    for z in (4,7,10):
        s.block(15,2,z,"chest",facing="west")
        s.block(15,4,z,"barrel",facing="west")
    s.box(14,3,3,15,3,11,"spruce_slab",type="top")
    for z in (4, 10):
        s.block(9, 1, z, LAMP)
        s.block(10, 5, z, LAMP)
        s.block(10, 6, z, GRATE, open="true", facing="west")
    for x in (3, 4, 5):
        for y in (1, 2):
            s.block(x, y, 13, "furnace", facing="north")
    s.box(2, 3, 13, 5, 3, 13, GRATE, half="top")
    for z in range(3, 10):
        s.box(15, 3, z, 15, 4, z, "spruce_planks")
        s.box(14, 3, z, 14, 4, z, "air")
    s.box(15, 5, 3, 15, 5, 9, "smooth_stone_slab", type="bottom")
    return markers(((14,3),(14,6),(14,9),(14,12),(2,5),(2,9)), ((8,0),(7,3),(7,8),(8,12)))


def security(s):
    room(s, rear="window", strips=(5,11))
    s.box(5,2,14,13,5,14,GLASS)
    for z in (3,7,11):
        s.box(13,1,z,15,1,z+2,"smooth_stone")
        s.box(15,2,z,15,3,z+2,"black_concrete")
        s.block(15,4,z+1,LAMP)
        s.block(12,1,z+1,"stone_brick_stairs",facing="west")
    bench(s,2,5,10,11)
    s.block(3,2,10,"potted_fern")
    for z in (3,7,11):
        s.box(14,2,z,14,3,z+2,FRAME)
        s.block(13,3,z+1,"black_concrete")
        s.block(13,2,z+1,"heavy_weighted_pressure_plate")
        s.block(12,2,z+1,GRATE,open="true",facing="east")
    s.box(5,1,13,13,1,13,"gray_concrete")
    s.block(6,2,13,"potted_fern")
    for z in (3, 7, 11):
        s.block(12, 1, z, LAMP)
        s.block(12, 2, z, "stone_pressure_plate")
        s.block(14, 4, z + 1, LAMP)
    for x in (5, 10):
        s.block(x, 2, 13, LAMP)
    for z in (3, 7, 11):
        s.box(14, 2, z, 14, 4, z + 2, FRAME)
        s.box(13, 3, z, 13, 3, z + 1, "black_concrete")
        s.box(13, 4, z, 13, 4, z + 1, LAMP)
        s.block(12, 2, z, "stone_button", face="floor")
        s.block(11, 1, z + 1, "polished_andesite_stairs", facing="west")
    return markers(((2,2),(3,2),(2,5),(3,6),(2,12),(4,12)), ((8,0),(8,4),(9,8),(8,12)), ((8,4),(8,10)))


def containment(s):
    room(s, rear="door", strips=(4,8,12))
    s.box(1,7,5,15,14,13,"air")
    for x in (0,16):
        s.box(x,7,4,x,14,14,WHITE)
        for z in (5,9,13):
            s.box(x,1,z,x,14,z,FRAME)
        s.box(x,8,6,x,10,12,GLASS)
    s.box(0,7,14,16,14,14,WHITE)
    s.box(0,15,4,16,15,14,"smooth_stone")
    for x in (2,14):
        for z in (6,10):
            s.box(x-1,1,z,x+1,1,z+2,QUARTZ)
            s.box(x-1,2,z,x+1,5,z+2,"cyan_stained_glass")
            s.block(x,3,z+1,LAMP)
        s.box(x,8,6,x,8,13,QUARTZ)
        s.box(x,9,6,x,9,13,GLASS)
    for x in (5,11):
        s.box(x,0,1,x,0,13,FRAME)
        s.box(x,15,5,x,15,14,FRAME)
        for z in (6,10,13):
            s.block(x,15,z,LAMP)
    for x in (6,10):
        s.box(x,1,14,x,4,14,"yellow_terracotta")
    s.box(6,5,14,10,5,14,"yellow_terracotta")
    for z in (4,8,12):
        s.block(8,0,z,LAMP)
    s.box(1,8,13,15,8,13,QUARTZ)
    s.box(1,9,13,15,9,13,GLASS)
    for x in (1,6,10,15):
        s.box(x,7,14,x,14,14,FRAME)
    for x in (1,15):
        for z in (5,9,13):
            s.box(x,1,z,x,14,z,FRAME)
            s.block(x,6,z,LAMP)
    s.box(1,8,5,15,13,5,"air")
    for x in (0,16):
        s.box(x,7,5,x,12,12,GLASS)
    # The observation deck covers the entrance only. Beyond it the chambers
    # and full-height structural piers are visible from the lower passage.
    s.box(2, 6, 5, 14, 7, 12, "air")
    for x in (3, 13):
        for z in (5, 9, 13):
            s.box(x, 1, z, x, 14, z, FRAME)
            s.block(x, 1, z, GRATE, half="top", open="true", facing="north")
        for z in (6, 10):
            s.box(x, 2, z, x, 4, z + 2, "cyan_stained_glass")
            s.block(x, 5, z + 1, LAMP)
            inner = x - 1 if x == 3 else x + 1
            s.block(inner, 3, z + 1, "sea_lantern")
        s.box(x, 8, 6, x, 8, 12, QUARTZ)
        s.box(x, 9, 6, x, 9, 12, "glass_pane")
    s.box(4, 8, 13, 12, 8, 13, QUARTZ)
    s.box(4, 9, 13, 12, 9, 13, "glass_pane")
    s.box(4, 6, 14, 12, 6, 14, FRAME)
    for x in (3, 13):
        for z in (6, 10):
            s.box(x, 2, z, x, 4, z + 2, "glass")
            inner = x - 1 if x == 3 else x + 1
            s.box(inner, 2, z, inner, 4, z + 2, "cyan_stained_glass")
            s.block(inner, 2, z + 1, LAMP)
    s.box(4, 10, 14, 12, 11, 14, "glass")
    for x in (5, 8, 11):
        s.block(x, 12, 14, LAMP)
    # The commander can withdraw behind staggered blast baffles on either side of the aisle.
    s.box(7, 1, 7, 10, 3, 7, PANEL)
    s.box(5, 1, 10, 8, 3, 10, PANEL)
    return markers(((1,2),(2,2),(3,2),(13,2),(14,2),(15,2),(4,12),(12,12)),
                   ((8,0),(8,4),(8,8),(8,12)),((8,4),(8,12)))


def observation(s):
    room(s, strips=(8,))
    # The far glass wall overlooks the open upper half of containment.
    s.box(1,2,6,15,6,6,GLASS)
    bench(s,8,13,4,4)
    for x in (9,12):
        s.block(x,2,4,GRATE, half="bottom")
    s.block(11,2,4,"lever",face="floor",facing="north")
    s.block(10,1,3,"quartz_stairs",facing="north")
    s.box(1, 2, 6, 15, 6, 6, "glass")
    for x in range(1, 16):
        s.block(x, 1, 6, "glass")
        s.block(x, 0, 6, "glass")
    for x in (5, 14):
        s.box(x, 1, 6, x, 6, 6, FRAME)
    return markers(((1,2),(2,2),(14,2),(15,2)), ((8,0),(7,2),(7,4),(5,5)))


def archive(s):
    room(s, rear="door", strips=(6,12))
    for x in (2,10,14):
        for z in (4,9):
            s.box(x,1,z,x+1,5,z+2,"bookshelf")
            s.box(x,3,z,x+1,3,z+2,QUARTZ)
            for y in range(1,6):
                s.block(x, y,z-1,"ladder",facing="north")
    bench(s,11,14,1,2)
    s.block(12,2,2,"lectern",facing="north")
    for z in range(1,14):
        s.block(6,0,z,QUARTZ)
    for z in (4, 9):
        s.block(8, 4, z, LAMP)
        s.box(7, 5, z, 10, 5, z, QUARTZ)
    for x in range(3, 14):
        s.block(x, 5, 10, QUARTZ)
        s.block(x, 6, 10, GRATE, open="true", facing="north")
    s.box(5, 5, 10, 7, 5, 10, LAMP)
    for z in (4, 9):
        s.box(7, 4, z, 9, 4, z, "air")
        s.box(7, 5, z, 9, 5, z, QUARTZ)
        s.block(8, 5, z, LAMP)
    s.box(5, 5, 13, 10, 5, 13, FRAME)
    return markers(((3,2),(4,2),(4,7),(11,12),(14,12)), ((8,0),(6,3),(6,8),(6,12)))


def data(s):
    room(s, rear="plain", strips=(8,))
    for x in (4,12):
        for z in (2,5,8,11):
            s.box(x-1,1,z,x+1,5,z+1,FRAME)
            face = x+1 if x==4 else x-1
            s.block(face,1,z,LAMP)
            for y in (2,3,4,5):
                s.block(face,y,z,"observer",facing="east" if x==4 else "west")
                s.block(face,y,z+1,"chiseled_deepslate")
            s.box(x-1,2,z-1,x+1,5,z-1,IRON)
    s.box(8,0,1,8,0,13,QUARTZ)
    s.box(4,3,14,12,3,14,COPPER)
    for x in (4,12):
        side=x+1 if x==4 else x-1
        for z in (2,5,8,11):
            for y in (2,3,4,5):
                s.block(side,y,z-1,GRATE,open="true",facing="north")
            s.block(x,6,z-1,COPPER)
    s.box(7,1,14,9,1,14,LAMP)
    return markers(((1,3),(1,7),(1,11),(15,5),(15,10)), ((8,0),(8,3),(8,8),(8,12)))


def microscopy(s):
    room(s, strips=(4,11))
    s.box(16,2,2,16,5,12,GLASS)
    bench(s,11,15,2,12)
    for z in (3,7,10):
        s.block(12,2,z,"polished_blackstone_slab",type="bottom")
        s.block(13,2,z,"polished_blackstone_stairs",facing="east")
        s.block(13,3,z,"polished_blackstone_stairs",facing="west",half="top")
        s.block(13,4,z,"end_rod",facing="up")
        s.block(10,1,z,"quartz_stairs",facing="west")
        s.block(11,1,z,LAMP)
    for z in (3,7,10):
        s.block(13,3,z,"polished_blackstone_stairs",facing="west",half="top")
        s.block(12,3,z,"polished_blackstone_button",face="wall",facing="west")
    s.box(2,2,14,14,5,14,WHITE)
    s.box(4,3,14,12,3,14,COPPER)
    s.block(8,2,14,LAMP)
    return markers(((2,3),(3,3),(2,7),(2,11),(3,11)), ((8,0),(8,4),(8,8),(8,12)))


def chemistry(s):
    room(s, strips=(5,11))
    for z in (3,9):
        bench(s,8,13,z,z+2)
        for x in (10,12):
            s.block(x,2,z,"brewing_stand",has_bottle_0="true",has_bottle_1="true")
        bench(s,14,15,z,z+2)
        for y in (3,5):
            s.box(15,y,z,15,y,z+2,"quartz_slab",type="top")
            s.block(15,y+1,z+1,"flower_pot")
    s.box(6,0,1,6,0,13,QUARTZ)
    for z in (3,9):
        s.block(9,2,z,"brewing_stand",has_bottle_0="true",has_bottle_1="true",has_bottle_2="true")
        for bx in (11,14):
            s.block(bx,1,z,LAMP)
    for z in (3,5,7,9,11):
        s.block(15,4,z,"brewing_stand",has_bottle_0="true",has_bottle_2="true")
    s.box(3,2,14,13,5,14,GLASS)
    s.box(5, 1, 13, 10, 1, 13, QUARTZ)
    s.block(7, 1, 13, LAMP)
    for z in (3, 9):
        s.block(8, 1, z, LAMP)
        s.box(15, 5, z, 15, 5, z + 1, "iron_trapdoor", half="top")
    return markers(((1,3),(2,3),(2,7),(3,7),(2,11),(3,11)), ((8,0),(6,3),(6,8),(6,12)))


def thermal(s):
    room(s, rear="plain", strips=(4,12))
    s.box(1,1,9,15,6,13,FRAME)
    for x0,x1,mat in ((2,7,"magma_block"),(9,14,"blue_ice")):
        s.box(x0,2,9,x1,5,9,GLASS if x0==9 else "orange_stained_glass")
        s.box(x0,2,10,x1,5,12, "air")
        s.box(x0,1,10,x1,1,12,mat)
        s.box(x0,2,13,x1,4,13,mat)
        s.box(x0,2,12,x0+2,3,12,mat)
        s.block(x0+2,6,10,LAMP)
    for x in (4,11):
        bench(s,x,x+2,6,6)
        s.block(x+1,2,6,"lever",face="floor")
        s.block(x,2,6,GRATE,half="bottom")
    for x in (2,7,9,14):
        s.box(x,1,9,x,1,9,LAMP)
    for x in (4,11):
        s.block(x,2,10,"ochre_froglight" if x==4 else "blue_ice")
        s.block(x,5,11,LAMP)
    for x in (1,8,15):
        s.box(x,1,9,x,5,9,QUARTZ)
    s.box(1,6,9,15,6,9,QUARTZ)
    for x in (5,11):
        s.block(x,6,9,LAMP)
    return markers(((1,2),(2,2),(14,2),(15,2)), ((8,0),(8,3),(8,6),(8,8)))


def materials(s):
    room(s, strips=(4,8,12))
    ores=("copper_ore","lapis_ore","diamond_ore","gold_ore","amethyst_block","redstone_ore")
    stones=("sandstone","mossy_cobblestone","birch_log","stripped_oak_log","cobblestone","granite")
    for x, samples in ((1,ores),(15,stones)):
        for i, z in enumerate(range(3,12,3)):
            for y in (1,3,5):
                s.box(x,y,z,x,y,z+2,QUARTZ)
                s.block(x,y+1,z+1,samples[(i+(y-1)*2)%len(samples)])
    bench(s,5,11,7,9)
    for x in (5,11):
        s.box(x,2,8,x,5,8,QUARTZ)
        s.block(x,2,8,FRAME)
    s.box(5,5,8,11,5,8,QUARTZ)
    s.block(8,4,8,"piston",facing="down")
    s.block(8,2,8,"stonecutter")
    s.block(8,5,8,LAMP)
    s.block(8,2,8,"polished_basalt")
    s.block(8,3,8,"piston_head",facing="down",type="normal")
    for x in (5,11):
        s.block(x,5,8,"quartz_stairs",facing="east" if x==5 else "west",half="top")
        s.block(x,1,7,LAMP)
    for x in (5, 11):
        s.block(x, 2, 9, LAMP)
    s.block(8, 3, 14, LAMP)
    for x in (1, 15):
        for z in (3, 6, 9):
            s.block(x, 5, z, LAMP)
    return markers(((2,2),(3,2),(13,2),(14,2),(14,12)), ((8,0),(8,4),(4,7),(8,12)))


def growth(s):
    room(s, strips=(3,8,13))
    for x,crop in ((2,"sweet_berry_bush"),(7,"carrots"),(12,"wheat")):
        s.box(x-1,1,4,x+2,1,11,QUARTZ)
        for z in range(5,11):
            for bx in (x,x+1):
                s.block(bx,1,z,"dirt" if crop=="sweet_berry_bush" else "farmland",**({} if crop=="sweet_berry_bush" else {"moisture":"7"}))
                s.block(bx,2,z,crop,age="3" if crop=="sweet_berry_bush" else "7")
        s.block(x,1,4,LAMP)
        s.block(x-1,1,8,"waxed_copper_grate",waterlogged="true")
    for x in (0,16):
        s.box(x,2,3,x,5,12,GLASS)
    for x in (2, 7, 12):
        for z in (5, 8, 10):
            s.block(x - 1, 1, z, LAMP)
            s.block(x + 2, 1, z, LAMP)
    for x in (3, 8, 13):
        s.box(x, 7, 2, x, 7, 12, LAMP)
        s.box(x - 1, 7, 3, x - 1, 7, 12, "glass")
    s.block(10, 2, 14, LAMP)
    return markers(((3,2),(4,2),(12,2),(13,2),(14,12)), ((8,0),(8,3),(10,7),(10,12)))


def office(s):
    room(s, strips=(5,12))
    for x in (3,8,13):
        s.box(x,1,14,x,6,14,FRAME)
    bench(s,12,15,2,9)
    s.box(15,4,2,15,4,10,"quartz_slab",type="top")
    for z,item in ((3,"bookshelf"),(5,"potted_fern"),(7,"chiseled_bookshelf"),(9,"bookshelf")):
        s.block(15,5,z,item)
    s.block(13,2,5,"lantern")
    s.block(13,2,8,"potted_allium")
    bench(s,3,7,8,10)
    for x in (2,8):
        for z in (8,10):
            s.block(x,1,z,"quartz_stairs",facing="west" if x==8 else "east")
    s.block(1,1,12,"terracotta")
    s.block(1,2,12,"flowering_azalea_leaves",persistent="true")
    s.box(12,1,5,14,1,7,"air")
    s.block(12,2,4,"potted_allium")
    for z in (3,8):
        s.block(13,2,z,"lantern")
    for z in (3,7,9):
        s.block(14,4,z,GRATE,open="true",facing="west")
    for x in (5, 9, 13):
        s.block(x, 2, 14, LAMP)
    for z in (5, 8):
        s.block(12, 1, z, LAMP)
    return markers(((1,3),(2,3),(2,5),(11,10),(12,12)), ((8,0),(8,4),(9,8),(9,12)))


def power(s):
    room(s, dark=True, side_lights=True, floor=QUARTZ)
    s.box(8,0,1,8,0,13,COPPER)
    for x in (2,14):
        for z in range(2,13):
            s.box(x,1,z,x,4,z,QUARTZ)
            s.block(x,3,z,"redstone_lamp" if z%3 else FRAME,**({"lit":"true"} if z%3 else {}))
            if z%3:
                # The source behind each switchboard keeps its indicator lit after placement.
                s.block(x-1 if x==2 else x+1,3,z,"redstone_block")
                s.block(x+(1 if x==2 else -1),1,z,"lever",face="wall",facing="east" if x==2 else "west")
            s.block(x,4,z,LAMP)
    for z in (3, 7, 11):
        for x in (4, 12):
            s.block(x, 0, z, LAMP)
    for x in (4, 12):
        s.box(x, 1, 14, x, 6, 14, QUARTZ)
        s.block(x, 3, 14, LAMP)
    return markers(((4,2),(4,7),(12,2),(12,10)), ((8,0),(8,4),(8,8),(8,12)),((8,6),))


def exchanger(s):
    room(s,dark=True,strips=(5,11))
    for x in (3,12):
        for z in (3,8):
            s.box(x-1,1,z,x+1,1,z+2,FRAME)
            s.box(x-1,2,z,x+1,5,z+2,COPPER)
            s.box(x-1,3,z,x+1,3,z+2,LAMP)
            s.block(x,6,z+1,"polished_andesite")
            for y in range(2,6):
                s.block(x,y,z-1,"ladder",facing="north")
    s.box(7,0,1,9,0,13,"waxed_copper_grate")
    for x in (5,10):
        for z in (3,8):
            s.box(x,1,z,x,1,z+2,GRATE,open="true",facing="east" if x==5 else "west")
            s.block(x,2,z+1,"iron_bars")
    s.box(6, 1, 14, 10, 1, 14, QUARTZ)
    s.block(8, 1, 14, LAMP)
    for z in (3, 8):
        for x in (3, 12):
            s.box(x, 6, z, x, 6, z + 2, "iron_block")
    return markers(((2,12),(3,12),(13,12),(14,12)), ((8,0),(8,4),(8,8),(8,12)))


def refrigeration(s):
    room(s,dark=True,strips=(5,11))
    s.box(8,0,1,10,0,13,QUARTZ)
    for x in (3,13):
        for z in (3,8):
            s.box(x-1,1,z,x+1,1,z+2,FRAME)
            s.box(x-1,2,z,x+1,3,z+2,QUARTZ)
            s.block(x,2,z,"waxed_oxidized_copper_trapdoor",open="true",facing="north")
            s.block(x,3,z,LAMP)
            s.box(x,4,z+1,x,5,z+1,FRAME)
            s.box(x-1,6,z+1,x+1,6,z+1,QUARTZ)
        s.box(x,6,1,x,6,13,"waxed_oxidized_cut_copper")
    for x in (3,13):
        for z in (3,8):
            face=x+1 if x==3 else x-1
            s.block(face,2,z,"waxed_oxidized_copper_trapdoor",open="true",facing="east" if x==3 else "west")
            s.block(x,6,z,LAMP)
    for z in (4, 9, 12):
        for x in (5, 11):
            s.block(x, 1, z, LAMP)
            s.block(x, 2, z, "iron_trapdoor", half="bottom")
    for z in (3, 8):
        s.block(13, 2, z, "waxed_oxidized_copper_trapdoor", open="true", facing="north")
    return markers(((2,12),(3,12),(4,12),(12,12),(13,12)), ((8,0),(8,4),(8,8),(8,12)))


def effluent(s):
    room(s,dark=True,strips=(5,11))
    for x in (2,10):
        s.box(x,1,4,x+4,1,11,QUARTZ)
        s.box(x+1,1,5,x+3,1,10,"water",level="0")
        s.box(x,2,4,x+4,2,4,"iron_bars")
        s.box(x,2,11,x+4,2,11,"iron_bars")
        for bx in (x,x+4):
            s.box(bx,2,4,bx,2,11,"iron_bars")
        s.box(x,4,10,x,6,10,COPPER)
        s.block(x,3,10,"light_blue_stained_glass")
    s.box(7,0,1,9,0,13,GRATE,half="top")
    for x in (2,10):
        s.box(x,2,4,x+4,2,4,"air")
        s.box(x,1,4,x+4,1,4,QUARTZ)
        for z in (7,10):
            s.block(x+2,0,z,LAMP)
    for z in (4, 8, 11):
        for x in (6, 10):
            s.block(x, 1, z, LAMP)
    for z in (4, 8, 11):
        s.box(15, 2, z, 15, 3, z, "light_blue_stained_glass")
        s.block(15, 4, z, COPPER)
        s.box(15, 5, z, 15, 6, z, QUARTZ)
    return markers(((2,2),(3,2),(13,2),(14,2),(14,12)), ((8,0),(8,4),(8,8),(8,12)))


def sealed_storage(s):
    room(s,rear="door",dark=True,floor=QUARTZ)
    for x in (3,13):
        for z in (2,6,10):
            s.box(x-1,1,z,x+1,1,z+2,IRON)
            s.box(x-1,2,z,x+1,4,z+2,"polished_blackstone_bricks")
            face=x+1 if x==3 else x-1
            s.block(face,3,z,"chiseled_bookshelf",facing="east" if x==3 else "west")
            s.block(face,1,z,GRATE,open="true",facing="east" if x==3 else "west")
    for x in (4,12):
        for z in (2,6,10):
            s.block(x,1,z,GRATE,open="true",facing="east" if x==4 else "west")
            s.block(x,3,z+1,"chiseled_polished_blackstone")
    s.box(5,1,14,11,5,14,QUARTZ)
    doors(s,7,1,14)
    s.box(5,4,14,11,4,14,LAMP)
    for z in (3, 7, 11):
        for x in (4, 12):
            s.block(x, 0, z, LAMP)
            s.block(x, 2, z, "barrel", facing="east" if x == 4 else "west")
    for x in (3, 13):
        face = x + 1 if x == 3 else x - 1
        for z in (2, 6, 10):
            s.box(face, 2, z, face, 4, z + 2, "polished_blackstone_bricks")
            for y in (2, 4):
                s.block(face, y, z + 1, "chiseled_deepslate")
                s.block(face, y, z, "polished_blackstone_button", face="wall", facing="east" if x == 3 else "west")
    s.box(6, 0, 1, 10, 0, 13, "quartz_block")
    return markers(((5,3),(5,7),(5,11),(11,3),(11,7),(11,11)), ((8,0),(8,4),(8,8),(8,12)),((8,4),(8,11)))


ROOMS = {
    "reception": reception, "sorting": sorting, "airlock": airlock, "changing": changing, "triage": triage,
    "pretreatment": pretreatment, "cold": cold, "workshop": workshop, "security": security, "containment": containment,
    "observation": observation, "archive": archive, "data": data, "microscopy": microscopy, "chemistry": chemistry,
    "thermal": thermal, "materials": materials, "growth": growth, "office": office,
    "power": power, "exchanger": exchanger, "refrigeration": refrigeration, "effluent": effluent,
    "sealed_storage": sealed_storage,
}


def stair_flight(s, bottom, low_x, dz, direction, *, basement_finish=False):
    facing = "east" if direction > 0 else "west"
    for step in range(1, 9):
        x = low_x + direction * (step - 1)
        for z in range(dz, dz + 4):
            s.box(x, bottom + 1, z, x, bottom + step - 1, z, FRAME)
            s.box(x, bottom + step + 1, z, x, bottom + step + 3, z, "air")
            s.block(x, bottom + step, z, "smooth_quartz_stairs" if basement_finish else "polished_deepslate_stairs",
                    facing=facing, half="bottom", shape="straight")
        for z in (dz - 1, dz + 4):
            s.block(x, bottom + step, z, "deepslate_bricks")
            s.block(x, bottom + step + 1, z, "iron_bars")
            if basement_finish or step in (2, 5, 8):
                s.block(x, bottom + step, z, LAMP)


def curtain_wall(s, x0, z0, x1, z1):
    """Street elevations. Set back the glazing behind projecting brick piers and a white cornice."""
    along_x = x0 != x1
    length = x1 - x0 if along_x else z1 - z0
    for i in range(length+1):
        x = x0+i if along_x else x0
        z = z0 if along_x else z0+i
        pier = i % 9 in (0,1) or i == length
        s.box(x,1,z,x,15,z,FRAME if pier else WHITE)
        if not pier:
            s.block(x,1,z,"smooth_stone")
            s.block(x,3,z,LAMP if i % 9 in (3,4,7) else GLASS)
            s.block(x,8,z,FRAME)
            s.box(x,10,z,x,14,z,"glass")
            s.block(x,15,z,FRAME)


def envelope(s):
    # All dimensions are relative to campus (448,448). A shorter southern wing
    # steps back one structural bay, leaving room for the service court.
    for left,right,front,back in ((20,80,5,51),(20,63,58,102)):
        for y in (0,8):
            s.box(left,y,front,right,y,back,"smooth_stone")
        s.box(left,16,front,right,16,back,FRAME)
        s.box(left-1,17,front-1,right+1,17,back+1,QUARTZ)
        s.box(left+1,17,front+1,right-1,17,back-1,"light_gray_concrete")
        for z in (front,back):
            snow(s,left,18,z,right,z)
        for x in (left,right):
            snow(s,x,18,front+1,x,back-1)
    curtain_wall(s,20,5,80,5)
    curtain_wall(s,80,5,80,51)
    curtain_wall(s,64,51,80,51)
    curtain_wall(s,63,58,63,102)
    curtain_wall(s,20,102,63,102)
    curtain_wall(s,20,5,20,102)
    # Western corner lobby steps out from both long wings. The entrance gate
    # aligns with the real receiving corridor at z=28 and the gate actuator.
    for y in (0,8,16):
        s.box(12,y,15,23,y,38,QUARTZ if y!=16 else WHITE)
    curtain_wall(s,12,15,20,15)
    curtain_wall(s,12,15,12,38)
    curtain_wall(s,12,38,20,38)
    s.box(11,17,14,21,17,39,QUARTZ)
    snow(s,11,18,14,21,15)
    s.box(20,1,22,20,7,34,"air")
    s.box(20,9,22,20,15,34,"air")
    for x in (12,80):
        s.box(x,1,24,x,5,32,GLASS)
        s.box(x,1,26,x,4,30,"air")
        outward=-1 if x==12 else 1
        a,b=sorted((x,x+outward*5))
        s.box(a,6,20,b,7,35,QUARTZ)
        for z in (20,35):
            s.box(x+outward*4,1,z,x+outward*4,6,z+1,WHITE)
            s.box(x+outward*4,3,z,x+outward*4,3,z+1,"orange_concrete")
            s.box(x,1,z,x,5,z+1,COPPER)
        for z in (23,27,31):
            s.box(x+outward*4,6,z,x+outward*4,6,z+1,LAMP)
        s.box(a,0,21,b,0,34,QUARTZ)
        for z in (25,30):
            s.box(a,0,z,b,0,z,"orange_concrete")
    # The low dock fits under the research wing. Its wide recessed bay is
    # framed by copper and terminates in a row of real storage barrels.
    s.box(3,0,0,25,0,16,"polished_deepslate")
    s.box(6,1,1,23,7,15,PANEL)
    s.box(6,1,3,22,5,10,"air")
    s.box(6,6,3,6,6,10,FRAME)
    for z in (1, 2, 11, 15):
        s.box(6,1,z,6,7,z,FRAME)
        s.box(6,4,z,6,6,z,COPPER)
    for z in range(3,11):
        s.block(6,1,z,"yellow_concrete" if z%4<2 else FRAME)
    s.box(8,6,5,8,6,8,LAMP)
    s.box(12,1,5,12,2,6,"iron_block")
    for z in (8,9):
        s.block(13,1,z,"chest",facing="west")
    for z in (13,14):
        for dy,half in ((1,"lower"),(2,"upper")):
            s.block(6,dy,z,"iron_door",facing="west",half=half,hinge="left" if z==13 else "right")
    s.box(4,8,0,24,8,16,"smooth_stone")
    s.box(5,9,1,23,9,15,QUARTZ)
    s.box(6, 1, 1, 23, 8, 2, "air")
    s.box(5, 9, 1, 23, 9, 2, "air")
    s.box(8, 1, 3, 23, 5, 3, PANEL)
    s.box(11, 2, 3, 21, 4, 3, "glass")
    s.box(5, 7, 3, 23, 7, 3, FRAME)
    s.box(4, 8, 0, 24, 8, 2, "air")
    s.box(11, 2, 15, 22, 4, 15, "glass")
    # Glazing above and beside the dock admits daylight into the receiving floor.
    for x0,x1 in ((25,39),(43,55),(59,72)):
        s.box(x0,2,5,x1,6,5,"glass")
        s.box(x0,7,5,x1,7,5,WHITE)
    for z in (7,102):
        s.box(23,2,z,55,5,z,"glass")
    # A glazed vestibule hides the sliding mechanism inside the checkpoint.
    s.box(12,1,22,12,5,33,"glass")
    for z in (27,28):
        for y,half in ((1,"lower"),(2,"upper")):
            s.block(12,y,z,"iron_door",facing="west",half=half,hinge="left" if z==27 else "right")
        for x in (11,13):
            s.block(x,1,z,"stone_pressure_plate")
    for z in (25,30):
        s.box(12,1,z,12,4,z,WHITE)
    s.box(12,5,25,12,5,30,LAMP)
    for x,z in ((26,8),(68,37),(48,78)):
        s.box(x,18,z,x+4,19,z+3,"smooth_stone")
        for bx in (x+1,x+3):
            s.box(bx,18,z,bx,19,z,"iron_trapdoor",facing="north",open="true")
    s.box(28,20,10,28,24,10,"iron_bars")
    s.block(28,25,10,"lightning_rod",facing="up")
    # Short transverse links connect the two floor spines. Glazed lightwells
    # and repeated lintels give the side gallery a view and a visible rhythm.
    for floor in (0,8):
        for center, end in ((28,79),(78,62)):
            for x in range(21,end):
                for z in (center-2,center+2):
                    s.block(x,floor,z,FRAME)
                if (x-23)%6==0:
                    s.block(x,floor,center,LAMP)
                    s.box(x,floor+7,center-3,x,floor+7,center+3,FRAME)
                    s.block(x,floor+7,center,LAMP)
        for z in range(24,83):
            s.block(22,floor,z,QUARTZ)
            if z%4==0:
                s.block(22,floor+7,z,LAMP)
            if floor==8 and 39<=z<=74:
                s.box(20,10,z,20,13,z,GLASS)
                if z%7==0:
                    s.box(20,9,z,20,15,z,FRAME)
    # The longitudinal gallery faces glass on one side and the room displays on
    # the other. Glass balustrades stand on the edge of each inspection bay.
    for z in range(35,75):
        s.box(20,10,z,20,13,z,"glass")
        s.block(20,9,z,LAMP if z%4 < 2 else QUARTZ)
        s.box(24,10,z,24,13,z,"glass")
        s.block(24,9,z,GRATE,open="true",facing="west")
    # A translucent lobby corner and a service-stair enclosure anchor the main hall.
    s.box(22,1,20,24,5,22,GLASS)
    s.box(22,1,20,24,1,22,QUARTZ)
    for x in range(26,40):
        s.box(x,1,24,x,5,24,WHITE)
        s.block(x,3,24,"yellow_terracotta")
    for x in (26,32,38):
        s.box(x,1,24,x,6,24,FRAME)
    s.block(37,1,25,"chest",facing="west")
    for z in (26,31):
        for x in range(29,36):
            s.block(x,1,z,GRATE,open="true",facing="south" if z==26 else "north")
    # Open the top of the isolation room down to its floor; the room template
    # itself places the observation bridge and its working guardrail.
    s.box(41,8,59,57,8,73,"air")
    # A sunken snow court separates the two wings. The west gallery bridges
    # it on both storeys; occupied rooms retain their full working footprints.
    for y in (0, 8, 16):
        s.box(20, y, 49, 24, y, 59, QUARTZ)
    s.box(19, 17, 49, 25, 17, 59, QUARTZ)
    s.box(24, 0, 49, 74, 18, 57, "air")
    for x in range(25,75):
        for z in range(49,58):
            s.block(x, 0, z, "snow_block" if (x + z) % 7 else "andesite")
    for x,z in ((34,54),(48,53),(60,54),(69,53)):
        s.box(x, 1, z, x, 6, z, "spruce_log")
        for y, radius in ((2,2),(3,2),(4,1),(5,1),(6,1),(7,0)):
            for dx in range(-radius, radius+1):
                for dz in range(-radius, radius+1):
                    if abs(dx)+abs(dz) <= radius+1 and (dx or dz or y == 7):
                        s.block(x+dx,y,z+dz,"spruce_leaves",persistent="true")
    # A glazed rooflight above the crop laboratory spans all three planters.
    for x in (60, 65, 70):
        s.box(x, 16, 35, x + 1, 17, 45, "glass")
    # The receiving bay opens onto the northern service apron.
    s.box(62, 1, 5, 70, 5, 9, "air")
    for x in (62, 70):
        s.box(x, 1, 5, x, 6, 5, FRAME)
    s.box(62, 6, 5, 70, 6, 5, QUARTZ)
    # The stair to the upper floor runs across the far end of the main wing.
    # Its upper landing joins the corridor without occupying the corridor axis.
    for step in range(1, 9):
        z = 38 - step
        for x in range(74, 78):
            s.box(x, 1, z, x, step - 1, z, FRAME)
            s.box(x, step + 1, z, x, step + 3, z, "air")
            s.block(x, step, z, "stone_brick_stairs", facing="north")
        for x in (73, 78):
            s.block(x, step, z, LAMP if step % 3 == 2 else FRAME)
            s.block(x, step + 1, z, "iron_bars")
    stair_flight(s,0,42,77,1)
    # The long corridor has a continuous pale ceiling and a projecting glass bay.
    s.box(39, 7, 25, 78, 7, 31, QUARTZ)
    s.box(39, 0, 26, 78, 0, 30, TILE)
    for x in range(39, 79):
        for z in (26, 30):
            s.block(x, 0, z, FRAME)
        if (x - 41) % 6 == 0:
            s.box(x, 7, 25, x, 7, 31, FRAME)
            s.block(x, 7, 28, LAMP)
            s.block(x, 0, 28, LAMP)
    s.box(39, 1, 23, 43, 1, 26, QUARTZ)
    s.box(39, 2, 25, 43, 5, 26, "glass")
    s.box(43, 2, 23, 43, 5, 26, "glass")
    for x in (44, 54, 61, 70):
        for z in (25, 31):
            s.box(x, 1, z, x, 6, z, FRAME)
            s.block(x, 1, z, COPPER)
    for z in (25, 31):
        s.box(76, 1, z, 76, 6, z, FRAME)
    s.box(76, 1, 26, 76, 6, 30, PANEL)
    s.box(76, 1, 27, 76, 3, 29, "air")
    for z in (27, 28):
        for dy, half in ((1, "lower"), (2, "upper")):
            s.block(76, dy, z, "iron_door", facing="west", half=half,
                    hinge="right" if z == 28 else "left")
        for x in (75, 77):
            s.block(x, 1, z, "stone_pressure_plate")
    s.box(76, 4, 27, 76, 4, 29, LAMP)
    # Ground-level carrels beside the service stair and a well-lit top landing.
    for x in (29, 35, 38):
        s.box(x, 1, 25, x, 5, 25, FRAME)
    s.box(30, 1, 25, 34, 5, 25, WHITE)
    s.box(30, 2, 25, 34, 2, 25, "yellow_terracotta")
    s.box(31, 1, 25, 33, 3, 25, "air")
    for x in (31, 32):
        for dy, half in ((1, "lower"), (2, "upper")):
            s.block(x, dy, 25, "iron_door", facing="south", half=half,
                    hinge="right" if x == 31 else "left")
        for z in (24, 26):
            s.block(x, 1, z, "stone_pressure_plate")
    s.box(31, 4, 25, 33, 4, 25, LAMP)
    s.box(36, 1, 25, 37, 5, 25, PANEL)
    for y in (1, 3):
        s.block(36, y, 25, "chest", facing="south")
    for z in (26, 31):
        for x in range(29, 37):
            s.block(x, 1, z, GRATE, facing="south" if z == 26 else "north", open="true")
    # The stair landing has its own cupboard wall. The passage behind its
    # northern guardrail leads to both the reception and the main corridor.
    s.box(38, 1, 28, 38, 6, 31, WHITE)
    s.box(38, 2, 28, 38, 2, 31, "yellow_terracotta")
    for z in (28, 31):
        s.box(38, 1, z, 38, 6, z, FRAME)
    for y in (2, 4):
        for z in (29, 30):
            s.block(38, y, z, "chest", facing="west")
    for x in range(29, 37):
        s.block(x, 1, 26, "stone_pressure_plate" if x in (31, 32) else "air")
        s.block(x, 1, 27, GRATE, open="true", facing="south")
        s.block(x, 0, 26, "smooth_stone")
    s.box(38, 7, 25, 38, 7, 31, FRAME)
    s.block(38, 7, 28, LAMP)


def basement(s):
    for left,right,front,back in ((19,80,5,34),(19,63,56,83),(19,24,31,60)):
        s.box(left,0,front,right,0,back,"polished_deepslate")
        s.box(left,1,front,right,7,back,"air")
        for x in (left,right):
            s.box(x,1,front,x,7,back,"gray_concrete")
        for z in (front,back):
            s.box(left,1,z,right,7,z,"gray_concrete")
    s.box(20,1,32,23,6,59,"air")
    for z,end in ((28,78),(78,61)):
        s.box(20,0,z-2,end,0,z+2,QUARTZ)
        s.box(21,0,z,end,0,z,GRATE,half="top")
        for x in range(25,end,5):
            s.block(x,6,z,"shroomlight")
            s.block(x,6,z+1,"shroomlight")
            s.block(x,6,z-2,COPPER)
        s.box(23,6,z-2,end,6,z-2,"waxed_copper_grate")
    for x in range(37,56):
        s.box(x,1,32,x,5,32,"gray_concrete")
        s.block(x,3,32,LAMP)
        s.block(x,1,32,GRATE,half="top",open="true",facing="north")
        s.block(x,2,32,"waxed_cut_copper")
        s.block(x,4,32,"waxed_copper_grate")
        s.box(x,2,24,x,4,24,GLASS)
    # Clear the basement windows right through the retaining wall to the lightwells.
    for x0,x1,z0,z1 in ((25,73,3,9),(25,55,55,60)):
        s.box(x0,2,z0,x1,6,z1,"air")
    for z in range(32,77,4):
        s.block(22,6,z,LAMP)
    # Cabinet shelves face the center drain. Brace the copper supply trunk on the
    # same side; the front edges and the back of each shelf remain separately visible.
    for x in range(37, 57):
        s.box(x, 1, 32, x, 5, 32, FRAME)
        s.box(x, 2, 31, x, 4, 31, "air")
        s.block(x, 1, 31, GRATE, half="top", open="true", facing="north")
        s.block(x, 3, 32, "waxed_cut_copper")
        s.block(x, 5, 32, LAMP)
        s.block(x, 6, 30, "waxed_copper_grate")
        if x % 4 < 2:
            s.block(x, 2, 32, "barrel", facing="north")
        if x % 6 == 0:
            s.box(x, 1, 31, x, 5, 31, FRAME)
            s.block(x, 4, 31, LAMP)
        s.block(x, 0, 27, GRATE, half="top")
        s.block(x, 0, 28, GRATE, half="top")
    # Open the *entire* flight to the street landing. Its lower steps were
    # previously physically passable but hidden by the ground-floor slab.
    s.box(29, 5, 27, 36, 8, 30, "air")
    s.box(29, 5, 77, 36, 8, 80, "air")
    stair_flight(s,0,36,27,-1)
    stair_flight(s,0,36,77,-1,basement_finish=True)
    # The north maintenance stair descends between solid shaft walls, with
    # recessed lights at the landings. Keep the turn into the basement open.
    for x in range(29, 37):
        for z in (26, 31):
            s.box(x, 1, z, x, 7, z, PANEL)
            s.block(x, 7, z, FRAME)
            if x in (33, 36):
                s.block(x, 4, z, LAMP)
    for z in range(27, 31):
        s.block(37, 0, z, TILE)
        s.block(38, 0, z, TILE)
        s.box(40, 1, z, 40, 5, z, PANEL)
        s.block(40, 2, z, "yellow_terracotta")
    s.block(40, 4, 29, LAMP)
    # The other flight opens into a bright service gallery. Its glass
    # inspection bays stop short of the doors at x=32 and x=49.
    for x in range(37, 56):
        s.box(x, 1, 82, x, 5, 82, FRAME)
        s.block(x, 1, 81, GRATE, half="top", open="true", facing="north")
        s.block(x, 3, 82, "waxed_cut_copper")
        s.block(x, 5, 82, LAMP)
        s.block(x, 6, 80, "waxed_copper_grate")
        if x % 4 < 2:
            s.block(x, 2, 82, "barrel", facing="north")
        if x % 6 == 0:
            s.box(x, 1, 81, x, 5, 81, FRAME)
            s.block(x, 4, 81, LAMP)
        s.block(x, 0, 77, GRATE, half="top")
        if 40 <= x <= 46 or x >= 52:
            s.box(x, 1, 75, x, 5, 75, FRAME)
            s.block(x, 1, 75, QUARTZ)
            s.block(x, 2, 75, COPPER)
            s.box(x, 3, 75, x, 5, 75, "glass")
    # This template overlaps the ground floor. Terminate the lower rail at
    # the slab so the reception landing is walkable from either end.
    for x in range(29, 37):
        s.block(x, 8, 26, "smooth_stone")
        s.block(x, 9, 26, "stone_pressure_plate" if x in (31, 32) else "air")


def gallery_display(s):
    # Applied after the rooms: the room side wall is the display opening's back jamb.
    for z in range(40):
        pier = z % 8 in (0, 7)
        s.block(0, 0, z, FRAME if pier else TILE)
        s.block(1, 0, z, QUARTZ)
        s.block(2, 0, z, TILE)
        if z % 13 not in (0, 1):
            s.block(2, 1, z, GRATE, facing="west", open="true")
        s.box(0, 7, z, 3, 7, z, QUARTZ)
        s.block(0, 7, z, FRAME)
        s.block(1, 7, z, LAMP if z % 4 < 2 else QUARTZ)
        s.block(3, 7, z, FRAME)
        s.box(3, 1, z, 3, 6, z, FRAME if pier else QUARTZ)
        if not pier:
            s.block(3, 1, z, GRATE, facing="west", open="true")
            s.box(3, 2, z, 3, 4, z, "glass_pane")
            s.block(3, 5, z, COPPER if z // 8 % 2 else LAMP)


FACILITIES = {
    "gallery_display": ((4, 8, 40), gallery_display),
    "envelope": (DIMENSIONS["laboratory"]["shell"], envelope),
    "basement": ((86, 12, 105), basement),
}
