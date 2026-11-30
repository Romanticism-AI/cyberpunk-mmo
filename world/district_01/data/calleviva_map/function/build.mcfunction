# Invoke from the Overworld, near 48 65 96, with all 24 chunks loaded.
execute unless dimension minecraft:overworld run return fail
execute unless block 0 64 64 minecraft:air run return fail
execute unless loaded 0 64 64 run return fail
execute unless loaded 0 64 80 run return fail
execute unless loaded 0 64 96 run return fail
execute unless loaded 0 64 112 run return fail
execute unless loaded 16 64 64 run return fail
execute unless loaded 16 64 80 run return fail
execute unless loaded 16 64 96 run return fail
execute unless loaded 16 64 112 run return fail
execute unless loaded 32 64 64 run return fail
execute unless loaded 32 64 80 run return fail
execute unless loaded 32 64 96 run return fail
execute unless loaded 32 64 112 run return fail
execute unless loaded 48 64 64 run return fail
execute unless loaded 48 64 80 run return fail
execute unless loaded 48 64 96 run return fail
execute unless loaded 48 64 112 run return fail
execute unless loaded 64 64 64 run return fail
execute unless loaded 64 64 80 run return fail
execute unless loaded 64 64 96 run return fail
execute unless loaded 64 64 112 run return fail
execute unless loaded 80 64 64 run return fail
execute unless loaded 80 64 80 run return fail
execute unless loaded 80 64 96 run return fail
execute unless loaded 80 64 112 run return fail
function calleviva_map:geometry
setworldspawn 48 65 96
tellraw @s {"text":"Distrito 01 construido. Para vincular los NPC: /calleworkshop bind_map","color":"aqua"}
