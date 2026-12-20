import gzip
import hashlib
import unittest
import struct

from migrate_namespace import git_blob_hash, rewrite_nbt, structure, substitutions


def s(x):
    return struct.pack(">H", len(x)) + x


def tag(t, name, value):
    return bytes((t,)) + s(name) + value


def root(*tags):
    return tag(10, b"", b"".join(tags) + b"\0")


class NamespaceTest(unittest.TestCase):
    def setUp(self):
        self.swap, self.find = substitutions("demoexample", "Demoexample")

    def test_spelling_and_only_contained_identity_changes(self):
        self.assertEqual(
            self.swap(b"demoexample:Far_Rift Demoexample DEMOEXAMPLE minecraft:demo"),
            b"riftstrata:Far_Rift Riftstrata RIFTSTRATA minecraft:demo")
        with self.assertRaises(ValueError):
            substitutions("riftstrata", "Riftstrata")

    def test_nested_compound_and_list(self):
        one = tag(8, b"Name", s(b"demoexample:gated"))
        data = root(tag(9, b"palette", b"\x0a" + struct.pack(">i", 1) + one + b"\x00"))
        changed = rewrite_nbt(data, self.swap)
        self.assertIn(s(b"riftstrata:gated"), changed)
        self.assertEqual(rewrite_nbt(changed, self.swap), changed)

    def test_gzip_and_byte_array(self):
        data = root(tag(7, b"private_bytes", struct.pack(">i", 11) + b"demoexample"),
                    tag(8, b"DemoexampleKey", s(b"minecraft:unchanged")))
        result = gzip.decompress(structure(gzip.compress(data), self.swap))
        self.assertIn(b"demoexample", result)
        self.assertIn(b"RiftstrataKey", result)
        unchanged = gzip.compress(root(), mtime=42)
        self.assertEqual(structure(unchanged, self.swap), unchanged)

    def test_mutf8_untouched_and_length_adjusted(self):
        suffix = b"\xc0\x80\xed\xa0\xbd\xed\xb8\x80"
        data = root(tag(8, b"test", s(b"demoexample:" + suffix)))
        self.assertIn(s(b"riftstrata:" + suffix), rewrite_nbt(data, self.swap))

    def test_key_collision_stops(self):
        data = root(tag(1, b"demoexample", b"\x01"), tag(1, b"riftstrata", b"\x02"))
        with self.assertRaisesRegex(ValueError, "collision"):
            rewrite_nbt(data, self.swap)

    def test_malformed_and_trailing_nbt_rejected(self):
        for data in (b"", root()[:-1], root() + b"\x00", root(tag(7, b"x", b"\xff"*4))):
            with self.subTest(data=data), self.assertRaises(ValueError):
                rewrite_nbt(data, self.swap)

    def test_git_blob_hash_domains(self):
        self.assertEqual(git_blob_hash(b"a"), hashlib.sha256(b"blob 1\x00a").hexdigest())


if __name__ == "__main__":
    unittest.main()
