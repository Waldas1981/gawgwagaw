# Client resource pack

The plugin embeds `UniversalHammer-resource-pack.zip` in its JAR and exports it to
`plugins/UniversalHammer/UniversalHammer-resource-pack.zip` when `resource-pack.auto-export` is enabled.
It also unpacks the files under `plugins/UniversalHammer/resource-pack/` for inspection.

**A local ZIP is not a client download URL.** Paper cannot automatically push that file to a player.
The custom model therefore requires the pack to be installed on the Minecraft client, or delivered from
an explicitly configured HTTPS URL.

## Manual installation (default)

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

## Optional automatic delivery

Host the exported ZIP at an absolute HTTPS URL. Set:

```yaml
resource-pack:
  send-on-join: true
  url: "https://example.com/UniversalHammer-resource-pack.zip"
  sha1: "the-40-character-SHA-1-of-the-exact-ZIP"
  required: false
```

Use the SHA-1 of the exact hosted file. `required: false` leaves the choice to the client; setting it to
`true` makes acceptance mandatory according to the client's resource-pack policy. Do not put a local
`file:` path or the plugin data-folder path in `url`.

## If the black/magenta checker remains

The checker is Minecraft's missing-texture indicator. Check that:

- the pack is enabled in the client's Resource Packs screen;
- the client and server are using compatible Minecraft 26.3 versions;
- the downloaded ZIP is the current pack, not an older release;
- the client log does not report a pack download, hash, or format error.

Send the client's resource-pack status/log and the server log if it still fails. Structural ZIP/PNG/model
validation cannot certify real-client rendering. No real-client rendering claim is made by the automated
build or Paper startup smoke test.
