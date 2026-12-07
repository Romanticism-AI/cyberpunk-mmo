import io
import json
import tempfile
import unittest
import zipfile
from pathlib import Path
from check_mod_parity import META
from stage_playtest_server import (PACK, WORLD, CONFIG, EXPECTED, digest,
                                  read_bundle, stage, verify)


def archive(entries):
    stream = io.BytesIO()
    with zipfile.ZipFile(stream, "w") as z:
        for name, value in entries.items():
            z.writestr(name, value)
    return stream.getvalue()


class DedicatedServerTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.client = self.root / "client"
        self.server = self.root / "server"
        (self.client / "mods").mkdir(parents=True)
        (self.client / "config").mkdir()
        self.native = archive({META: '[[mods]]\nmodId="cyberspace"\n'})
        self.tacz = archive({META: '[[mods]]\nmodId="tacz"\n'})
        self.config = json.dumps({"schema": 1, "enabled": True, "assets": EXPECTED})
        self.index = {"formatVersion": 1, "game": "minecraft",
                      "dependencies": {"minecraft": "1.21.1", "neoforge": "21.1.267"},
                      "files": [{"path": "mods/tacz.jar", "fileSize": len(self.tacz),
                                 "env": {"client": "required", "server": "required"},
                                 "hashes": {"sha512": digest(self.tacz)}}]}
        self.pack = {"modrinth.index.json": json.dumps(self.index),
                     "overrides/mods/cyberspace-test.jar": self.native,
                     "overrides/" + CONFIG: self.config}
        self.world = {"pack.mcmeta": "{}"}
        for name in ("build", "preflight", "build_checked", "geometry", "housing_build",
                     "housing_preflight", "housing_geometry", "frontier_build", "frontier_preflight",
                     "frontier_geometry", "urban_build", "urban_preflight", "urban_geometry", "place_native", "place_native_checked", "u01_lower"):
            self.world[f"data/cyberspace_map/function/{name}.mcfunction"] = ""
        self.world.update({f"data/cyberspace_map/structure/district/tile_{x}_{y}.nbt": b"fixture"
                           for x in range(3) for y in range(2)})
        (self.client / "mods/native-renamed.jar").write_bytes(self.native)
        (self.client / "mods/tacz-renamed.jar").write_bytes(self.tacz)
        (self.client / CONFIG).write_text(self.config)
        self.bundle = self.root / "bundle.zip"
        self.build()

    def build(self, bad_hash=False):
        members = {PACK: archive(self.pack), WORLD: archive(self.world), "LEEME.md": b"test"}
        checks = {k: digest(v) for k, v in members.items()}
        if bad_hash:
            checks[PACK] = "0" * 128
        members["sha512.json"] = json.dumps(checks)
        self.bundle.write_bytes(archive(members))

    def payload(self):
        return read_bundle(self.bundle)

    def test_stage_and_verify(self):
        self.assertTrue(stage(self.client, self.server, self.payload())["ok"])
        self.assertTrue(verify(self.client, self.server, self.payload())["ok"])
        self.assertIn("online-mode=true", (self.server / "server.properties").read_text())
        self.assertFalse((self.server / "eula.txt").exists())
        self.assertFalse((self.server / "world/level.dat").exists())

    def test_existing_destination_preserved(self):
        self.server.mkdir()
        sentinel = self.server / "sentinel"
        sentinel.write_text("keep")
        with self.assertRaises(FileExistsError):
            stage(self.client, self.server, self.payload())
        self.assertEqual(sentinel.read_text(), "keep")

    def test_bad_manifest(self):
        self.build(bad_hash=True)
        with self.assertRaisesRegex(ValueError, "checksum"):
            self.payload()

    def test_unexpected_override(self):
        self.pack["overrides/tacz/nd_arsenal/foo"] = b"no"
        self.build()
        with self.assertRaisesRegex(ValueError, "override"):
            self.payload()

    def test_missing_tile(self):
        self.world.pop("data/cyberspace_map/structure/district/tile_2_1.nbt")
        self.build()
        with self.assertRaisesRegex(ValueError, "tiles"):
            self.payload()

    def test_missing_expansion(self):
        self.world.pop("data/cyberspace_map/function/frontier_geometry.mcfunction")
        self.build()
        with self.assertRaisesRegex(ValueError, "incomplete alpha"):
            self.payload()

    def test_spawn_protection_cannot_block_central_services(self):
        stage(self.client, self.server, self.payload())
        path = self.server / "server.properties"
        path.write_text(path.read_text().replace("spawn-protection=0", "spawn-protection=16"))
        with self.assertRaisesRegex(ValueError, "spawn protection"):
            verify(self.client, self.server, self.payload())

    def test_java_rewritten_properties(self):
        stage(self.client, self.server, self.payload())
        path = self.server / "server.properties"
        # Properties.store escapes colons in values, including the generator JSON.
        path.write_text(path.read_text().replace(":", r"\:"))
        self.assertTrue(verify(self.client, self.server, self.payload())["ok"])

    def test_flat_world_and_generator_required(self):
        stage(self.client, self.server, self.payload())
        path = self.server / "server.properties"
        original = path.read_text()
        for wrong in (original.replace("minecraft:flat", "minecraft:normal"),
                      original.replace("generate-structures=false", "generate-structures=true"),
                      original.replace("minecraft:bedrock", "minecraft:stone")):
            path.write_text(wrong)
            with self.assertRaisesRegex(ValueError, "flat world|void generator"):
                verify(self.client, self.server, self.payload())

    def test_escaped_duplicate_authentication_rejected(self):
        stage(self.client, self.server, self.payload())
        path = self.server / "server.properties"
        path.write_text(path.read_text() + r"online\u002dmode:false" + "\n")
        with self.assertRaisesRegex(ValueError, "duplicate server property"):
            verify(self.client, self.server, self.payload())

    def test_wrong_client_native(self):
        (self.client / "mods/native-renamed.jar").write_bytes(archive({META: '[[mods]]\nmodId="cyberspace"\n', "changed": "yes"}))
        with self.assertRaisesRegex(ValueError, "native JAR"):
            stage(self.client, self.server, self.payload())
        self.assertFalse(self.server.exists())

    def test_wrong_client_tacz(self):
        (self.client / "mods/tacz-renamed.jar").write_bytes(archive({META: '[[mods]]\nmodId="tacz"\n', "changed": "yes"}))
        with self.assertRaisesRegex(ValueError, "TaCZ"):
            stage(self.client, self.server, self.payload())
        self.assertFalse(self.server.exists())

    def test_client_extra_mod(self):
        (self.client / "mods/extra.jar").write_bytes(archive({META: '[[mods]]\nmodId="extra_mod"\n'}))
        with self.assertRaisesRegex(ValueError, "exactly"):
            stage(self.client, self.server, self.payload())

    def test_changed_client_config(self):
        (self.client / CONFIG).write_text('{"enabled":false}')
        with self.assertRaisesRegex(ValueError, "configuration differs"):
            stage(self.client, self.server, self.payload())

    def test_changed_server_config(self):
        stage(self.client, self.server, self.payload())
        (self.server / CONFIG).write_text('{"enabled":false}')
        with self.assertRaisesRegex(ValueError, "server arsenal"):
            verify(self.client, self.server, self.payload())

    def test_changed_server_world(self):
        stage(self.client, self.server, self.payload())
        (self.server / "world/datapacks" / WORLD).write_bytes(b"wrong")
        with self.assertRaisesRegex(ValueError, "datapack differs"):
            verify(self.client, self.server, self.payload())

    def test_disabled_authentication(self):
        stage(self.client, self.server, self.payload())
        path = self.server / "server.properties"
        path.write_text(path.read_text().replace("online-mode=true", "online-mode=false"))
        with self.assertRaisesRegex(ValueError, "authentication"):
            verify(self.client, self.server, self.payload())

    def test_server_extra_mod(self):
        stage(self.client, self.server, self.payload())
        (self.server / "mods/extra.jar").write_bytes(archive({META: '[[mods]]\nmodId="extra_mod"\n'}))
        with self.assertRaisesRegex(ValueError, "missing on client"):
            verify(self.client, self.server, self.payload())

    def test_unsafe_external_path(self):
        self.index["files"][0]["path"] = "mods/../escape.jar"
        self.pack["modrinth.index.json"] = json.dumps(self.index)
        self.build()
        with self.assertRaisesRegex(ValueError, "unsafe external path"):
            self.payload()

    def test_duplicate_json(self):
        self.pack["overrides/" + CONFIG] = '{"schema":1,"schema":1,"enabled":true,"assets":{}}'
        self.build()
        with self.assertRaisesRegex(ValueError, "duplicate JSON"):
            self.payload()


if __name__ == "__main__":
    unittest.main()
