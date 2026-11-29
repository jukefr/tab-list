# AGENTS.md

Instructions for future agents working on this repository.

## Project overview

Tab List is a small mod for **Fabric and NeoForge** that customizes the player list (tab list)
header/footer and sends a MOTD on login. It runs on the server, and because it ships
`"environment": "*"` it also runs in a singleplayer world, where the player's own client is the
server. Do not narrow that to server-only: existing users rely on it.

- Display name: Tab List
- Fabric mod id: `fabric-tab` — the internal id, in users' configs and in every existing jar.
  It is **not** `tab-list`. Never rename it.
- NeoForge mod id: `fabric_tab` (derived; NeoForge ids cannot contain `-`)
- Package: `fr.juke`
- Config file: `config/fabric-tab.json`, same file on both loaders
- Lang namespace: `assets/fabric-tab/lang/en_us.json`
- Jar name: `tab-list-<loader>-<version>+mc<minecraft>.jar`
- GitHub: https://github.com/jukefr/tab-list
- Modrinth: https://modrinth.com/mod/tab (project id `9J38edBm`, slug stays `tab`)
- License: GPL-3.0

`mod_artifact=tab-list` only names the file. Every id that the game or a user's config can see
stays `fabric-tab` / `fabric_tab`.

## Repository layout

This is the Gradle target matrix the starter template uses: one tree, one build, one jar per
row. `main` holds the newest row (currently `26.3`).

```
build.gradle                    plugin versions, parses gradle/targets.properties, root clean/build
settings.gradle                 includes fabric, neoforge, and one child per row
gradle.properties               permanent identity + mod_version
gradle/targets.properties       the rows: loader, minecraft, java, loader/api/neo versions, ...
common/src/main/                code and resources every row shares
common/src/compat/<era>/         only for a real API-era difference (currently empty)
fabric/src/main/                Fabric entrypoint + loader-local helpers
fabric/src/targets/<row>/       overlay for exactly one Fabric row (only when unavoidable)
neoforge/src/main/              NeoForge entrypoint + loader-local helpers
neoforge/src/targets/<row>/     overlay for exactly one NeoForge row
scripts/smoke-all.py            boots a dedicated server per row and checks the mod line
```

Four directories feed each row's `sourceSets`, in this order (a later one wins for resources):

1. `common/src/main`
2. `<loader>/src/main`
3. `common/src/compat/<era>` — only when the row names a `compat` value that has a directory
4. `<loader>/src/targets/<row>`

Put code in the first directory that can hold it without lying. `common/src/main` if both
loaders compile it, `common/src/compat/<era>` if several rows share one API difference,
`<loader>/src/targets/<row>` only if a single row needs it. Empty `targets/<row>` directories
hold a `.gitkeep` so the layout survives a clone.

## The rows

Exactly eight, all present in `gradle/targets.properties`:

| Row | Loader | Minecraft | Java | Notes |
|---|---|---|---|---|
| `fabric-1_21_1` | Fabric | 1.21.1 | 21 | remapped (obfuscated game) |
| `fabric-1_21_11` | Fabric | 1.21.11 | 21 | remapped |
| `fabric-26_1_2` | Fabric | 26.1.2 | 25 | unobfuscated, no mappings |
| `fabric-26_3` | Fabric | 26.3 | 25 | unobfuscated, no mappings |
| `neoforge-1_21_1` | NeoForge | 1.21.1 | 21 | ModDevGradle |
| `neoforge-1_21_11` | NeoForge | 1.21.11 | 21 | ModDevGradle |
| `neoforge-26_1_2` | NeoForge | 26.1.2 | 25 | TOML omits `modLoader`/`loaderVersion` |
| `neoforge-26_3` | NeoForge | 26.3 | 25 | TOML omits `modLoader`/`loaderVersion` |

Every row is `environment=both`, which expands to `"environment": "*"` in `fabric.mod.json` and
`side="BOTH"` in `neoforge.mods.toml`. `fabric.mod.json` carries the exact Minecraft version of
the row; `neoforge.mods.toml` carries the loader's version range.

Two different Java numbers matter and they are not the same thing:

- **The JVM that runs Gradle must be 25.** Loom 1.19.4 refuses to run on anything older, even
  for a row whose own `java` is 21. Export `JAVA_HOME=/usr/lib/jvm/java-25-openjdk` for every
  Gradle command.
- **Each row compiles to its own `java` level** through `options.release` and a toolchain, so a
  26.x class never lands in a jar meant for a Java 21 game.

## Compatibility eras

`common/src/compat/<era>` exists for differences that are an API era, not a loader or a single
row. A row opts in with a `compat` field in `gradle/targets.properties`; the directory is only
added to the source set when it exists, so rows without the field compile cleanly.

The era names in use follow the sibling ports (`mods/death-messages`, `mods/offline-utils`):

| Era directory | Rows that would use it |
|---|---|
| `common/src/compat/1_21_1` | `fabric-1_21_1`, `neoforge-1_21_1` |
| `common/src/compat/1_21_11_plus` | `fabric-1_21_11`, `fabric-26_1_2`, `fabric-26_3`, and the three newer NeoForge rows |

Right now the directory does not exist and no row sets `compat`, because there is no era
difference left to express:

- The NeoForge 1.21.1 code is compiled against Mojang names (NeoForge always ships Mojang
  mappings), so all four NeoForge rows compile the same source and all four are smoke-tested.
- The Fabric 1.21.1 branch was Yarn-mapped. Its Yarn names were translated once to the Mojang
  names the other three Fabric rows already used — `Text` → `Component`,
  `PlayerListHeaderS2CPacket` → `ClientboundTabListPacket`, `getPlayerManager().sendToAll(...)` →
  `getPlayerList().broadcastAll(...)`, `sendMessage(text, false)` → `sendSystemMessage(...)`,
  `getCurrentPlayerCount()` → `getPlayerCount()`, `getAverageTickTime()` (milliseconds) →
  `getAverageTickTimeNanos() / 1_000_000.0`. Loom's `remapJar` then maps those names back to
  intermediary for the actual 1.21.1 game, so the row runs on real 1.21.1. The `fabric-1_21_1`
  row boots in the smoke test, which is what proves the translation.

If a future version really does need two spellings, add `common/src/compat/<era>/java/...` with
a class of the same name as the one in `common/src/main` and set `compat` per row — do not fork
a whole file into `common/src/main` and a second copy elsewhere.

This mod ships **no mixins**, so there is no mixin config, no `compatibilityLevel` and no
`mixinLevel` field. If a mixin is ever added, add the config under
`common/src/main/resources/` and expand its `compatibilityLevel` per row (`JAVA_21` for 1.21.x,
`JAVA_25` for 26.x) the way `mods/death-messages` does.

## Build

```bash
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk
export PATH=$JAVA_HOME/bin:$PATH

./gradlew clean build            # every row
./gradlew :fabric:fabric-1_21_1:build              # one row
./gradlew :neoforge:neoforge-26_3:build            # one row
./gradlew build --offline       # once the caches are warm
```

Jars land in `<loader>/targets/<row>/build/libs/`. `-sources.jar` is a sources jar and is never
installable; only the plain jar goes into a `mods/` folder.

No GitHub Actions, no Dependabot, no hosted CI. Every check runs locally, in this repo, on this
machine.

## Smoke test

```bash
python3 scripts/smoke-all.py --work-dir /home/user/.cache/mod-smoke/tab-list
python3 scripts/smoke-all.py --work-dir /home/user/.cache/mod-smoke/tab-list fabric-1_21_1
```

The script reads `gradle/targets.properties`, installs the real loader for each row, drops the
row's jar (plus Fabric API for Fabric) into `mods/`, boots a dedicated server, waits for the
mod's own readiness line, sends `stop`, and requires the world to save and the process to exit
cleanly.

- Readiness line: `Loaded fabric-tab` — logged by both entrypoints once `Config` has been read.
  Do not replace it with the vanilla `Done (` line; the script treats a missing mod line as
  unverified and says so.
- Each row is also checked for `config/fabric-tab.json` appearing in the run directory. That
  file name is permanent, so a rename would fail the smoke test.
- A `both`-environment mod is still smoke-tested on a dedicated server: that is where the
  header, footer and MOTD are actually used.
- Work dirs go under `/home/user/.cache`, never `/tmp` (it is a small tmpfs here and it fills).
- `DirectoryLock$LockException ... session.lock: already locked` after a killed run is a stale
  lock, not a code failure: the script deletes `world/session.lock` before each run. If you run
  a server by hand and see it, delete that file.

## The config file rule

**Do not change the config file format unless explicitly asked.**

- Keep the JSON keys: `configVersion`, `header`, `footer`, `motd`, `refreshTickInterval`,
  `enabled`.
- Keep the defaults and the file name `config/fabric-tab.json`.
- Keep `configVersion` semantics: v1 (1.16.5–1.19.4) has header/footer/motd; v2 (1.20+) adds
  `refreshTickInterval` and `enabled`. Every current row writes v2.
- Keep `#TPS`, `#MSPT`, `#UPTIME`, `#PLAYERCOUNT` and `#N` working the same way.
- Keep the MOTD unformatted: it is sent as written and does not pass through `TextFormatter`.

A schema change needs a new `configVersion` and a migration path in `Config.setDefaults()`.

The on-disk location differs only by loader, and that is the one loader-local class:
`fr/juke/util/Paths.java` — `FabricLoader.getInstance().getConfigDirectory()` on Fabric,
`FMLPaths.CONFIGDIR.get()` on NeoForge. Both must resolve to `<game dir>/config`.

## Writing the README and project pages

`README.md` is the public landing page for GitHub and is mirrored to the Modrinth project body.
Write for someone who just wants to install the mod, then for someone searching for a feature.

### Required structure

1. `# Tab List` as the H1.
2. A one-line tagline with the important terms: Minecraft, tab list, header, footer, MOTD,
   Fabric, NeoForge.
3. The screenshot near the top, with descriptive alt text. Keep it.
4. Optional badges: Modrinth downloads, latest GitHub release, license. No badge walls.
5. A short paragraph saying what it does and that it is server-side.
6. Features.
7. Installation / quick start.
8. Supported versions — the eight jars, by loader and Minecraft version.
9. Configuration.
10. Placeholders.
11. Formatting codes.
12. A short FAQ.
13. Links.
14. License.

### Content rules

- Keep it accurate. Every Minecraft version listed must have a jar that exists. The matrix rows
  are the current line; the legacy branches are named as legacy, never as matrix output.
- Use natural phrases such as "Minecraft tab list", "player list header and footer",
  "TPS and MSPT placeholders", "Fabric tab list", "NeoForge tab list". Do not stuff them.
- Show the real config format, matching the code.
- State that the mod is server-side, that Fabric needs Fabric API, and that the server must be
  restarted after config changes.
- State that MOTD is sent as-is and does not process placeholders.
- Use absolute links (`https://github.com/jukefr/tab-list/...`, `https://modrinth.com/mod/tab`).
  Relative links work on GitHub and break on Modrinth.
- No fake benchmarks, roadmap promises, giant changelogs, or filler.

### Syncing Modrinth

- Project title `Tab List`, body = `README.md`, source `https://github.com/jukefr/tab-list`,
  issues `https://github.com/jukefr/tab-list/issues`. Slug stays `tab`.
- After changing the README, update the body with `PATCH /v2/project/9J38edBm`.
- Also update the GitHub repository description and homepage when positioning changes.

### Modrinth token

`MODRINTH_TOKEN` lives in `.env` at the repository root (`chmod 600`, gitignored).

- Never print, commit or paste the token.
- Load it without echoing: `set -a; . ./.env; set +a`.
- Do not test it with `GET /v2/user` — that needs `USER_READ` and returns 401 even for a valid
  `VERSION_CREATE` token. Test by creating a version, or by looking for a validation error.

## Release

A release is one version, one commit, one tag:

```bash
JAVA_HOME=/usr/lib/jvm/java-25-openjdk ./gradlew clean build      # eight jars
python3 scripts/smoke-all.py --work-dir ~/.cache/mod-smoke/rel    # eight rows green
gh release create <version> --target main --title <version> \
    --notes-file <notes> */targets/*/build/libs/*.jar             # skip *-sources.jar
```

One GitHub release per version carries all eight jars. On Modrinth the same eight jars become
eight versions, because a Modrinth version is one file for one loader on one game version — the
matrix does not reduce that count, it just makes them all come from one commit. List the **exact**
game versions that `scripts/smoke-all.py` actually launched, never the range the jar declares: a
jar that claims `>=26.2 <26.4` was only proven on 26.3. Fabric versions declare
`fabric-api` (`P7dR8mSH`) as a required dependency; NeoForge versions need none.

Versions already published stay listed. Archive a version only when it is genuinely broken, never
because a newer one exists — someone on an older Minecraft still needs the jar that matches it.

Everything outward — `git push`, `gh release`, a Modrinth upload — needs the boss's go-ahead in
the moment. Builds, tests and commits are local and free.

## The legacy track

Minecraft versions before 1.21.1 — 1.16.5, 1.18–1.18.2, 1.19–1.19.4, 1.20–1.20.1, and the 1.21
patch releases between 1.21 and 1.21.11 — are **not** part of this matrix. They live on their
own branches, one per version, with the old single-project build, and they keep shipping from
there. This matrix covers the current releases only.

Do not delete those branches, do not try to make a row build them, and do not promise their
versions in the README's current-support table. If one of them needs a fix, do it on its branch
the old way; if a fix must land in both places, say so explicitly and change both.

Branch names double as release tags (`1.18.2` is both), so `git show <name>` resolves to the tag.
Always use explicit refs:

```bash
git show refs/heads/1.21.1:src/main/java/fr/juke/FabricTab.java
git log --oneline refs/heads/1.21.1
```
