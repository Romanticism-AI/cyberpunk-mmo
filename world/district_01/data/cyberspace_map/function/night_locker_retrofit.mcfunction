# Manual additive migration; refuse any modified footprint or blocked access.
execute unless block 36 65 74 minecraft:air run return fail
execute unless block 36 66 74 minecraft:air run return fail
execute unless block 36 67 74 minecraft:air run return fail
execute unless block 36 65 75 minecraft:air run return fail
execute unless block 36 66 75 minecraft:air run return fail
execute unless block 36 67 75 minecraft:air run return fail
execute unless block 37 65 74 minecraft:air run return fail
execute unless block 37 66 74 minecraft:air run return fail
execute unless block 37 65 75 minecraft:air run return fail
execute unless block 37 66 75 minecraft:air run return fail
execute unless block 37 64 74 minecraft:polished_andesite run return fail
execute unless block 37 64 75 minecraft:polished_andesite run return fail
# Mercado: automated overnight ration locker
setblock 36 65 74 minecraft:dispenser[facing=east]
setblock 36 65 75 minecraft:iron_block
setblock 36 66 74 minecraft:cyan_stained_glass
setblock 36 66 75 minecraft:sea_lantern
setblock 36 67 74 minecraft:waxed_cut_copper
setblock 36 67 75 minecraft:waxed_cut_copper
