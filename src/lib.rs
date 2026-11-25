use tauri::{
    plugin::{Builder, TauriPlugin},
    Manager, Runtime,
};

pub use models::*;

#[cfg(desktop)]
mod desktop;
#[cfg(mobile)]
mod mobile;

mod commands;
mod error;
mod models;

pub use error::{Error, Result};

#[cfg(desktop)]
use desktop::AddressBook;
#[cfg(mobile)]
use mobile::AddressBook;

pub trait AddressBookExt<R: Runtime> {
    fn addressbook(&self) -> &AddressBook<R>;
}

impl<R: Runtime, T: Manager<R>> AddressBookExt<R> for T {
    fn addressbook(&self) -> &AddressBook<R> {
        self.state::<AddressBook<R>>().inner()
    }
}

#[must_use]
pub fn init<R: Runtime>() -> TauriPlugin<R> {
    Builder::new("addressbook")
        .invoke_handler(tauri::generate_handler![
            commands::check_permission,
            commands::request_permission,
            commands::read_contacts,
        ])
        .setup(|app, api| {
            #[cfg(mobile)]
            let addressbook = mobile::init(app, api)?;
            #[cfg(desktop)]
            let addressbook = desktop::init(app, api)?;
            app.manage(addressbook);
            Ok(())
        })
        .build()
}
