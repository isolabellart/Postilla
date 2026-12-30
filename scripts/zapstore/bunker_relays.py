"""Run the Zapstore signer without the retired NIP-46 endpoint."""
import os
import re
import sys
from urllib.parse import unquote_plus, urlsplit


def filter_bunker(uri):
    # zsp v2.0.1 waits for EOSE on every signer relay, even after HTTP 410.
    # Retain raw query fields (especially the opaque secret), order and duplicates.
    prefix, _, query = uri.partition("?")
    if (not re.fullmatch(r"bunker://[0-9a-fA-F]{64}", prefix)
            or "#" in uri or any(ord(c) < 32 or ord(c) == 127 for c in uri)):
        raise ValueError
    kept = []
    has_relay = False
    for field in query.split("&"):
        name, _, raw_value = field.partition("=")
        if unquote_plus(name) == "relay":
            value = unquote_plus(raw_value, errors="strict")
            if any(c.isspace() or ord(c) < 32 for c in value):
                raise ValueError
            relay = urlsplit(value)
            if (relay.scheme != "wss" or not relay.hostname or relay.username is not None
                    or relay.fragment or relay.port == 0):
                raise ValueError
            if relay.hostname.rstrip(".") == "auth.nostr1.com":
                continue
            has_relay = True
        kept.append(field)
    if not has_relay:
        raise ValueError
    return prefix + "?" + "&".join(kept)


def main():
    try:
        original = os.environ.pop("SIGN_WITH")
        filtered = filter_bunker(original)
    except (KeyError, ValueError):
        sys.exit("Invalid Bunker configuration or no remaining WSS relay. Stopping.")
    if filtered != original:
        # Register the derived credential only with the GitHub runner.
        if os.environ.get("GITHUB_ACTIONS") == "true":
            print("::add-mask::" + filtered.replace("%", "%25"), flush=True)
        print("Skipped retired NIP-46 relay auth.nostr1.com.", flush=True)
    os.environ["SIGN_WITH"] = filtered
    os.execvp(sys.argv[1], sys.argv[1:])


if __name__ == "__main__":
    main()
