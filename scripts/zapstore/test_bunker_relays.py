import os
import unittest
from contextlib import redirect_stdout
from io import StringIO
from unittest.mock import patch

from bunker_relays import filter_bunker, main


class BunkerRelayTests(unittest.TestCase):
    prefix = "bunker://" + "a" * 64 + "?"
    good = "relay=wss%3A%2F%2Fnrs.primal.net%2F"
    old = "relay=wss://auth.nostr1.com/"

    def test_only_retired_host_is_removed(self):
        fields = ["relay=wss://relay.nip46.com/", "secret=a%2Bb+%26%3D",
                  self.good, "relay=wss://bucket.coracle.social/", "x=%2f"]
        original = self.prefix + "&".join(fields)
        for old in [self.old, "relay=wss%3A%2F%2FAUTH.NOSTR1.COM%3A443%2F",
                    "rel%61y=wss://auth.nostr1.com./path"]:
            mixed = self.prefix + "&".join([old, *fields[:2], old, *fields[2:], old])
            self.assertEqual(filter_bunker(mixed), original)
            self.assertEqual(filter_bunker(original), original)

    def test_other_hosts_and_opaque_fields_are_unchanged(self):
        uri = self.prefix + self.good + "&relay=wss://auth.nostr1.com.example/path&" + self.good
        uri += "&secret=auth.nostr1.com&relay=wss://example.org/auth.nostr1.com"
        self.assertEqual(filter_bunker(uri), uri)

    def test_invalid_or_empty_relay_set_stops_before_execution(self):
        for query in ["", self.old, self.old + "&" + self.old, "secret=test",
                      "relay=ws://example.org", "relay=wss://", "relay=wss://x:bad",
                      self.good + "\n", self.good + "&relay=wss://user@host"]:
            with self.assertRaises(ValueError):
                filter_bunker(self.prefix + query)

    def test_child_only_receives_filtered_environment(self):
        with patch.dict(os.environ, SIGN_WITH=self.prefix + self.old + "&" + self.good,
                        GITHUB_ACTIONS="false"), patch("sys.argv", ["wrapper", "zsp", "publish"]), \
                patch("os.execvp") as execute, redirect_stdout(StringIO()) as output:
            main()
            execute.assert_called_once_with("zsp", ["zsp", "publish"])
            self.assertEqual(os.environ["SIGN_WITH"], self.prefix + self.good)
            self.assertNotIn("bunker://", output.getvalue())


if __name__ == "__main__":
    unittest.main()
