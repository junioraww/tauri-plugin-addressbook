use serde::de::DeserializeOwned;
use tauri::{plugin::PluginApi, AppHandle, Runtime};

use crate::{PermissionStatus, ReadContactsResponse, Result};

pub fn init<R: Runtime, C: DeserializeOwned>(
    app: &AppHandle<R>,
    _api: PluginApi<R, C>,
) -> Result<AddressBook<R>> {
    Ok(AddressBook(app.clone()))
}

pub struct AddressBook<R: Runtime>(AppHandle<R>);

impl<R: Runtime> AddressBook<R> {
    pub fn check_permission(&self) -> Result<PermissionStatus> {
        Ok(PermissionStatus {
            state: "unsupported".to_string(),
            can_ask_again: false,
        })
    }

    pub fn request_permission(&self) -> Result<PermissionStatus> {
        Ok(PermissionStatus {
            state: "unsupported".to_string(),
            can_ask_again: false,
        })
    }

    pub fn read_contacts(&self) -> Result<ReadContactsResponse> {
        Ok(ReadContactsResponse {
            contacts: Vec::new(),
        })
    }
}
