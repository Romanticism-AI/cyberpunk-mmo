# Internal constructor; only invoke frontier_build after a successful preflight.
# S03: yard off the eastern road, corrugated salvage settlement.
fill 96 64 87 127 64 111 minecraft:coarse_dirt keep
fill 96 64 92 107 64 102 minecraft:cracked_stone_bricks replace minecraft:coarse_dirt
# Stable rough aggregate on the floating foundation; gravel falls after scheduled block ticks.
fill 106 64 96 126 64 98 minecraft:andesite replace minecraft:coarse_dirt
fill 108 64 104 126 64 107 minecraft:coarse_dirt replace minecraft:coarse_dirt
fill 105 65 87 127 65 87 minecraft:deepslate_bricks keep
fill 105 66 87 127 67 87 minecraft:iron_bars keep
fill 105 65 111 127 65 111 minecraft:deepslate_bricks keep
fill 105 66 111 127 67 111 minecraft:iron_bars keep
fill 127 65 88 127 65 110 minecraft:deepslate_bricks keep
fill 127 66 88 127 67 110 minecraft:iron_bars keep
fill 105 65 88 105 65 94 minecraft:deepslate_bricks keep
fill 105 66 88 105 67 94 minecraft:iron_bars keep
fill 105 65 99 105 65 110 minecraft:deepslate_bricks keep
fill 105 66 99 105 67 110 minecraft:iron_bars keep
# Militech checkpoint outside the camp, no global door.
fill 102 65 93 103 67 93 minecraft:polished_blackstone keep
fill 102 65 101 103 67 101 minecraft:polished_blackstone keep
fill 102 68 93 104 68 101 minecraft:gray_concrete keep
setblock 103 67 94 minecraft:sea_lantern keep
setblock 103 67 100 minecraft:sea_lantern keep
setblock 103 65 94 minecraft:oak_sign[rotation=12]{front_text:{messages:['{"text":"S03"}','{"text":"DESGUACE"}','{"text":"MILITECH"}','{"text":"N15 / ALIADO"}']}} keep
# Makeshift shacks: scrap metal walls, tarp roof, sleeping corners and workbenches.
fill 108 65 88 113 65 88 minecraft:weathered_cut_copper keep
fill 108 66 88 113 66 88 minecraft:exposed_cut_copper keep
fill 108 65 89 108 67 92 minecraft:deepslate_bricks keep
fill 113 65 89 113 67 91 minecraft:oxidized_cut_copper keep
fill 108 68 88 113 68 92 minecraft:brown_wool keep
setblock 109 65 89 minecraft:orange_bed[facing=south,part=foot] keep
setblock 109 65 90 minecraft:orange_bed[facing=south,part=head] keep
setblock 111 65 89 minecraft:barrel keep
setblock 111 66 89 minecraft:lantern keep
fill 119 65 88 125 65 88 minecraft:cracked_deepslate_bricks keep
fill 119 66 88 125 66 88 minecraft:cut_copper keep
fill 119 65 89 119 67 92 minecraft:oxidized_cut_copper keep
fill 125 65 89 125 67 92 minecraft:weathered_cut_copper keep
fill 119 68 88 125 68 92 minecraft:gray_wool keep
setblock 120 65 89 minecraft:crafting_table keep
setblock 121 65 89 minecraft:barrel keep
setblock 123 65 89 minecraft:gray_bed[facing=south,part=foot] keep
setblock 123 65 90 minecraft:gray_bed[facing=south,part=head] keep
# Wreck A: broken vehicle hull, exposed chassis, wheels and the physical scrap node.
fill 114 65 90 118 65 90 minecraft:weathered_cut_copper keep
fill 115 65 91 117 65 92 minecraft:gray_concrete keep
fill 115 66 91 116 66 91 minecraft:orange_stained_glass keep
setblock 114 65 91 minecraft:black_concrete keep
setblock 118 65 91 minecraft:black_concrete keep
setblock 114 65 92 minecraft:black_concrete keep
setblock 118 65 92 minecraft:black_concrete keep
setblock 114 65 93 minecraft:raw_iron_block keep
# Wreck B: abandoned equipment, exposed wiring and physical component node.
fill 122 65 105 125 65 105 minecraft:oxidized_cut_copper keep
fill 123 66 105 124 66 105 minecraft:exposed_cut_copper keep
setblock 122 65 106 minecraft:black_concrete keep
setblock 125 65 106 minecraft:black_concrete keep
setblock 123 65 104 minecraft:black_concrete keep
setblock 125 65 104 minecraft:black_concrete keep
setblock 124 65 104 minecraft:observer[facing=west] keep
setblock 121 65 105 minecraft:redstone_block keep
# Sort bins are approached physically by the two salvagers.
setblock 112 65 100 minecraft:barrel keep
setblock 112 66 100 minecraft:lantern keep
setblock 122 65 100 minecraft:barrel keep
setblock 122 66 100 minecraft:lantern keep
# Unsafe debris and hot leaking machinery; traversable alternatives remain.
fill 116 64 100 118 64 101 minecraft:magma_block replace minecraft:coarse_dirt
fill 116 65 102 118 65 102 minecraft:iron_bars keep
setblock 117 66 102 minecraft:redstone_torch keep
fill 108 65 106 110 65 108 minecraft:cracked_deepslate_bricks keep
setblock 110 66 107 minecraft:iron_bars keep
# Q03: separate subterranean micro-colony under U01, dark wet floor and green fixtures.
fill 70 49 110 91 49 124 minecraft:deepslate_tiles keep
fill 70 50 110 91 56 110 minecraft:deepslate_bricks keep
fill 70 50 124 91 56 124 minecraft:deepslate_bricks keep
fill 70 50 111 70 56 123 minecraft:deepslate_bricks keep
fill 91 50 111 91 56 123 minecraft:deepslate_bricks keep
fill 71 56 111 90 56 123 minecraft:deepslate_bricks keep
# Continuous guarded ladder; only the exact certified floor cell is changed.
setblock 90 56 121 minecraft:ladder[facing=west] replace
fill 90 50 121 90 55 121 minecraft:ladder[facing=west] keep
setblock 90 57 121 minecraft:ladder[facing=west] replace
# Liquid channels with green beds, iron pipes and a dry crossing.
fill 81 49 111 83 49 123 minecraft:lime_concrete replace minecraft:deepslate_tiles
fill 81 50 111 83 50 123 minecraft:water keep
fill 80 50 111 80 50 123 minecraft:polished_blackstone_brick_slab[type=top] keep
fill 84 50 111 84 50 123 minecraft:polished_blackstone_brick_slab[type=top] keep
fill 80 50 117 84 50 117 minecraft:polished_blackstone_bricks replace
# Bound the canal so poison remains a choice, not a mandatory entrance tax.
fill 81 50 110 83 50 110 minecraft:deepslate_bricks replace
fill 81 50 124 83 50 124 minecraft:deepslate_bricks replace
# Mutant habitat west of the canal.
setblock 75 50 113 minecraft:brown_mushroom_block keep
setblock 73 50 112 minecraft:warped_nylium keep
setblock 73 51 112 minecraft:warped_fungus keep
setblock 77 50 111 minecraft:warped_nylium keep
setblock 77 51 111 minecraft:warped_fungus keep
setblock 72 50 120 minecraft:crimson_nylium keep
setblock 72 51 120 minecraft:crimson_fungus keep
setblock 78 50 122 minecraft:warped_nylium keep
setblock 78 51 122 minecraft:warped_fungus keep
setblock 73 53 114 minecraft:shroomlight keep
setblock 77 53 120 minecraft:shroomlight keep
setblock 79 54 113 minecraft:glow_lichen[down=true] keep
# Quimiobarones laboratory east of the canal; one guarded route from the ladder.
fill 86 50 111 89 50 111 minecraft:deepslate_bricks keep
setblock 86 51 111 minecraft:brewing_stand keep
setblock 87 51 111 minecraft:cauldron keep
setblock 88 51 111 minecraft:barrel keep
setblock 89 51 111 minecraft:purple_stained_glass keep
fill 87 50 113 89 52 113 minecraft:green_stained_glass keep
setblock 88 53 113 minecraft:shroomlight keep
fill 85 54 111 90 54 111 minecraft:oxidized_cut_copper keep
setblock 85 53 115 minecraft:green_stained_glass keep
setblock 85 54 115 minecraft:sea_lantern keep
setblock 88 50 119 minecraft:oak_sign[rotation=8]{front_text:{messages:['{"text":"Q03"}','{"text":"ZONA PROFUNDA"}','{"text":"QUIMIOBARONES"}','{"text":"NO BEBER"}']}} keep
tellraw @s {"text":"S03/Q03 construidos. Con el resto del mapa completo, ejecuta district audit y district bind.","color":"aqua"}

# Q03 / Blackwater Works: connected containment galleries beneath the eastern road.
# Retain old laboratory and ladder support; open a single controlled passage.
fill 91 50 117 91 53 119 minecraft:air replace minecraft:deepslate_bricks
fill 92 49 110 123 49 124 minecraft:deepslate_tiles keep
fill 92 50 110 123 56 110 minecraft:deepslate_bricks keep
fill 92 50 124 123 56 124 minecraft:deepslate_bricks keep
fill 123 50 111 123 56 123 minecraft:deepslate_bricks keep
fill 92 50 111 92 56 116 minecraft:deepslate_bricks keep
fill 92 50 120 92 56 123 minecraft:deepslate_bricks keep
fill 92 56 111 122 56 123 minecraft:deepslate_bricks keep
# Chamber A: sediment gallery, wide dry service aisles with broken clarifier vats.
fill 93 49 117 105 49 119 minecraft:cracked_deepslate_bricks replace minecraft:deepslate_tiles
fill 94 50 112 98 50 114 minecraft:polished_blackstone keep
fill 94 51 112 98 51 112 minecraft:weathered_cut_copper keep
fill 94 51 114 98 51 114 minecraft:weathered_cut_copper keep
fill 94 51 113 94 51 113 minecraft:weathered_cut_copper keep
fill 98 51 113 98 51 113 minecraft:weathered_cut_copper keep
fill 95 51 113 97 51 113 minecraft:lime_stained_glass keep
fill 94 50 121 99 50 122 minecraft:cracked_deepslate_bricks keep
fill 95 51 121 97 51 121 minecraft:moss_block keep
setblock 97 52 121 minecraft:brown_mushroom keep
fill 101 50 111 104 50 112 minecraft:oxidized_cut_copper keep
fill 102 51 111 103 53 111 minecraft:oxidized_cut_copper keep
fill 102 54 111 104 54 116 minecraft:oxidized_cut_copper keep
setblock 104 54 115 minecraft:shroomlight keep
setblock 95 54 118 minecraft:sea_lantern keep
setblock 100 54 118 minecraft:shroomlight keep
# Thick separation with an offset access lane; no straight shot from entry to inner console.
fill 106 50 111 106 55 123 minecraft:reinforced_deepslate keep
fill 106 50 113 106 53 115 minecraft:air replace minecraft:reinforced_deepslate
fill 105 54 113 107 54 115 minecraft:polished_blackstone keep
setblock 105 53 114 minecraft:sea_lantern keep
setblock 107 53 114 minecraft:sea_lantern keep
fill 108 50 116 110 54 122 minecraft:deepslate_bricks keep
fill 109 51 116 110 51 116 minecraft:green_stained_glass replace minecraft:deepslate_bricks
# Chamber B: failed biological scrubbers and control gantry.
fill 113 49 112 120 49 122 minecraft:polished_deepslate replace minecraft:deepslate_tiles
fill 114 50 111 119 50 112 minecraft:iron_block keep
fill 114 51 111 119 51 111 minecraft:green_stained_glass keep
fill 115 52 111 118 53 111 minecraft:oxidized_cut_copper keep
fill 114 50 121 119 50 122 minecraft:polished_blackstone keep
fill 114 51 122 119 51 122 minecraft:green_stained_glass keep
setblock 116 52 122 minecraft:shroomlight keep
fill 121 50 113 122 50 120 minecraft:polished_blackstone keep
fill 121 51 113 122 51 113 minecraft:oxidized_cut_copper keep
fill 121 51 120 122 51 120 minecraft:oxidized_cut_copper keep
fill 114 54 114 120 54 114 minecraft:chain[axis=x] keep
fill 114 54 120 120 54 120 minecraft:chain[axis=x] keep
setblock 114 53 117 minecraft:sea_lantern keep
setblock 120 53 117 minecraft:sea_lantern keep
# Actual expedition consoles. Existing deep access remains faction-gated.
setblock 88 50 116 minecraft:lodestone keep
setblock 88 51 116 minecraft:oak_sign[rotation=0]{front_text:{messages:['{"text":"BLACKWATER"}','{"text":"CONTAINMENT"}','{"text":"TEAM OPERATION"}','{"text":"Q03"}']}} keep
setblock 120 50 118 minecraft:lodestone keep
setblock 121 52 118 minecraft:oak_sign[rotation=4]{front_text:{messages:['{"text":"SCRUBBER"}','{"text":"CHEMIST R3"}','{"text":"SERUM T2"}','{"text":"LOCAL CONTROL"}']}} keep

# BW-03 fixed organism socket, alternating amber/green control stations.
fill 115 49 116 117 49 118 minecraft:polished_blackstone replace minecraft:polished_deepslate
setblock 116 49 117 minecraft:crying_obsidian replace
setblock 113 50 113 minecraft:lodestone keep
setblock 119 50 120 minecraft:lodestone keep
setblock 113 51 113 minecraft:oak_sign[rotation=4]{front_text:{messages:['{"text":"NORTH BYPASS"}','{"text":"BW-03"}','{"text":"TWO OPERATORS"}','{"text":"12s"}']}} keep
setblock 119 51 120 minecraft:oak_sign[rotation=12]{front_text:{messages:['{"text":"SOUTH BYPASS"}','{"text":"BW-03"}','{"text":"TWO OPERATORS"}','{"text":"12s"}']}} keep
fill 113 49 114 113 49 116 minecraft:yellow_concrete replace minecraft:polished_deepslate
fill 119 49 117 119 49 119 minecraft:lime_concrete replace minecraft:polished_deepslate
