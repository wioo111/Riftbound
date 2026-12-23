"""Issue #259 authored, non-text navigation cues for the #257 root template.

Integration calls decorate(settlement) after geometry. Each prop preserves the
route and requires neither audio nor a tooltip. Audible mechanics remain tied to
the real bell or the relevant creature's actual state.
"""

# Each landmark pairs a readable prop with one real action or destination.
CUES = {
    "tower": ("Rubble gaps lead to the working bell", (6,7,10)),
    "camp": ("Camp's capped lamp posts face the open mine mouth", (21,7,13)),
    "mine": ("An iron pick's workbench and spare lamps mark the mine return", (27,1,4)),
    "chapel": ("A floor seam points to the open crypt ladder", (9,6,27)),
    "graveyard": ("A displaced headstone and loose soil mark the side crypt", (17,6,27)),
    "inn": ("A fallen shutter points to the open back lane", (35,7,30)),
    "settlement": ("Boundary bollards leave lane gaps for alternate movement", (12,7,20)),
    "hunter": ("A shelf by the arrow slit and an open gap reveal the way to the bell", (6,8,10)),
    "well": ("The ladder is visible directly under a broken well beam", (28,7,2)),
    "wagon": ("A broken axle points down the spill toward the cargo barrel", (34,7,9)),
    "field": ("Low ruined breastworks form a covered sweep to the cache", (24,7,27)),
}

def state(b, p):
    return b.blocks.get(p,("air",(),None))[0]

def decorate(b):
    # The same boot-mark motif reappears before the real bell, followed
    # by conspicuously open gaps in both barricades. No collision on the track.
    for x,z in ((7,14),(8,13),(7,12),(8,11),(7,10)):
        b.put(x,6,z,"gravel")
    for x,z in ((6,10),(9,10),(9,13)):
        b.put(x,7,z,"red_sandstone_wall")
    # The hut entry must not require jumping a 1.5-block wall.
    b.box((6,7,13),(6,8,13),"air")
    # Campsite forks: a cool outer lane and warm lantern on the mine side.
    for p in ((21,7,13),(27,7,13)):
        b.put(*p,"lantern",{"hanging":"false","waterlogged":"false"})
    b.put(28,1,4,"crafting_table")
    # Rock dust and displaced blocks identify real ladder access.
    for p in ((9,6,27),(17,6,27),(16,6,28)):
        b.put(*p,"gravel")
    b.put(35,7,30,"dark_oak_trapdoor",
          {"facing":"north","half":"bottom","open":"false","powered":"false","waterlogged":"false"})
    for p in ((12,7,20),(15,7,17),(33,7,19),(36,7,19)):
        b.put(*p,"red_sandstone_wall")
    b.put(6,8,10,"dark_oak_trapdoor",
          {"facing":"south","half":"bottom","open":"false","powered":"false","waterlogged":"false"})
    for p in ((34,7,9),(35,7,9),(34,7,10)):
        b.put(*p,"stripped_dark_oak_log",{"axis":"x"})
    b.put(24,7,27,"mossy_cobblestone")
    return b

def verify(b):
    # Cues may mark an opening, but cannot take the player's actual foot/head
    # cell or replace a working prop/loot block.
    for p in ((36,7,30),(37,7,30),(5,8,10),(7,7,10),(7,8,10),(9,7,28),(28,8,2)):
        assert state(b,p)=="air", p
    for p in ((28,7,2),(17,6,28)):
        assert state(b,p)=="ladder", p
    for p in ((8,13,8),(26,7,14),(21,1,3),(7,1,30),(15,2,30),
              (30,7,28),(5,7,11),(32,8,9),(25,7,28)):
        assert state(b,p)=="barrel",p
    # Real two-block clearance through the marked hut wall, without changing
    # its arrow slit or the tower supports/ladder.
    assert state(b,(5,7,10))=="dark_oak_planks"
    assert all(state(b,(7,y,z))=="air" for y in (7,8) for z in (9,10,11))
    assert all(state(b,(6,y,z))=="air" for y in (7,8) for z in (13,14,15))
    assert state(b,(7,7,7))=="bell"
    assert all(state(b,(28,6,z))=="dark_oak_planks" for z in range(3,16))
    assert all(state(b,(28,y,z))=="air" for y in (7,8) for z in range(3,19))
    assert state(b,(29,7,13))=="lantern"
    for y,z in ((6,12),(5,10),(4,9),(3,8),(2,7),(1,6)):
        assert state(b,(24,y,z))=="red_sandstone_stairs"
    assert len(CUES)==11
