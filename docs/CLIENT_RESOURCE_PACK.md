# Client resource pack

The plugin JAR embeds `UniversalHammer-resource-pack.zip`. On startup the plugin exports it to
`plugins/UniversalHammer/UniversalHammer-resource-pack.zip` (and unpacks it under
`plugins/UniversalHammer/resource-pack/` for inspection) when `resource-pack.auto-export` is enabled.

## Automatic delivery on join (default)

By default the plugin hosts the embedded pack from the server itself and offers it to every player
on join, so **no manual installation is needed**. Look for this line in the server console at startup:

```
Hosting Universal Hammer resource pack at http://127.0.0.1:25566/UniversalHammer-resource-pack.zip (SHA-1 ...)
```

Delivery resolution order:

1. `resource-pack.url` when set (external hosting, see below);
2. otherwise the built-in local HTTP host (`resource-pack.host-local-pack: true`).

The local host listens on `resource-pack.host-port` (default `0` = Minecraft server port + 1, e.g.
25566). **Open that port** in your firewall and router port forwarding, otherwise remote clients
cannot download the pack. The SHA-1 sent to clients is computed from the exact ZIP being served.

The host name in the URL is resolved from `resource-pack.public-host`, then `server.properties`
`server-ip`, then automatically from the player's own connection: same-machine players get
`127.0.0.1`, and LAN players get this machine's matching LAN IP (so joining from another device on
the same network works with no configuration). Internet players cannot be auto-detected this way;
if they connect remotely and the console warns about `127.0.0.1`, set `resource-pack.public-host`
to your server's public IP or domain and restart. The pack is also re-offered to everyone online on
plugin enable and `/hammer reload`, and any player can re-request it with `/hammer pack`.

`resource-pack.required` defaults to `true`: Minecraft still shows its prompt, but declining
disconnects the player, so everyone who stays in game has the pack applied. Set it to `false` only
if you want clients to be allowed to play with the default (broken) checker models.

## Optional external hosting

Host the exported ZIP at an absolute HTTPS URL instead. Set:

```yaml
resource-pack:
  send-on-join: true
  url: "https://example.com/UniversalHammer-resource-pack.zip"
  sha1: "" # blank = computed from the embedded pack
  required: false
```

Use the SHA-1 of the exact hosted file when you set one. `required: false` leaves the choice to the
client; `true` makes acceptance mandatory according to the client's resource-pack policy. Do not put
a local `file:` path or the plugin data-folder path in `url`.

## Manual installation (fallback)

1. Use a matching **Minecraft Java Edition 26.3** client.
2. Download `UniversalHammer-resource-pack.zip` from the project's prerelease, or copy the exported ZIP
   from the server's `plugins/UniversalHammer/` directory to the client computer.
3. In Minecraft Java, open **Settings → Resource Packs → Open Pack Folder**.
4. Put the ZIP in that folder, return to **Resource Packs**, reload the list, and enable
   **Universal Hammer — original weapon models and textures**.
5. Rejoin the server or re-give the hammer with `/hammer give` if the old item is still showing the
   checker. The plugin refreshes an existing held hammer on join, equip, and ability use when possible.

The item uses the namespaced item model `universalhammer:universal_hammer`. Operators receive the same
persistent hammer with `universalhammer:universal_hammer_admin`; this is not a separate item. The `storm`
ability uses the temporary `universalhammer:storm_hammer` item model with the 13 `storm_material_*` textures.
Its oriented cuboid segments use the multi-axis `x`/`y`/`z` rotation format introduced in Minecraft 1.21.11;
use the matching Minecraft Java Edition 26.3 client. Older clients are not supported by this storm model.

## If the black/magenta checker remains

The checker is Minecraft's missing-texture indicator. Check that:

- the pack is enabled in the client's Resource Packs screen (or was accepted on join);
- the client and server are using compatible Minecraft 26.3 versions;
- the downloaded ZIP is the current pack, not an older release;
- the client log does not report a pack download, hash, or format error;
- for auto-delivery: the console shows the `Hosting Universal Hammer resource pack at ...` line, the
  host port is reachable from the client machine (test the URL in a browser), and `public-host`
  matches how players actually reach the server.

Send the client's resource-pack status/log and the server log if it still fails. Structural ZIP/PNG/model
validation cannot certify real-client rendering. No real-client rendering claim is made by the automated
build or Paper startup smoke test.
