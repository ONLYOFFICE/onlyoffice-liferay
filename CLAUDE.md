# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

A single OSGi bundle (`com.onlyoffice.liferay-docs`) that plugs ONLYOFFICE Docs into Liferay's Documents and Media. It is a Maven project despite what the README says (`gradle build` in README is stale — the project migrated to Maven in 3.0.0).

## Commands

```bash
mvn clean package          # build → target/liferay-docs-<version>.jar (this is the deployable OSGi bundle)
mvn checkstyle:check       # style gate; also runs in `mvn verify` and fails the build on any warning
mvn verify                 # package + checkstyle + deploys the jar into ./bundles/osgi/modules
```

There are no tests in this repository — no test sources, no test harness. Do not report "tests pass"; verification is limited to compilation, Checkstyle, and manual deployment.

Local manual verification:

```bash
mvn verify                             # puts the jar in bundles/osgi/modules
docker compose -f docker/docker-compose.yml up   # mounts that dir as /opt/liferay/deploy
```

The Liferay image in `docker/docker-compose.yml` matches the branch's target Liferay version (`liferay/portal` on `develop`, `liferay/dxp` on the DXP branches, which need a license).

Build specifics: `maven-compiler-plugin` targets `release 8` (source must stay Java 8-compatible), CI builds with JDK 21. Build locally with JDK 21 too: on JDK 25 Lombok 1.18.36 silently generates nothing and compilation fails on missing getters. Runtime deps are copied to `target/lib` and embedded into the bundle via `-includeresource` in `bnd.bnd`; anything added as a `runtime`-scope dependency lands inside the jar, so keep Liferay/OSGi/portlet APIs `provided`.

## Multi-branch layout — read this before editing

One source tree per supported Liferay platform. `release.json` maps a platform name to the branch it is built from, and both `artifact.yml` and `release.yml` fan out over that file, so a release produces one jar per entry:

| release.json name | branch | `liferay.bom.version` | covers | servlet API |
|---|---|---|---|---|
| CE-7.4 | `develop` *(no `branch` in `release.json` — built from the default branch)* | `7.4.3.132` | CE 7.4 GA125–GA132 | `javax` |
| DXP-2024 | `feature/dxp-2024` | `2024.q4.7` | DXP 2024.Q3–2025.Q2 | `javax` |
| DXP-2025 | `feature/dxp-2025` | `2025.q4.12` | DXP 2025.Q3–2025.Q4 | `jakarta` |
| DXP-2026 | `feature/dxp-2026` | `2026.q4.2` | DXP 2026.Q1–2026.Q4 | `jakarta` |
| DXP-7.3 | `feature/dxp-7.3` — maintenance only, see below | `7.3.10.u36` | DXP 7.3 | `javax` |

Branches are named by year, but Liferay's breaking changes fall mid-year: 2024.Q3 changed `DLAppService.addFileEntry`/`updateFileEntry` and `FileExtensionException`, 2025.Q3 moved to `jakarta.*`. "Covers" is the range each branch compiles against (checked with `-Dliferay.bom.version=<release>`; `develop` needs `release.dxp.*` artifacts swapped in for DXP BOMs). Nothing covers DXP 7.4 updates, 2024.Q1 or 2024.Q2. Keep the `liferay` field of each `release.json` entry in sync with this table and the README: `release.yml` appends it to the GitHub release notes.

Support policy, following Liferay's own Marketplace apps: a Liferay release is supported while it is in Liferay Premium Support (LTS = each year's Q1: 3 years; other quarters: 1 year). When a new quarter ships, build the newest branch against it; when a release leaves Premium Support, drop it from the table and `release.json`.

Each branch pins its own `<liferay.bom.version>` and may carry different Java code — Liferay's `DLPreviewRendererProvider`, display-context, and portlet APIs changed across versions. Work happens on `develop`; `master` is the release branch.

Changes flow forward by merge: `develop` → `feature/dxp-2024` → `feature/dxp-2025` → `feature/dxp-2026`. `develop` and `feature/dxp-2024` share the 7.4 API and differ only in `pom.xml`/`FileEntryUtils`; later DXP branches diverge further, so expect to resolve conflicts on each hop — keep the target branch's side for platform-specific files (`pom.xml`, `docker/docker-compose.yml`, Liferay-API code). From `feature/dxp-2025` on, servlet imports are `jakarta.*` instead of `javax.*` — `CustomImportOrder` puts `jakarta.*` in the third-party group (with `com.*`/`org.*`), not next to `java.*`.

`feature/dxp-7.3` uses the pre-7.4 API and must **never** receive a merge from `develop` — that would pull in 7.4-only code. Port only necessary fixes to it by cherry-pick. DXP 7.3 is in Liferay's Limited Support until 2027-10-12; drop it from `release.json` after that.

Platforms dropped as end-of-life: CE 7.2, CE 7.3, DXP 7.2 (their branches are no longer built).

Release flow: bump the version in `pom.xml` **and** `bnd.bnd` (`Bundle-Version`), add a `## <version>` section to `CHANGELOG.md`. Pushing to `master` makes `create-tag.yml` read the first version number out of `CHANGELOG.md` and push a `v<version>` tag, which triggers the matrix build + GitHub release.

## Architecture

The integration logic lives in `com.onlyoffice:docs-integration-sdk` (shared across all ONLYOFFICE connectors). This bundle's job is to **implement the SDK's abstract managers/services against Liferay APIs** and register each as an OSGi service. That is the single most important thing to understand: `src/main/java/.../sdk/` holds subclasses of the SDK's `Default*` classes, and everything else consumes them by `@Reference` on the SDK interface, never on the impl.

Because DS field injection can't feed a superclass constructor, every `sdk/` impl uses the same pattern: `super(null, …)` in the constructor plus `@Reference(service = X.class, unbind = "-")` setters that forward to `super.setX(...)`. Follow it when adding a new impl.

| SDK contract | Impl | Liferay-side responsibility |
|---|---|---|
| `SettingsManager` | `sdk/managers/SettingsManagerImpl` | maps `SettingsConstants` keys onto the OSGi config annotation; read-only (`setSetting` is a no-op) |
| `DocumentManager` | `sdk/managers/DocumentManagerImpl` | document key — the editing key stored in the lock when locked, else `uuid_modifiedDate` |
| `UrlManager` | `sdk/managers/UrlManagerImpl` | builds `/o/onlyoffice-docs/download/{groupId}/{uuid}`, `/callback/...`, and the DL go-back URL |
| `JwtManager` | `sdk/managers/JwtManagerImpl` | JWT signing/verification from configured secret |
| `DocumentServerClient` | `sdk/client/DocumentServerClientImpl` | Apache HttpClient client, settings applied in `@Activate` |
| `ConfigService` | `sdk/service/ConfigServiceImpl` | editor `Permissions` from Liferay permission checks + lock state; `User` from the Liferay user |
| `CallbackService` | `sdk/service/CallbackServiceImpl` | the whole save/lock lifecycle (below) |
| `ConvertService` | `sdk/service/ConvertServiceImpl` | thin wiring only |

### Locking is the core invariant

`utils/EditorLockManager` overloads Liferay's DL checkout lock to carry editor state: the lock **owner** string is `onlyoffice-docs.{"editingKey":"<uuid>_<random16>"}` (`EditingMeta` serialized as JSON behind a prefix). Everything derives from that:

- `isLockedInEditor` / `isLockedNotInEditor` — a lock whose owner lacks the prefix is a *foreign* lock and must block editing.
- `isValidDocumentKey` — the Document Server's `key` must equal the stored `editingKey`; every callback handler rejects a mismatch.
- `dlAppService.checkOutFileEntry` with `expirationTime == 0` only locks for an hour, so `TIMEOUT_INFINITY` locks are followed by an explicit `refreshFileEntryLock`. `TIMEOUT_CONNECTING_EDITOR` (60 s) is the provisional lock taken when the editor page opens, upgraded to infinite on the `CONNECTED` callback.
- There is no "change owner" API, so `changeLockOwner` unlocks and re-locks inside one transaction — needed when the original lock owner disconnects but co-editors remain.

`listener/LockModelListener` closes the loop from the other side: if a Liferay `Lock` is removed by anything *other* than `CallbackServiceImpl` (detected by walking the stack trace — deliberate, not accidental), it sends the Document Server `INFO` then `DROP` commands so open editors are kicked out.

### Request paths

- **REST (JAX-RS whiteboard)** — `controller/OnlyofficeDocsRESTApplication` mounts everything under `/o/onlyoffice-docs` with `liferay.access.control.disable=true` and guest access allowed, so **each controller authenticates for itself**: `CallbackController`/`DownloadController` verify the JWT header from `SettingsManager`, then act as a Liferay user via `SecurityUtils`; `ConvertController`/`FeatureController` authenticate from the servlet session instead.
- **`utils/SecurityUtils`** is how any of that code gets a Liferay identity: `setUserAuthentication` sets `PrincipalThreadLocal` + `PermissionThreadLocal`, and `runAs(work, userId)` does it with restore in a `finally`. Callbacks arrive from the Document Server with no Liferay session, so nothing in the callback path works without it. Permission checks still happen explicitly (`utils/PermissionUtils`, `fileEntry.containsPermission`) — the whiteboard disables Liferay's own access control.
- **Portlets** — `EditorPortlet` (`/edit.jsp`) builds the `Config` via `ConfigService`, serializes it to a request attribute, and takes the provisional lock; `ConvertPortlet` (`/convert.jsp`). Both are `category.hidden` and reached by explicit URL, extending `AbstractDefaultPortlet` → which swaps in `ResourceBundlePortletConfigWrapper` so this bundle's `content/Language*.properties` resolve inside JSPs.
- **DL UI integration** — `ui/EditMenuContextFactory` + `EditMenuContext` add the "Edit in ONLYOFFICE" / convert menu items to file entries; `ui/EditToolbarContributorContext` adds the folder-level "create" item; `ui/CreateMVCRenderCommand` + `CreateMVCActionCommand` implement `mvc.command.name=/document_library/create_onlyoffice` registered against `DLPortletKeys.DOCUMENT_LIBRARY{,_ADMIN}`; `ui/OnlyofficePreviewRendererProvider` is a `DLPreviewRendererProvider` that reports the SDK's viewable formats via `getMimeTypes()` and outranks the default one with `service.ranking=100`.
- **Desktop-app support** — `api/OnlyOfficeDesktopLogin` and `api/OnlyOfficeStatus` are HTTP-whiteboard servlets under `/onlyoffice/...`; `dynamic/DesktopJSDynamicInclude` injects `js/desktop.js` into the portal `top_head` only when the User-Agent contains `AscDesktopEditor`.

### Configuration

`config/OnlyOfficeConfiguration` is a metatype `@ObjectClassDefinition` surfaced in System Settings → Platform → Connectors (labels localized through `content/Language`). Two components read the same `configurationPid`: `OnlyOfficeConfigManager` (for JSPs/legacy callers) and `SettingsManagerImpl` (for the SDK). Adding a setting means touching the annotation, the `getSetting` switch, and `content/Language*.properties`.

## Conventions enforced by the build

- Every `.java` file must start verbatim with `onlyoffice.header` (Apache 2.0 block, current year). Checkstyle's `Header` module fails otherwise; the year is bumped repo-wide at the start of a year.
- 120-char lines, no trailing whitespace, no tabs, no star imports, `final` on method parameters (`FinalParameters`), `DeclarationOrder` respected. `checkstyle-suppressions.xml` waives only the Javadoc and `DesignForExtension` checks — so Javadoc is optional but everything else is not.
- `checkstyle.header.file` is set in the `standalone` profile (active by default); a build with that profile disabled cannot resolve the header path.
- Lombok is available (`provided`) and used sparingly — `@Data` on DTOs, `@SneakyThrows` where the SDK/Liferay signatures conflict.
- Commits follow Conventional Commits (`build(deps):`, `docs:`, `feat:`, …).
