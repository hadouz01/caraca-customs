# Next update guide: in-game Wiki editor

Step-by-step plan for editing the Caracatron Wiki's guides in game, images, GIFs and videos included: any player for
their own profile, the singleplayer host (in creative) or a server moderator for the whole world. Nothing here is implemented yet; every file, class and method name is a
suggestion that follows the existing naming (`CaracatronWikiGuides`, `CaracatronScanSpeedPayload`,
`Caracatron.canChangeSettings`...). Rename freely.

Suggested version: one **patch** ("Wiki editor", a new kind of feature). Image upload is part of the same patch.

---

## 0. What exists today (read this first)

- Guides are **client only**. `CaracatronWikiGuides.load()` reads `assets/<ns>/caracatron_wiki/*.json` from the
  resource manager, then `config/caraca_customs/wiki/*.json` from the **player's own** game folder. A dedicated server
  never sees them, and two players can have different guides.
- So "a moderator edits a guide" needs a third layer the **server** owns and **syncs** to everyone. That's the core of
  this update; the editor screen is just the way to write into that layer.
- A guide is plain JSON. `CaracatronWikiGuides.parse` / `block` turn it into `CaracatronWikiGuide` +
  `CaracatronWikiBlock`. Keep JSON as the format moving over the network and to disk: the editor edits a `JsonObject`
  and the existing parser keeps being the one reader. No second model to keep in sync.
- Texts (`CaracatronWikiText`) are a string/lang key or `{"en_us": ..., "pt_br": ...}`. `styled` only knows
  `**bold**` and `{type:x}`.
- `CaracatronWikiBlock.Image` only draws a texture that already exists in a resource pack (`texture`, `width`, `height`,
  `scale`). Uploaded images need a new block, since their texture only exists at runtime.
- Payload limits in 1.21.1: **C2S custom payloads max 32 767 bytes**, S2C max 1 MiB. Images must go in chunks.
- `NativeImage.read` only accepts PNG (it validates the PNG header). JPEG and GIF have to be decoded with
  `javax.imageio.ImageIO` (in the JDK, works headless) and re-encoded as PNG.

---

## 1. Permission

Two levels:
- **Profile** edits (2.3): **everyone**. They only change the player's own screen and never touch the server, so the
  editor opens for any player and saves to the profile.
- **World** edits: the singleplayer host in creative or a moderator, checked by the server as below.

Server side, in `caracatron/Caracatron.kt` (next to `canChangeSettings`, which is ops **or** the singleplayer host
and doesn't look at the game mode):

```kotlin
fun canEditWiki(player: ServerPlayer): Boolean
```

- Singleplayer host (`player.server.isSingleplayerOwner(player.gameProfile)`) → `player.isCreative`.
  Check this **first**: a singleplayer world with cheats on gives the host level 4, so `hasPermissions(2)` alone would
  let them edit in survival, which isn't what you asked.
- Everyone else (dedicated server, LAN guests) → `player.hasPermissions(OPERATOR_LEVEL)` (2).

Client mirror `canEditWorldWiki()` (only for enabling the world checkbox, the server always re-checks), in the editor:
`minecraft.singleplayerServer != null` → `player.isCreative`; else `player.hasPermissions(2)`.
Game mode changes while the screen is open: just read it every frame, it's a field access.

---

## 2. Server storage (common code)

New package `caracatron/wiki/` (common, no `net.minecraft.client`). Suggested classes:

### 2.1 `WikiStore` (object)

Folder: `server.getWorldPath(LevelResource.ROOT).resolve("caraca_customs").resolve("wiki")`, with:

```
guides/<id>.json        edited or new guides (same JSON as the built-in ones)
guides/<id>.removed     tombstone: hides a built-in / resource pack guide with that id
images/<hash>.png       processed image (still image, or the GIF's frame atlas)
images/<hash>.json      image metadata (see 4.4)
```

Per world means singleplayer worlds each have their own edits, and a server keeps them with its world backups.
For edits that should follow the player to every world, there's the profile scope (2.3).

Methods:
- `load(server)` on `SERVER_STARTED`: reads both folders into memory (`Map<String, String>` of raw JSON,
  `Set<String>` of removed ids, image metadata by hash).
- `save(id, json)`, `remove(id)` (writes the tombstone and deletes `guides/<id>.json`), `reset(id)` (deletes both,
  so the built-in comes back).
- `cleanImages()` on start: deletes images no guide references (search every guide's JSON for `"upload": "<hash>"`).
  Keeps the folder from growing forever.
- Writes go through a temp file + `Files.move(..., ATOMIC_MOVE)` so a crash never leaves half a guide.

### 2.3 World or profile (the editor's checkbox)

Every save picks a **scope**:

| Scope | Where | Who sees it | Needs the server |
|---|---|---|---|
| World | `<world>/caraca_customs/wiki/` (2.1) | everyone in that world/server | yes (payloads of section 3) |
| Profile | `config/caraca_customs/wiki/` of the player's own game folder | only that player, in **every** world and server they join with this instance | no |

The profile folder is the one `CaracatronWikiGuides.CONFIG_FOLDER` already reads, so profile guides need no new reader:
the editor just writes `<id>.json` there (and `<id>.removed` for hidden guides, which the loader has to start
honoring for this layer too). Profile images go to `config/caraca_customs/wiki/images/<hash>.png` + `.json`, never
uploaded.

New client object `client/gui/caracatron/wiki/edit/WikiProfileStore` with the same `save` / `remove` / `reset` as
`WikiStore`, writing with the same temp file + atomic move. `WikiValidator` is common code, so the client runs it too
before writing a profile guide (a broken file would only be skipped and logged, but better to catch it in the editor).

A world guide wins over a profile guide with the same id (3, loader order). When the editor saves a guide to the
other scope than the one it came from, ask with a `ConfirmScreen` whether to also remove it from where it was;
otherwise the world copy keeps hiding the profile one.

When a **world** save has `upload` blocks whose images were processed into the profile folder, upload the ones the
server doesn't have first (the save payload answers with the missing hashes, see 3), then save again.

### 2.2 `WikiValidator` (object)

The server must never trust the client's JSON. Before saving:
- Size cap on the raw string (like 64 KiB per guide) and a block count cap (like 200).
- `id` matches `[a-z0-9_]{1,64}` (it becomes a file name).
- Parses as an object, has `title`, `content` is an array, every block `type` is one of the known ones
  (`title`, `text`, `space`, `crafting`, `recipe`, `items`, `entry`, `image`, `upload`).
- Every `upload` block points at an image hash the server already has.
- Doesn't need Minecraft's client classes: only Gson. Keep the rich parsing in the client's `CaracatronWikiGuides`.

---

## 3. Networking

All in `network/`, one file each, same shape as `CaracatronScanSpeedPayload` (data class + `TYPE` + `CODEC`), registered
in `ServerNetworkHandler` / `ClientNetworkHandler`.

| Payload | Way | Content |
|---|---|---|
| `CaracatronWikiSyncPayload` | S2C | `guides: Map<String, String>` (raw JSON), `removed: Set<String>`, `canEdit: Boolean` |
| `CaracatronWikiGuidePayload` | S2C | one change: `id`, `json: String?` (`null` = reset), `removed: Boolean` |
| `CaracatronWikiSavePayload` | C2S | `id`, `json` (chunk it too if you raise the 64 KiB cap past 30 000 bytes). World scope only |
| `CaracatronWikiSaveResultPayload` | S2C | `id`, `error: String?` (lang key), `missingImages: List<String>` (upload these, then save again) |
| `CaracatronWikiDeletePayload` | C2S | `id`, `reset: Boolean` (reset = bring the built-in back, else hide it) |
| `CaracatronWikiImageUploadPayload` | C2S | `uploadId: Int`, `index`, `total`, `bytes` (≤ 30 000), `meta` only on index 0 |
| `CaracatronWikiImageUploadedPayload` | S2C | `uploadId`, `hash: String?`, `error: String?` (lang key) |
| `CaracatronWikiImageRequestPayload` | C2S | `hash` |
| `CaracatronWikiImagePayload` | S2C | `hash`, `index`, `total`, `bytes` (≤ 512 KiB), `meta` on index 0 |

Flow:
- **Join** (`ServerPlayConnectionEvents.JOIN`, where the config sync already goes): send the sync payload. JSON guides
  are small, one packet is fine; if it ever goes past ~900 KiB, split it per guide.
- **Save/delete**: check `canEditWiki`, validate, store, then send `CaracatronWikiGuidePayload` to **every** player
  (`server.playerList.players`), so open Wikis update.
- **Upload**: server keeps a `Map<UUID, Upload>` (per player, one at a time), appends chunks in order, drops the upload
  if a chunk is out of order, the total passes the cap (see 4.5) or nothing arrives for 30 s
  (check on `END_SERVER_TICK` every second or so). On the last chunk: decode on a background thread
  (`Util.backgroundExecutor()`), re-check everything (4.5), hash, write, answer on the server thread
  (`server.execute`).
- **Download**: client asks only for hashes it doesn't have cached (5.2), server sends chunks. Rate-limit per player
  (like 8 requests at once) so nobody can make the server stream images in a loop.

Client receiver: `CaracatronWikiServerGuides` (client object) keeps the latest map and removed set, cleared on
`ClientPlayConnectionEvents.DISCONNECT`. If the Wiki screen is open when a change arrives, call its `init` path again
(`minecraft.screen as? CaracatronWikiScreen` → a new `reload()` that does what `init` does today, keeping selection).

### Loader change (`CaracatronWikiGuides.load`)

Order becomes: resource packs → profile (`config/caraca_customs/wiki/`, minus its `.removed` ids) → **world guides**
from the server (replace by id) → remove every id in the world's `removed`. The world layer is last so what a moderator
wrote is what everyone sees. Parse the server JSON with
the same `parse(id, JsonParser.parseString(json).asJsonObject)`.

Keep the raw JSON of every loaded guide somewhere (`CaracatronWikiGuide` gets a `source: JsonObject` property, or the
loader keeps a `Map<String, JsonObject>`), since the editor starts from it. Also keep **where** it came from
(`BUILT_IN`, `LOCAL`, `SERVER`), so the editor knows when "Reset to default" makes sense.

---

## 4. Images and GIFs

### 4.1 Picking the file (client)

Two ways, both cheap:
- **Drag and drop**: override `Screen.onFilesDrop(List<Path>)` in the editor screen (vanilla uses it for resource packs).
- **Button**: `org.lwjgl.util.tinyfd.TinyFileDialogs.tinyfd_openFileDialog(title, defaultPath, filters, "Images", false)`
  (LWJGL ships it with Minecraft). Filters through `MemoryStack.stackPush()` + `stack.mallocPointer(n)` with
  `*.png`, `*.jpg`, `*.jpeg`, `*.gif`, plus `*.mp4`, `*.mkv` only while FFmpeg is found (4.6). It blocks the
  render thread while the dialog is open, which is acceptable for an editor (and required on macOS).

Reject still images over ~25 MB on disk before reading them. Videos can be big (a 30 s 1080p mp4 is easily 50 MB), and
they're never read whole into memory (4.6), so give them a higher cap, like 1 GB, only to avoid mistakes.

### 4.1.1 Picking the 10 seconds (animations longer than 10 s)

Right after a GIF or video is picked, **before** decoding any frame, read only its total duration (4.2 for GIFs, 4.6 for
videos) and show, in the `upload` block's fields:

- "Duration: 30.0 s" (`wiki.editor.image.duration`).
- A number field "Start at (seconds)" (`wiki.editor.image.start`), one decimal, from `0` to `duration - 10`.
  Typing past the limits clamps it when the field loses focus; an invalid value turns the text red and disables
  "Process". With 10 s or less the field is disabled at 0 and the whole animation is used.
- A line under it with the window that will be used: "From 12.5 s to 22.5 s" (`wiki.editor.image.window`), updated
  while typing.
- A "Process" button that starts 4.2/4.3 (or 4.6) with that window. No in-game preview of the video is needed; the
  result shows in the live preview once processed, and picking another start second just processes again.

Keep `start` in the block while editing (`CaracatronWikiBlock.Upload` doesn't need it, it's only editor state), so
reopening the field shows what was used. The window is always `[start, start + 10 s)`, cut to the end of the file.

### 4.2 Decoding (client, background thread)

New client object `client/gui/caracatron/wiki/edit/WikiImageProcessor`. Run it with
`CompletableFuture.supplyAsync(..., Util.backgroundExecutor())` and show the loading wheel meanwhile (the same dots
`CaracatronScreen.renderLoading` draws; move them to a shared helper if you want them here too).

- **PNG / JPEG**: `ImageIO.read(file)`. Convert to `TYPE_INT_ARGB` (JPEG comes as RGB, some PNGs as indexed).
- **GIF**: `ImageIO.getImageReadersByFormatName("gif").next()`, `reader.input = ImageIO.createImageInputStream(file)`,
  then for each `i` in `0 until reader.getNumImages(true)`:
  - `reader.read(i)` gives the **raw frame**, which may be only a patch of the canvas.
  - `reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0")`:
    `ImageDescriptor` → `imageLeftPosition`, `imageTopPosition`; `GraphicControlExtension` → `delayTime` (hundredths
    of a second; browsers treat 0 and 1 as 10, do the same) and `disposalMethod`.
  - Canvas size from `reader.getStreamMetadata()` tree `javax_imageio_gif_stream_1.0` → `LogicalScreenDescriptor`.
  - Compose on a canvas `BufferedImage`: draw the patch at its position, snapshot the canvas as the frame, then apply the
    disposal (`restoreToBackgroundColor` → clear the patch area, `restoreToPrevious` → put back the canvas from before
    this frame, `none`/`doNotDispose` → keep). Skipping this is the classic bug: most optimized GIFs turn into garbage.
- **Duration only** (for 4.1.1): loop `reader.getImageMetadata(i)` and sum the delays without calling `reader.read(i)`.
  It doesn't decode pixels, so even a long GIF answers fast.
- **With a start second**: frames before the window still have to be **composed** (a frame after the start may only
  draw the part that changed since frame 0), but they're not kept. Walk from frame 0, compose every frame, and only
  snapshot the ones whose time falls in `[start, start + 10 s)`. Stop reading once past the window.

### 4.3 Making it light

Your rules: GIFs last **10 s** at most, must not hurt performance, and images fit a box picked by their shape:

| Shape | Box (width × height) | Animation box (half) |
|---|---|---|
| Landscape or square (`width >= height`) | **854 × 480** | 427 × 240 |
| Portrait (`width < height`) | **400 × 600** | 200 × 300 |

Put both in one common place (like `WikiImageLimits.boxOf(width, height, animated)`), since the client processing, the
FFmpeg scale (4.6), the server checks (4.5) and the hover tooltip (5.4) all use it.

Still images:
- Scale down (never up) to fit the box keeping the ratio. Use a good downscale: halve repeatedly with
  `RenderingHints.VALUE_INTERPOLATION_BILINEAR` until close, then one final step (one big bilinear step looks jagged).
- Re-encode as PNG (`ImageIO.write(image, "png", ...)`). This also strips EXIF/metadata.

GIFs:
- Longer than 10 s → only the window picked in 4.1.1 is used.
- **Resample to a fixed rate**: 10 fps (100 ms per frame) is plenty for a guide; for each 100 ms step of the window take
  the frame showing at that moment. That caps an animation at 100 frames, whatever its original frame rate. Videos
  arrive already at 10 fps (4.6).
- **Merge identical neighbors** (compare the `IntArray` of pixels): one frame with a longer delay instead of several.
  Keep a `delays: IntArray` per frame.
- **Pixel budget**: frames × width × height ≤ ~4 194 304 (16 MB of RGBA in VRAM, worst case). Scale every frame by
  `sqrt(budget / (frames × w × h))` when over, and never past the animation box of the table (half of the still one). The tooltip shows it upscaled with linear filtering, which looks fine for GIF-style content.
- **One texture**: pack the frames into a grid atlas (`columns = ceil(sqrt(frames))`), keeping both sides ≤ 4096
  (safe on every GPU). One PNG, one `DynamicTexture`, one bind per draw; drawing a frame is just a different UV.

### 4.4 Metadata

Small JSON next to the PNG (and sent in the payload's `meta` on chunk 0):

```json
{ "width": 240, "height": 180, "frames": 37, "columns": 7, "delays": [100, 300, 100, ...] }
```

`width`/`height` are the **frame** size. Still images: `frames` 1, no `delays`. A GIF and a video end up in the same
format, so nothing after this point knows (or cares) which one it came from.

### 4.6 Videos (.mp4, .mkv)

Videos are **optional** (user rule): Java can't decode them by itself, and mp4/mkv can hold many codecs (H.264, H.265,
VP9, AV1...), so the mod doesn't bundle a decoder. It only uses **FFmpeg** when it's already installed on the player's
PC (`ffprobe` / `ffmpeg` run with `ProcessBuilder`). Without it, videos can't be read at all, and the player has to
turn the video into a GIF of up to 10 seconds outside the game. GIFs never need FFmpeg (`ImageIO` reads them), so the
start second of 4.1.1 keeps working for long GIFs either way.

Nothing is added to the mod's jar: no JCodec, no JavaCV.

Detection in a client object `client/gui/caracatron/wiki/edit/WikiVideoDecoder`:
- Look for `ffmpeg` / `ffprobe` on the `PATH` (run `ffmpeg -version` once, cache the result for the session), or in a
  path set in a new **personal** config field `wikiFfmpegPath` (empty = `PATH`; add it to
  `DynamicConfig.keepPersonalChoices`, since it's a path on that player's PC, plus a Mod Menu text field in the
  Caracatron 3000 tab with tooltip lines in en_us/pt_br/pt_pt).
- Not found → `*.mp4`/`*.mkv` stay out of the file dialog, and a dropped video shows `wiki.editor.video.no_ffmpeg`
  ("This video can't be read here. Turn it into a GIF of up to 10 seconds outside the game, or install FFmpeg to use
  videos"). The `upload` block's fields show the same hint in gray under "Choose image…", so the player knows before
  trying.
- FFmpeg found but the file fails (unknown codec, broken file, timeout) → `wiki.editor.video.failed` with the same GIF
  hint.

Duration (for 4.1.1) and the frame size (to pick the box of 4.3), in one call:

```
ffprobe -v error -select_streams v:0 -show_entries format=duration:stream=width,height -of json <file>
```

Phone videos are often stored landscape with a rotation tag: also read `side_data_list[].rotation` from the same JSON
(add `stream_side_data` to the entries) and swap width/height when it's ±90, or a portrait video gets the landscape
box. FFmpeg already applies the rotation when extracting.

Frames of the window, straight to the right rate and size, no audio (`<w>` × `<h>` = the animation box):

```
ffmpeg -v error -ss <start> -t 10 -i <file> -an -vf "fps=10,scale='min(<w>,iw)':'min(<h>,ih)':force_original_aspect_ratio=decrease"
       <temp>/frame_%03d.png
```

- `-ss` **before** `-i` seeks fast instead of decoding everything up to the start.
- `<temp>` = `Files.createTempDirectory("caraca_wiki")`, deleted after reading (also on failure, in a `finally`).
- Read the PNGs in name order with `ImageIO.read` and continue at 4.3's "merge identical neighbors", every delay 100 ms.
- Run the process off the render thread, read its stderr for the error message, and `destroyForcibly()` it after ~60 s
  or when the editor closes, so a stuck FFmpeg never stays alive. Pass every argument as its own list item in
  `ProcessBuilder` (never one shell string): file names with spaces or quotes then just work, and can't run anything.

### 4.5 Server checks

Don't trust the client's processing either:
- Total upload ≤ ~4 MB, else drop it.
- `ImageIO.read` the PNG on the server (background thread): it must decode, be `columns × width` wide and
  `ceil(frames / columns) × height` tall, frame size inside its box (4.3, still or animation box by `frames`), `frames` ≤ 100, sum of `delays` ≤ 10 000.
- Hash = SHA-1 of the PNG bytes (`MessageDigest.getInstance("SHA-1")`), hex. Same image uploaded twice → same file.
- Optional world cap (like 128 MB in `images/`) with `wiki.editor.image.storage_full`.

### 4.6 Guide JSON for uploaded images

New block type, so the resource-pack `image` keeps working as it does:

```json
{ "type": "upload", "upload": "3f2a…e9", "caption": { "en_us": "…", "pt_br": "…" } }
```

`caption` is optional. Width/height come from the metadata, so the guide can't lie about them.
Add `CaracatronWikiBlock.Upload(hash: String, caption: CaracatronWikiText?)` to the sealed class and its `"upload"` case
in `CaracatronWikiGuides.block`.

---

## 5. Showing uploaded images (client)

### 5.1 `CaracatronWikiImages` (client object)

- `textureOf(hash): Entry?` where `Entry(location, meta, state)`; `state` = loading / ready / failed.
- First call: look in the cache (5.2); if missing, send `CaracatronWikiImageRequestPayload` once and return loading.
- Ready: `NativeImage.read(bytes)` → `DynamicTexture(image)` → `minecraft.textureManager.register(location, texture)`
  with `location = CaracaCustoms.id("wiki_upload/$hash")`. Photos look better with
  `texture.setFilter(true, false)` (linear, no mipmaps), since the panel shows them a lot smaller than they are.
- Release (`textureManager.release(location)`) on disconnect, and keep at most ~24 alive (LRU through a
  `LinkedHashMap(accessOrder = true)`), so scrolling a big wiki doesn't fill the VRAM.

### 5.2 Disk cache

`<gameDir>/caraca_customs/wiki_cache/<hash>.png` + `.json`. Content-addressed, so it's safe to share between servers
and never goes stale. Delete files older than 30 days on client start if you want it to stay small.

### 5.3 Drawing on the panel (`CaracatronWikiContent`)

New `UploadPiece(top, block)`:
- Fit the frame into the panel: width ≤ `WIDTH` (252 font units = 126 GUI px), height ≤ a cap like 200 units, keep the
  ratio, never upscale past 2× (a 16 × 16 image shouldn't fill the panel).
- Current frame: `t = Util.getMillis() % sum(delays)`, walk the delays to the frame index; `u = (index % columns) *
  width`, `v = (index / columns) * height`. Precompute the cumulative delays once per image, not per frame.
- `context.blit(location, x, y, drawW, drawH, u, v, width, height, atlasW, atlasH)`.
- Loading: the dots/wheel in a box of the right size if the metadata is known, a fixed placeholder otherwise. The
  height of the piece must not change when it finishes loading, or the scroll jumps: reserve the height from the
  metadata (it comes on chunk 0, or from the cache).
- Caption: centered text under it, like `show_name` on recipes.
- Add a hotspot like the item ones (`Hotspot` gets a `hash: String?` or a second list `imageHotspots`), so the screen
  knows the mouse is over a picture.

### 5.4 Hover tooltip (`CaracatronWikiScreen.renderTooltips`)

When `content?.imageAt(x, y)` returns a hash:
- Box: fit the frame into its still image box (**854 × 480** landscape/square, **400 × 600** portrait, 4.3) keeping
  the ratio, upscaling animations up to it, then into the screen (`width - 16`, `height - 16`): at GUI scale 2 on a
  1080p window the screen is 960 × 540, so landscape images fit nearly whole and portrait ones get capped by the
  height. The box follows the image's shape, like the growth stage preview.
- Position like `CaracatronGrowthStages.renderFittedPreview`: 12 px right of the mouse, left when it doesn't fit,
  clamped vertically. Reuse its math (move the "fit + side" part to a small shared helper instead of copying it).
- `TooltipRenderUtil.renderTooltipBackground(context, x, y, w, h, 400)`, then the image at z 401 (pose translate), same
  frame clock as the panel so both animate together.
- Return early so the item tooltip doesn't draw on top.

---

## 6. Rich text (`CaracatronWikiText.styled`)

Today it splits on `**`. Replace that with a small tokenizer (one pass over the string, a `Style` stack) supporting:

| Markup | Result |
|---|---|
| `**text**` | bold (keep it, every built-in guide uses it) |
| `*text*` | italic (check `**` before `*`) |
| `__text__` | underline |
| `~~text~~` | strikethrough |
| `{color:#RRGGBB}text{/color}` | color (`TextColor.fromRgb`) |
| `{font:large}text{/font}` | font, see below |
| `{type:water}`, `{item:ns:id}`, placeholders | unchanged |

Fonts: a short whitelist mapped to `ResourceLocation`s, so a guide can't name a font that doesn't exist:
`default` → `minecraft:default`, `uniform` → `minecraft:uniform`, `large` → `CobblemonResources.DEFAULT_LARGE`,
`enchanting` → `minecraft:alt`, `illager` → `minecraft:illageralt`. Unknown names are written as plain text.

Two things to watch:
- `CaracatronWikiContent` splits the text on `\n` **before** styling. A `{color}` opened on one line and closed on the
  next would be lost. Either style the whole text and split the component per line, or let the tokenizer carry the
  open styles over to the next paragraph.
- `CaracatronWikiScreen.fit` and the search normalize titles: strip the markup there (`CaracatronWikiText.plain()`), or
  "**Bold**" shows the asterisks in the list.

---

## 7. The editor (on the Caracatron's Wiki page)

New package `client/gui/caracatron/wiki/edit/` for the editor's helpers (draft, text area, item picker). There's no new
screen: everything happens on `CaracatronWikiScreen`, inside the Caracatron's frame (7.2).

### 7.1 Entry points on the Wiki page (`CaracatronWikiScreen`)

Both are drawn for every player, since anyone can save to their profile (section 1). They live in the guide list
(`renderList`), nothing goes on the guide bar or the search bar.

**Edit button at the end of each row**

Row today (coordinates relative to the row, which is `ROW_WIDTH` 133 × `ROW_HEIGHT` 12): category icon at 3, subject
at 13, name from `ROW_NAME_X` 26 cut at `ROW_NAME_WIDTH` 103, so it ends at 129. The button takes the end of the row:

- New constants: `ROW_EDIT_X = 124` (14 px `icons/wiki/edit_icon.png` drawn at half size, 7 px, so 124–131),
  `ROW_EDIT_Y = 2.5` (centered on the 12 px row; draw with a `Float` like `categoryIcon` does), and a hit area of
  9 × 10 from (123, 1).
- **Cut the name first:** `ROW_NAME_WIDTH` becomes `ROW_EDIT_X - 2 - ROW_NAME_X` = 96, so the name (and its scissor)
  ends 2 px before the pencil. `fit` and the row tooltip already use `ROW_NAME_WIDTH`, so names that now get cut show
  their full title on hover with no extra code. Update the CLAUDE.md note ("row: x 26–129, `ROW_NAME_WIDTH` 103").
- Icon tinted with `textColors.title`, like the category icon of the row; while the mouse is over its hit area, a
  `CaracatronDrawer.HOVER_COLOR` box behind it (the same hover box the selects use).
- New `editButtonAt(x, y): Int` (row index or -1), built on `rowAt` plus the hit area. In `mouseClicked`, check it
  **before** the row selection, so clicking the pencil puts the Wiki page in edit mode (7.2) without selecting (or select it too, it's
  harmless; your call). In `renderTooltips`, check it before the row tooltip and show `wiki.edit` ("Edit guide").
- While the pencil is hovered, don't draw the row's own hover fill, so it's clear which one gets the click.

**"+ Add Guide" row at the end of the list**

- One extra row after the last guide, at `rowTop(listed.size)`, same `ROW_WIDTH` × `ROW_HEIGHT`, **no** `wiki_row`
  texture.
- **Dashed outline** in the screen's color: vanilla has no dashed line, so draw it with `context.fill` 1 px pieces,
  `DASH` 2 px on / `GAP` 2 px off along the four edges (top and bottom stepping x, left and right stepping y). Put it
  in a small helper (`CaracatronDrawing.dashedOutline(context, x, y, width, height, color)` or a companion function of
  the screen) so the editor can reuse it. Color: `textColors.title`, which is the dark shade of each screen color
  (Cerulean `#004F60`, Pink `#5D005E`...) and white on Noir, at alpha `0xB0` so it stays softer than the real rows.
- Text `wiki.add` ("+ Add Guide" / "+ Adicionar Guia"), centered on the row, same font, size and color as the row
  names (`DEFAULT_LARGE`, `textColors.title`).
- Hover: `CaracatronDrawer.HOVER_COLOR` inside the outline, like the other rows.
- `rowAt` must accept `listed.size` as a valid index now; give it a name, like `ADD_ROW = listed.size`, or a separate
  `isOverAddRow(x, y)`, so the code using `listed.getOrNull(rowAt(...))` keeps working unchanged. Click → new guide.
- Scroll: `listScroll.resize((listed.size + 1) * ROW_STEP + ROW_TOP_PADDING, ...)`, so the add row can be scrolled to.
- Empty list (no guide, or the search found none): the add row still shows at the top, and the `wiki.none` /
  `wiki.empty` message moves below it instead of the middle of the list.
- A new guide starts with what the list is showing: the category, subject or tier of the active filter
  (`CaracatronWikiFilter.Category` / `Subject` / `Tier`), and the search text as its title when there is one.

### 7.2 Edit mode, inside the Caracatron (user rule: no separate screen)

Editing and adding guides happen **on the Wiki page itself**, inside the Caracatron's frame. No new `Screen`:
`CaracatronWikiScreen` gets an edit mode, the same way `CaracatronScreen` switches between Caracatron, Drops and
Materials with `showPage`. Everything keeps the Caracatron's look: half scale text in `DEFAULT_LARGE`, the screen
color's textures, `CaracatronDrawer` drop-downs, `HOVER_COLOR` boxes, the dashed outline helper of 7.1.

**State.** `CaracatronWikiScreen.draft: CaracatronWikiDraft?` (`null` = reading). `CaracatronWikiDraft` (new class in
`client/gui/caracatron/wiki/edit/`) holds the guide's `JsonObject` being edited, its `id` (or `null` while new), its
source (2.3), the scope checkbox, the selected block index, the editing language (7.3), what the left area shows (see
below) and a `changed` flag. The preview is rebuilt from the draft through the normal parser
(`CaracatronWikiGuides.parse`, made `internal`) every time the draft changes, so what's drawn is exactly what players
will see. Since `CaracatronScreen.wiki` keeps the same `CaracatronWikiScreen`, a draft survives going to another page
and back; closing the Caracatron with a changed draft asks first (`ConfirmScreen` from `onClose`).

**Layout.** The same areas as reading, each with an editing job:

| Area (frame coordinates) | Reading | Editing |
|---|---|---|
| Search bar (24, 28), 139 × 11 | guide search | **toolbar** of the current tool (below), or the item search while picking an item |
| List (24–158, 39–180) | guide rows | **side tools**, by tab: Blocks / Guide / Block |
| Filter bar (24, 180) | filter + arrows + drawer | tab of the side tools (arrows and wheel step through the three tabs, like filters) |
| Guide bar (182, 28) | category, subject, title | the same, all **clickable**: category drawer, subject picker, title field |
| Panel (182–321, 43–176) | guide | **live guide**, click a block to select it, click a slot of a grid to fill it |
| Panel bottom bar (182–321, 180–190) | category name | **Save**, **Cancel**, **Delete** (half scale text buttons, hover box) |

Navigation, color select and side panel keep working as they do.

**Guide bar while editing**
- Title: clicking it turns it into an `EditBox` over the bar (same place and font as the title, `CaracatronSearchBox`
  style, centered on x 266, `MAX_LENGTH` around 64, scissored to the bar like the search box). Enter or clicking out
  confirms. Edits the editing language's entry (7.3).
- Category icon (x 184): opens a `CaracatronDrawer` under it with the existing categories
  (`guides.map { it.category }.distinct()`) plus "New…", which turns the drawer's last row into a text field
  (`[a-z0-9_]`, lowercased).
- Subject icon (x 194): opens the item picker (below) in the list area, with `CaracatronWikiIcons.SUBJECTS` shown first
  as their own slots.

**Side tools (list area), three tabs on the filter bar**
- **Blocks:** one `wiki_row` per block (type icon at +3, a short preview of its text or "Crafting: Oak Planks" etc.
  from +13, cut like the guide names), selected row highlighted like the selected guide. At the end, a dashed
  "+ Add block" row like "+ Add Guide" (7.1), which opens a `CaracatronDrawer` of block types. Each row ends with small
  half size icons: up, down, duplicate, delete (7 px each, the same end-of-row spot as the pencil, so the name is cut
  before them). Clicking a row selects the block and scrolls the panel to it.
- **Guide:** the guide's own fields as labeled half scale lines, like the materials page labels (bold label in
  `textColors.label`, value after): tier (click cycles `DynamicConfig.WIKI_TIERS` with `CaracatronWikiFilter.tierName`,
  wheel too), order (small number field), requires (text field, red text when a mod isn't loaded), language (7.3), and
  the **scope checkbox** (below).
- **Block:** the fields of the selected block, per type:
  - `title` / `text`: the **text area** (below) filling the tab, `centered` as a small checkbox under it.
  - `crafting`: count (number field), `show_name` (checkbox), interval (number field). The slots are edited right on
    the panel's grid (below).
  - `recipe`: results (item picker), `show_name`, interval.
  - `items`: slots as a row of `general_slot` cells with a dashed "+" cell; clicking one opens the item picker.
  - `entry`: slots like `items`, title (single line field), text (text area), interval.
  - `image`: texture id, width, height, scale.
  - `upload`: "Choose image…" (file dialog), "or drop a file on the Caracatron" hint, the duration / start second /
    "Process" fields for long animations (4.1.1), progress dots while working, caption (text area), and the result
    ("240 × 180, 37 frames, 4.2 s"). Drag and drop works on the whole Caracatron screen while an `upload` block is
    selected (`CaracatronWikiScreen.onFilesDrop`).

**Text area.** The list area is 134 px wide; vanilla's `MultiLineEditBox` draws at full scale (~22 characters per
line) and with vanilla widget art, which wouldn't match. Instead, use vanilla's **`MultilineTextField`** (the public
logic class `MultiLineEditBox` wraps: cursor, selection, word wrap, `keyPressed`, `insertText`, `getSelected`,
`hasSelection`, `seekCursorToPoint`) and draw it yourself at half scale in `DEFAULT_LARGE`, in a new
`CaracatronTextArea`:
- `MultilineTextField(font, width)` with the width in font units (the area's 130 px ÷ 0.5 = 260 units), drawn through
  `iterateLines()` inside a scissor, with its own `CaracatronScrollBar` like the other lists.
- Cursor: a 1 unit `fill` blinking every 300 ms (`Util.getMillis() / 300 % 2`); selection: `textColors.title` at alpha
  `0x60` behind the selected part of each line.
- Mouse: convert the click to font units (`(x - areaX) / 0.5`, `(y - areaY + scroll) / 0.5`) and call
  `seekCursorToPoint`; drag with shift selection the same way.
- The text area shows the **raw markup** (`**bold**`, `{color:...}`), while the panel next to it shows the result live.
  Simpler and safer than a rich text editor, and it's how the JSON stores it anyway.
- Shortcuts in `keyPressed` while it's focused: Ctrl+B / Ctrl+I / Ctrl+U, plus Ctrl+Z if you keep a small undo stack
  of the text (optional).

**Toolbar (search bar row).** While a `title`, `text` or `entry` text area is focused, the search bar shows icons
instead of the search, half size 14 px icons in `icons/wiki/editor/` (white, tinted with the header text color), about
11 px apart, so the whole set fits the 139 px bar: **B**, *I*, U, S, color, font, placeholder, item name, type,
**crafting grid**, image. Each has a hover box and a tooltip (`wiki.editor.tool.<name>`). Color, font, placeholder and
type open a `CaracatronDrawer` under the bar (color: ~16 swatches as rows plus "Custom…" with a hex field). Wrapping the
selection: `getSelected()` → `insertText("**$selected**")`; with no selection, insert the pair and move the cursor
between them. Item name opens the item picker and inserts `{item:<id>}`.

**Item picker.** Anything that needs an item (grid slots, results, subject, `items`, `entry`, the item name tool) opens
it in the list area: the search bar becomes the item search, and the list shows the matches as `general_slot` cells
(25 px every 27 px from (24, 41), 5 columns, like the Materials page), from the client item index already used there
(`CaracatronMaterialIndex.shared`, two letters minimum). Typing `#` searches item tags, `@` mods (each shown as one cell
with its items going round). A slot can hold several items: a "Keep adding" checkbox in the filter bar keeps the
picker open, each pick appended to the slot, so a slot can go round the apricorns like the ball guides. Esc or the
filter bar's "Done" goes back to the tab it came from.

**Clicking on the panel.** `CaracatronWikiContent` gets the top and bottom of each block (`blockAt(y)`, from the
`pieces` it already lays out), and, in edit mode, hotspots for **empty** grid cells too (today only drawn items have
hotspots). Then:
- Click on a block → selects it (Blocks tab row + Block tab fields), drawn with the dashed outline around it in the
  panel.
- Click on a grid cell or result of a `crafting` block → item picker for that cell; right click clears it. This is
  where the **crafting grid tool** (below) gets filled: right on the same `crafting_grid_full.png` players see.
- Item tooltips still work; clicking items no longer opens the Materials page while editing.

**Crafting grid tool** (toolbar icon `icons/wiki/editor/crafting.png` and an entry of the "+ Add block" drawer,
tooltip `wiki.editor.tool.crafting` "Insert crafting grid"): inserts the crafting table template with its result.
- Inserted **where the cursor is**: inside a text block, the block is split at the cursor (text before, the grid, text
  after; empty halves dropped). Otherwise right after the selected block, or at the end.
- A small drawer asks first:
  - **Empty template** → a `crafting` block with 9 empty slots, an empty result, `count` 1, `show_name` off, selected,
    and the item picker opens on its first cell.
  - **From the game's recipe** → item picker for the result; the grid is filled with
    `CaracatronWikiRecipes.gridOf(result)` (tags kept as lists) and `count` from it, still editable cell by cell.
  - **Always the game's recipe** → a `recipe` block, which keeps following the server's recipes (and the ball material
    settings) when they change.
  - No crafting table recipe for that item → `wiki.editor.tool.crafting.no_recipe`, then the empty template with the
    result filled in.
- The panel scrolls to the new grid.

**Scope checkbox** (Guide tab): drawn like the Caracatron's own toggles (a 7 px box with the dashed outline helper
when empty, filled with a check when on, label at half scale), "Save to this world only" (`wiki.editor.scope`):
checked = world, unchecked = profile (2.3). Tooltip `wiki.editor.scope.tooltip` + bullets (world = everyone here,
profile = only you, in every world). Starts as where the guide came from (world guides checked, profile guides
unchecked, built-in and new guides checked). Without `canEditWorldWiki()` it's unchecked and dimmed (alpha 0.35, like
the side panel's denied options) with `wiki.editor.scope.denied` in red. When the scope is profile and the id exists in
the world, the guide is saved under a new id (`<id>_profile`, then `_2`...) and a gray line says it'll be a separate
guide (`wiki.editor.scope.copy`), since the world copy would hide it.

**Bottom bar buttons** (panel bottom bar): Save, Cancel (asks with a `ConfirmScreen` when `changed`), Delete
(`ConfirmScreen`; hides a built-in guide through the tombstone), and Reset to default (only when the guide's source is
`SERVER` and a built-in/local one with the same id exists). Half scale bold text with a hover box, centered as a group.
"Saving…" with the loading dots while waiting for the server.

**Saving**: build the `JsonObject` from the draft (it already is one; just `Gson().toJson(...)`). Profile scope →
`WikiProfileStore.save` and reload the guides, done. World scope → send `CaracatronWikiSavePayload` and wait for
`CaracatronWikiSaveResultPayload`: upload its `missingImages` and save again, or show its error key (no permission,
invalid, too big). On success the draft closes and the saved guide stays selected.

New guide id: from the title (lowercase, accents removed with `CaracatronScreen.normalize`, spaces → `_`), plus `_2`,
`_3`... when it already exists. Not editable after the first save, since it's the file name.

### 7.3 Languages (8.1 in practice)

Texts are per language maps. The Guide tab has a language select (`en_us`, `pt_br`, plus any language the
guide already has). Every text field edits that language's entry:
- A string that's a lang key (built-in style) becomes a map on the first edit, filled with the key's translation for
  `en_us` and `pt_br` (`Language.getInstance()` only has the current one: read the other through
  `ClientLanguage.loadFrom(resourceManager, listOf(code), false)`).
- An empty entry falls back like in game, and the preview shows that fallback in gray italics so you notice it.
- `pt_pt` isn't offered: the reader already sends any `pt_` to `pt_br`.

---

## 8. Lang keys

Everything under `text.caraca_customs.caracatron.wiki.editor.*` in `en_us.json` and `pt_br.json`, and `pt_pt.json`
copied from `pt_br.json`: titles of the screen and fields, every toolbar button and its tooltip, block type names,
confirm texts, the scope checkbox and its tooltip, the trim fields (`image.duration`, `image.start`, `image.window`,
`image.process`), and the errors (`no_permission`, `invalid`, `too_big`, `image.unsupported`, `image.too_large`,
`image.storage_full`, `image.failed`, `upload.timeout`, `video.no_ffmpeg`, `video.failed`). Plus the Mod Menu option
`wikiFfmpegPath` and its tooltip lines. On the Wiki page itself (`text.caraca_customs.caracatron.wiki.*`): `edit`
("Edit guide" / "Editar guia") and `add` ("+ Add Guide" / "+ Adicionar Guia"). The crafting grid tool:
`editor.tool.crafting`, its three choices and `editor.tool.crafting.no_recipe`.

---

## 9. Order to build it in

Each step can be built and tested on its own:

1. Permission (1) + storage (2) + sync/save/delete payloads (3) + the loader's third layer. Test by sending a save
   payload from a temporary command, then checking a second client sees it.
2. Rich text (6). Test by writing markup into a local guide JSON, no editor needed.
3. Edit mode on the Wiki page without images (7). Biggest step.
4. Image processing (4.1 to 4.4) on the client, writing the result to the profile images folder, shown through the
   `upload` block (5). Profile scope (2.3) works fully at this point, no server involved.
5. Start second for long GIFs (4.1.1), then videos through FFmpeg (4.6).
6. Upload/download payloads and the server checks (4.5), world scope. The integrated server enforces the same packet
   limits, but test a dedicated server + client too (`runServer` and `runClient`), since only there the server has no
   client classes and its own world folder.
7. Hover tooltip (5.4), LRU and cache cleanup.

Things to test in game: a 9 s GIF at 50 fps (should become ≤ 90 frames), a 30 s GIF started at 12.5 s (frames from
12.5 to 22.5 s, correct even when the GIF only stores the changed patches), a 30 s mp4 and an mkv started at 20 s, a
video with FFmpeg missing (clear message), a file name with spaces and quotes, the same guide saved to the profile and
then to the world (world wins, the confirm offers to remove the profile copy), a 4000 × 3000 JPEG
(should arrive ≤ 854 × 480), a 3000 × 4000 portrait photo (≤ 400 × 600), a portrait phone video (portrait box),
a regular player saving to the profile (no packet sent) and finding the world checkbox inactive, a regular player
editing a world guide (saved as a separate `_profile` guide), a PNG with transparency, an optimized GIF with partial
frames (disposal), a player without permission sending the world payloads by hand (refused), two clients with the Wiki open while one saves.

---

## 10. Open decisions

- **Square images**: they use the landscape box (854 × 480, so a square tops at 480 × 480). Moving them to the portrait
  box would cap them at 400 × 400.
- **Singleplayer in survival with cheats**: refused here (creative only, as asked). An op on a server can edit in any
  game mode.
- **LAN**: the host follows the singleplayer rule; guests need op, which the host can give with `/op` on LAN worlds with
  cheats.
