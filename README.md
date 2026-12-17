# Zoho Creator Language Server

> **Beta (1.0.1-beta).** This project is in beta: features, MCP tool names and outputs may change
> between releases, and some validations may report false positives. Feedback and issue reports are welcome.

A [Language Server Protocol](https://microsoft.github.io/language-server-protocol/) (LSP) server for
**Zoho Creator** applications written as code: Deluge scripts and the Creator application definition
files (`.ds`), Design Studio pages (`.dscript`), and page snippets (`.zml`, `.dshtml`). The same engine
is also exposed as a [Model Context Protocol](https://modelcontextprotocol.io/) (MCP) server, so AI
assistants can validate and explore a Creator application.

It is built on [Eclipse LSP4J](https://github.com/eclipse-lsp4j/lsp4j) and an
[ANTLR 4](https://www.antlr.org/) grammar for Deluge.

## Features

**LSP**
- Diagnostics: syntax errors, plus cross-file validation of forms, fields, reports, workflows,
  pages, permissions, schedules, blueprints, approvals, custom APIs and connections. Diagnostics are
  re-checked when a file they depend on changes.
- Completion and signature help for Deluge built-in functions, tasks, fields and forms
- Hover, go to declaration / definition, find references, document symbols
- Rename and quick-fix code actions
- Workspace folder support and file-watcher driven re-validation

**MCP tools**

| Tool | Description |
|---|---|
| `deluge/listApps` | Lists the Creator applications found in the workspace, with their forms |
| `deluge/listForms` | Lists forms with their fields as structured JSON (filter by app / form) |
| `deluge/getFormFields` | Gives a compact text summary of forms and fields (type, required, lookup target) |
| `deluge/getDiagnostics` | Returns all errors and warnings in an application, as saved on disk (`fullScan` re-validates everything) |
| `deluge/listProfiles` | Lists the permission profiles defined in the application |
| `deluge/applicationGraph` | Returns the application graph filtered to what a profile can access |
| `deluge/applicationPlainGraph` | Returns forms, reports, workflows and pages as a JSON graph |
| `deluge/applicationFullGraph` | Returns the full application graph, with cross-references for every script |

## Project layout

```
grammar/      Deluge v1 ANTLR grammars + parser support classes   → delugev1javaimpl-1.0.1-beta.jar
  src/main/antlr/DelugeV1{Lexer,Parser,ExpressionParser,ApplicationParser}.g4
langserver/   LSP implementation and MCP server                  → delugeLanguageServer-1.0.1-beta.jar
  src/main/java/com/zoho/deluge/langserver/…   validators, providers, symbol table
  src/main/java/com/zoho/deluge/mcp/…          MCP tools
  src/main/resources/                          built-in function metadata, schemas
extension/    stdio launchers used by editor / AI clients        → delugeExtension-1.0.1-beta.jar
gradle/libs.versions.toml                      dependency versions
```

The parser classes are generated from the `.g4` grammars at build time. They are not checked in.

## Requirements

- JDK 21
- Internet access to Maven Central for the first build. The Gradle wrapper downloads Gradle itself.

## Build

```sh
./gradlew build
```

This produces a single runnable jar with everything bundled:

```
build/release/zoho-creator-language-server-1.0.1-beta.jar
```

The module jars and their runtime dependencies are also collected into `build/lsp/dependency/`:

```
delugeExtension-1.0.1-beta.jar        org.eclipse.lsp4j-0.23.1.jar
delugeLanguageServer-1.0.1-beta.jar   org.eclipse.lsp4j.jsonrpc-0.23.1.jar
delugev1javaimpl-1.0.1-beta.jar       gson-2.13.1.jar
antlr4-runtime-4.13.1.jar        json-20260814.jar
error_prone_annotations-2.38.0.jar
```

To refresh only that folder, run `./gradlew lspDependency`.

## Releases

Each [GitHub Release](../../releases) has one asset, `zoho-creator-language-server-<version>.jar`. It is a
single runnable jar that bundles the language server, the Deluge parser and all third-party dependencies.

A release is built by `.github/workflows/release.yml`. To publish one, set `version` in
`build.gradle.kts`, then push a matching tag, for example `git tag v1.0.1-beta && git push origin v1.0.1-beta`.
You can also run the workflow manually from the Actions tab. Versions with a suffix such as `-beta` are marked as pre-releases.

## Run

Both launchers talk over **stdin/stdout** using `Content-Length` framed JSON-RPC messages.

**LSP + MCP on one stream (default).** The single jar starts the merged launcher:

```sh
java -jar zoho-creator-language-server-1.0.1-beta.jar
```

Each incoming message is routed by its method: `tools/*`, `resources/*`, `prompts/*`, `ping` and an MCP
`initialize` go to the MCP server, and everything else goes to the language server. Both share one
workspace and symbol table.

**LSP only**

```sh
java -cp zoho-creator-language-server-1.0.1-beta.jar com.zoho.deluge.extension.DelugeLanguageStdioLauncher
```

Logs are written to stderr, so stdout only carries protocol messages.

Open the folder containing your Creator application as the workspace. The server discovers
applications from their on-disk layout: `app-settings.ds`, `components/<form>/form|reports|workflows/`,
`pages/`, `devices/`, `permissions/`, `library/` and `common/`.

## Dependencies

All dependencies come from Maven Central. Versions are kept in `gradle/libs.versions.toml`.

| Library | Version |
|---|---|
| `org.eclipse.lsp4j:org.eclipse.lsp4j` / `org.eclipse.lsp4j.jsonrpc` | 0.23.1 |
| `org.antlr:antlr4-runtime` (and `org.antlr:antlr4` tool at build time) | 4.13.1 |
| `com.google.code.gson:gson` | 2.13.1 |
| `org.json:json` | 20260814 |
