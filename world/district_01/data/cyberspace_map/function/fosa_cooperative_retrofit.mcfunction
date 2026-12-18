# Manual additive migration, no replacement.
execute unless block -18 65 54 minecraft:polished_andesite_slab[type=bottom] run return fail
execute unless block -18 65 55 minecraft:polished_andesite_slab[type=bottom] run return fail
execute unless block -18 65 56 minecraft:polished_andesite_slab[type=bottom] run return fail
execute unless block -10 65 58 minecraft:air run return fail
execute unless block -10 66 58 minecraft:air run return fail
execute unless block -9 65 54 minecraft:air run return fail
execute unless block -7 65 54 minecraft:air run return fail
execute unless block -12 65 52 minecraft:air run return fail
execute unless block -11 65 52 minecraft:air run return fail
execute unless block -10 65 52 minecraft:air run return fail
execute unless block -9 65 52 minecraft:air run return fail
execute unless block -8 65 52 minecraft:air run return fail
execute unless block -7 65 52 minecraft:air run return fail
execute unless block -11 65 53 minecraft:air run return fail
execute unless block -9 65 53 minecraft:air run return fail
execute unless block -7 65 53 minecraft:air run return fail
execute unless block -8 65 53 minecraft:air run return fail
execute unless block -11 68 52 minecraft:air run return fail
execute unless block -10 68 52 minecraft:air run return fail
execute unless block -9 68 52 minecraft:air run return fail
execute unless block -8 68 52 minecraft:air run return fail
execute unless block -7 68 52 minecraft:air run return fail
execute unless block -9 67 52 minecraft:air run return fail
execute unless block -13 65 52 minecraft:air run return fail
execute unless block -13 66 52 minecraft:air run return fail
execute unless block -13 65 60 minecraft:air run return fail
execute unless block -12 65 60 minecraft:air run return fail
execute unless block -11 65 60 minecraft:air run return fail
execute unless block -10 65 60 minecraft:air run return fail
execute unless block -9 65 60 minecraft:air run return fail
execute unless block -8 65 60 minecraft:air run return fail
execute unless block -10 65 59 minecraft:air run return fail
execute unless block -10 66 60 minecraft:air run return fail
execute unless block -10 67 60 minecraft:air run return fail
execute unless block -10 68 60 minecraft:air run return fail
execute unless block -12 65 59 minecraft:air run return fail
execute unless block -8 65 59 minecraft:air run return fail
execute unless block -12 66 60 minecraft:air run return fail
execute unless block -14 65 57 minecraft:air run return fail
# La Fosa: food cooperative under an existing roof, not an extra storefront.
# Clear the original decorative bench across the existing doorway only.
fill -18 65 54 -18 65 56 minecraft:air replace minecraft:polished_andesite_slab
# North bank: irrigated beds, low partitions, visible green growth displays.
fill -12 65 52 -7 65 52 minecraft:polished_andesite keep
setblock -11 65 53 minecraft:water_cauldron[level=3] keep
setblock -9 65 53 minecraft:composter keep
setblock -7 65 53 minecraft:composter keep
setblock -8 65 53 minecraft:waxed_cut_copper keep
fill -11 68 52 -7 68 52 minecraft:waxed_cut_copper keep
setblock -9 67 52 minecraft:sea_lantern keep
setblock -13 65 52 minecraft:barrel keep
setblock -13 66 52 minecraft:lantern keep
# South bank: separate clean worktop and enclosed smoker flue.
fill -13 65 60 -8 65 60 minecraft:smooth_stone keep
setblock -10 65 59 minecraft:smoker[facing=north] keep
setblock -10 66 60 minecraft:blast_furnace[facing=north] keep
fill -10 67 60 -10 68 60 minecraft:polished_deepslate keep
setblock -12 65 59 minecraft:barrel keep
setblock -8 65 59 minecraft:cauldron keep
setblock -12 66 60 minecraft:lantern keep
setblock -14 65 57 minecraft:oak_sign[rotation=12]{front_text:{messages:['{"text":"COOPERATIVA"}','{"text":"CULTIVO / COCINA"}','{"text":"06-18 MESA"}','{"text":"PRODUCCION PROPIA"}']}} keep
