# Manual migration for already built worlds: only continue from an empty
# pre-approved volume (never overwrite a block or existing structure).
execute unless block 20 65 199 minecraft:air run return fail
execute unless block 20 65 200 minecraft:air run return fail
execute unless block 20 66 200 minecraft:air run return fail
execute unless block 20 64 200 minecraft:deepslate_tiles run return fail
execute unless block 18 65 210 minecraft:air run return fail

execute unless block 23 65 196 minecraft:air run return fail
execute unless block 23 66 196 minecraft:air run return fail
execute unless block 23 67 196 minecraft:air run return fail
execute unless block 24 65 196 minecraft:air run return fail
execute unless block 24 66 196 minecraft:air run return fail
execute unless block 24 67 196 minecraft:air run return fail
execute unless block 25 65 196 minecraft:air run return fail
execute unless block 25 66 196 minecraft:air run return fail
execute unless block 25 67 196 minecraft:air run return fail
execute unless block 26 65 196 minecraft:air run return fail
execute unless block 26 66 196 minecraft:air run return fail
execute unless block 26 67 196 minecraft:air run return fail
execute unless block 27 65 196 minecraft:air run return fail
execute unless block 27 66 196 minecraft:air run return fail
execute unless block 27 67 196 minecraft:air run return fail
execute unless block 23 65 200 minecraft:air run return fail
execute unless block 23 66 200 minecraft:air run return fail
execute unless block 23 67 200 minecraft:air run return fail
execute unless block 24 65 200 minecraft:air run return fail
execute unless block 24 66 200 minecraft:air run return fail
execute unless block 24 67 200 minecraft:air run return fail
execute unless block 25 65 200 minecraft:air run return fail
execute unless block 25 66 200 minecraft:air run return fail
execute unless block 25 67 200 minecraft:air run return fail
execute unless block 26 65 200 minecraft:air run return fail
execute unless block 26 66 200 minecraft:air run return fail
execute unless block 26 67 200 minecraft:air run return fail
execute unless block 27 65 200 minecraft:air run return fail
execute unless block 27 66 200 minecraft:air run return fail
execute unless block 27 67 200 minecraft:air run return fail
execute unless block 23 65 197 minecraft:air run return fail
execute unless block 23 65 198 minecraft:air run return fail
execute unless block 23 65 199 minecraft:air run return fail
execute unless block 23 66 197 minecraft:air run return fail
execute unless block 23 66 198 minecraft:air run return fail
execute unless block 23 66 199 minecraft:air run return fail
execute unless block 23 67 197 minecraft:air run return fail
execute unless block 23 67 198 minecraft:air run return fail
execute unless block 23 67 199 minecraft:air run return fail
execute unless block 27 65 197 minecraft:air run return fail
execute unless block 27 65 198 minecraft:air run return fail
execute unless block 27 65 199 minecraft:air run return fail
execute unless block 27 66 197 minecraft:air run return fail
execute unless block 27 66 198 minecraft:air run return fail
execute unless block 27 66 199 minecraft:air run return fail
execute unless block 27 67 197 minecraft:air run return fail
execute unless block 27 67 198 minecraft:air run return fail
execute unless block 27 67 199 minecraft:air run return fail
execute unless block 24 65 197 minecraft:air run return fail
execute unless block 24 65 198 minecraft:air run return fail
execute unless block 24 65 199 minecraft:air run return fail
execute unless block 24 66 197 minecraft:air run return fail
execute unless block 24 66 198 minecraft:air run return fail
execute unless block 24 66 199 minecraft:air run return fail
execute unless block 25 65 197 minecraft:air run return fail
execute unless block 25 65 198 minecraft:air run return fail
execute unless block 25 65 199 minecraft:air run return fail
execute unless block 25 66 197 minecraft:air run return fail
execute unless block 25 66 198 minecraft:air run return fail
execute unless block 25 66 199 minecraft:air run return fail
execute unless block 26 65 197 minecraft:air run return fail
execute unless block 26 65 198 minecraft:air run return fail
execute unless block 26 65 199 minecraft:air run return fail
execute unless block 26 66 197 minecraft:air run return fail
execute unless block 26 66 198 minecraft:air run return fail
execute unless block 26 66 199 minecraft:air run return fail
execute unless block 24 67 197 minecraft:air run return fail
execute unless block 24 67 198 minecraft:air run return fail
execute unless block 24 67 199 minecraft:air run return fail
execute unless block 25 67 197 minecraft:air run return fail
execute unless block 25 67 198 minecraft:air run return fail
execute unless block 25 67 199 minecraft:air run return fail
execute unless block 26 67 197 minecraft:air run return fail
execute unless block 26 67 198 minecraft:air run return fail
execute unless block 26 67 199 minecraft:air run return fail
execute unless block 21 67 199 minecraft:air run return fail
execute unless block 22 67 199 minecraft:air run return fail
execute unless block 21 66 199 minecraft:air run return fail
execute unless block 20 65 199 minecraft:air run return fail
execute unless block 19 65 198 minecraft:air run return fail
execute unless block 19 66 198 minecraft:air run return fail
execute unless block 20 65 197 minecraft:air run return fail
# Drenaje Sur: sealed gravity catchment in the western industrial shed.
# No replacement of the shell, entrance or public lane.
fill 23 65 196 27 67 196 minecraft:weathered_cut_copper keep
fill 23 65 200 27 67 200 minecraft:weathered_cut_copper keep
fill 23 65 197 23 67 199 minecraft:weathered_cut_copper keep
fill 27 65 197 27 67 199 minecraft:weathered_cut_copper keep
fill 24 65 197 26 66 199 minecraft:water keep
fill 24 67 197 26 67 199 minecraft:iron_bars keep
fill 21 67 199 22 67 199 minecraft:waxed_cut_copper keep
setblock 21 66 199 minecraft:chiseled_copper keep
setblock 20 65 199 minecraft:water_cauldron[level=3] keep
setblock 19 65 198 minecraft:barrel keep
setblock 19 66 198 minecraft:lantern keep
setblock 20 65 197 minecraft:oak_sign[rotation=0]{front_text:{messages:['{"text":"DRENAJE SUR"}','{"text":"CAPTACION PLUVIAL"}','{"text":"NO POTABLE"}','{"text":"U02: TRATAR"}']}} keep
