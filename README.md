# novaskin-resourcepack
Minecraft Resourcepack manager that can install single texture files from the web

Download from http://novaskin.me/NovaSkinResourcepackInstaller.exe
Alternatively you can download this repository, create a folder named novaskin inside your minecraft resourcepacks folder and run the command `node server.js` inside the bin folder.

[How to use the Nova Skin resourcepack](http://forum.novaskin.me/t/how-to-use-the-nova-skin-resource-pack/7431)

---

## Modern approaches

The original approach (a local Node.js server the user must install and keep running) is outdated. Two modern alternatives are documented in `examples/`:

### File System Access API (`examples/file-system-access-api/`)

A browser-native API (Chrome/Edge 86+) that lets the website read and write files in a user-selected local folder — no install required.

- User picks their resource pack folder once via the OS folder picker
- The `FileSystemDirectoryHandle` is persisted in IndexedDB, so subsequent visits only require a single browser permission prompt — no folder browsing
- No local server, no background process, no firewall prompts

**Limitation**: Chrome and Edge only. Firefox support is incomplete.

### Fabric Mod (`examples/fabric-mod/`)

A client-side Fabric mod that spins up a small HTTP server (using the JDK's built-in `com.sun.net.httpserver`) while Minecraft is running.

- Endpoints: `GET /texture?path=...`, `PUT /texture?path=...`, `POST /reload`
- `POST /reload` triggers a live in-game resource pack reload via `MinecraftClient.reloadResources()` — useful for resource pack creators
- CORS locked to `https://novaskin.me` only
- Path traversal protection built in
- Works on all browsers since the server is local; requires Fabric mod loader

Built for Minecraft 1.21 + Fabric API. Requires `fabric-loom` to build.
