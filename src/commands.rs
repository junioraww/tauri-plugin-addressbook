use tauri::{command, AppHandle, Runtime};

use crate::{AddressBookExt, PermissionStatus, ReadContactsResponse, Result};

#[command]
pub(crate) async fn check_permission<R: Runtime>(app: AppHandle<R>) -> Result<PermissionStatus> {
    app.addressbook().check_permission()
}

#[command]
pub(crate) async fn request_permission<R: Runtime>(app: AppHandle<R>) -> Result<PermissionStatus> {
    app.addressbook().request_permission()
}

#[command]
pub(crate) async fn read_contacts<R: Runtime>(app: AppHandle<R>) -> Result<ReadContactsResponse> {
    app.addressbook().read_contacts()
}
