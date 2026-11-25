use serde::de::DeserializeOwned;
use tauri::{
    plugin::{PluginApi, PluginHandle},
    AppHandle, Runtime,
};

use crate::{PermissionStatus, ReadContactsResponse, Result};

#[cfg(target_os = "android")]
const PLUGIN_IDENTIFIER: &str = "app.tauri.addressbook";

#[cfg(target_os = "ios")]
tauri::ios_plugin_binding!(init_plugin_addressbook);

pub fn init<R: Runtime, C: DeserializeOwned>(
    _app: &AppHandle<R>,
    api: PluginApi<R, C>,
) -> Result<AddressBook<R>> {
    #[cfg(target_os = "android")]
    let handle = api.register_android_plugin(PLUGIN_IDENTIFIER, "AddressBookPlugin")?;
    #[cfg(target_os = "ios")]
    let handle = api.register_ios_plugin(init_plugin_addressbook)?;
    Ok(AddressBook(handle))
}

pub struct AddressBook<R: Runtime>(PluginHandle<R>);

impl<R: Runtime> AddressBook<R> {
    pub fn check_permission(&self) -> Result<PermissionStatus> {
        self.0
            .run_mobile_plugin("checkPermission", ())
            .map_err(Into::into)
    }

    pub fn request_permission(&self) -> Result<PermissionStatus> {
        self.0
            .run_mobile_plugin("requestPermission", ())
            .map_err(Into::into)
    }

    pub fn read_contacts(&self) -> Result<ReadContactsResponse> {
        self.0
            .run_mobile_plugin("readContacts", ())
            .map_err(Into::into)
    }
}
