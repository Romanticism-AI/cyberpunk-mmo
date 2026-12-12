"""Guard authored floating geometry against falling block regressions.

This deliberately forbids new gravity-block placements in all constructors.
It is a conservative authoring rule for the void-world map, not a Minecraft
physics simulator. Native GameTests and the dedicated reboot remain required.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAP = ROOT / "world/district_01/data/cyberspace_map/function"
GEOMETRIES = ("geometry.mcfunction", "housing_geometry.mcfunction",
              "frontier_geometry.mcfunction", "urban_geometry.mcfunction")
GRAVITY = {"sand", "red_sand", "gravel", "suspicious_sand", "suspicious_gravel",
           "anvil", "chipped_anvil", "damaged_anvil", "dragon_egg"}


def falling_placements(lines):
    errors = []
    placements = 0
    for number, line in enumerate(lines, 1):
        tokens = line.strip().split()
        if not tokens or tokens[0].startswith("#"):
            continue
        if tokens[0] in ("fill", "setblock"):
            offset = 7 if tokens[0] == "fill" else 4
            if len(tokens) <= offset:
                raise ValueError(f"invalid placement command on line {number}")
            # Java 1.21.1 setblock has no replace filter; use one-cell fill.
            # Only match the direct block argument form, not sign NBT text.
            if tokens[0] == "setblock" and re.fullmatch(
                    r"setblock\s+\S+\s+\S+\s+\S+\s+\S+\s+replace\s+\S+", line.strip()):
                raise ValueError(f"setblock replace filter is invalid on line {number}; use fill")
            block = re.split(r"[\[{]", tokens[offset], maxsplit=1)[0]
            if not block.startswith("minecraft:"):
                raise ValueError(f"non-vanilla placement on line {number}: {block}")
            placements += 1
            name = block.removeprefix("minecraft:")
            if name in GRAVITY or name.endswith("_concrete_powder"):
                errors.append((number, block))
        elif tokens[0] not in ("tellraw", "setworldspawn"):
            # Constructors are deliberately direct commands. A new wrapper could
            # hide unsupported placement; require explicit review rather than skip.
            raise ValueError(f"unreviewed geometry command on line {number}: {tokens[0]}")
    return placements, errors


class FloatingGeometryTests(unittest.TestCase):
    def test_all_authored_constructors_are_stable(self):
        for name in GEOMETRIES:
            with self.subTest(geometry=name):
                placements, errors = falling_placements((MAP / name).read_text(encoding="utf-8").splitlines())
                self.assertGreater(placements, 0)
                self.assertEqual(errors, [], f"{name}: falling blocks placed in the void world")

    def test_reproduces_frontier_regression(self):
        self.assertEqual(falling_placements([
            "fill 106 64 96 126 64 98 minecraft:gravel replace minecraft:coarse_dirt",
            "setblock 111 64 96 minecraft:andesite replace",
            "setblock 4 65 8 minecraft:red_concrete_powder keep",
            "fill 0 0 0 1 1 1 minecraft:stone replace minecraft:sand",
        ]), (4, [(1, "minecraft:gravel"), (3, "minecraft:red_concrete_powder")]))

    def test_filtered_single_block_placement(self):
        with self.assertRaisesRegex(ValueError, "setblock replace filter"):
            falling_placements(["setblock -47 64 12 minecraft:yellow_concrete replace minecraft:gray_concrete"])
        self.assertEqual(falling_placements([
            "fill -47 64 12 -47 64 12 minecraft:yellow_concrete replace minecraft:gray_concrete",
            "setblock -47 64 12 minecraft:yellow_concrete replace",
        ]), (2, []))

    def test_state_and_comments(self):
        self.assertEqual(falling_placements([
            "# setblock 1 2 3 minecraft:gravel",
            "setblock 1 2 3 minecraft:suspicious_sand[dusted=0] keep",
            'tellraw @s {"text":"minecraft:gravel"}',
        ]), (1, [(2, "minecraft:suspicious_sand")]))

    def test_unreviewed_wrappers_fail_closed(self):
        with self.assertRaisesRegex(ValueError, "unreviewed"):
            falling_placements(["execute positioned 0 0 0 run setblock 1 2 3 minecraft:sand"])


if __name__ == "__main__":
    unittest.main()
