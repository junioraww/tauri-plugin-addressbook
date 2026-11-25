# tauri-plugin-addressbook

A Tauri v2 plugin for requesting contacts permission and reading address book entries (names, phone numbers, and thumbnail avatars) on Android and iOS. On desktop targets, commands return `unsupported` / empty lists.

## Installation

Add the plugin to `src-tauri/Cargo.toml`:

```toml
[dependencies]
tauri-plugin-addressbook = { git = "https://github.com/junioraww/tauri-plugin-addressbook.git", branch = "main" }
```

Register it in `src-tauri/src/lib.rs`:

```rust
tauri::Builder::default()
    .plugin(tauri_plugin_addressbook::init())
```

## Permissions

Add `"addressbook:default"` to your mobile capability file (`src-tauri/capabilities/mobile.json`):

```json
{
  "identifier": "mobile-capability",
  "platforms": ["android", "iOS"],
  "windows": ["main"],
  "permissions": [
    "addressbook:default"
  ]
}
```

### Platform Setup

- **Android:** `READ_CONTACTS` is declared in the plugin's `AndroidManifest.xml` and merged automatically.
- **iOS:** Add `NSContactsUsageDescription` to your app's `Info.plist`.

## Usage

```js
import { invoke } from "@tauri-apps/api/core";

const status = await invoke("plugin:addressbook|check_permission");
// { state: "granted" | "denied" | "prompt" | "unsupported", canAskAgain: boolean }

if (status.state !== "granted") {
  await invoke("plugin:addressbook|request_permission");
}

const { contacts } = await invoke("plugin:addressbook|read_contacts");
// contacts: Array<{ id, displayName, firstName, lastName?, phone, avatarDataUrl? }>
```
