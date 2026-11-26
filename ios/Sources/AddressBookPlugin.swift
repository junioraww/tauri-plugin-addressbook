import Contacts
import Foundation
import Tauri
import UIKit

class AddressBookPlugin: Plugin {
  private let store = CNContactStore()

  private func isAuthorized(_ status: CNAuthorizationStatus) -> Bool {
    if status == .authorized {
      return true
    }
    if #available(iOS 18.0, *), status == .limited {
      return true
    }
    return false
  }

  @objc public func checkPermission(_ invoke: Invoke) {
    let status = CNContactStore.authorizationStatus(for: .contacts)
    let (state, canAskAgain): (String, Bool) = {
      if isAuthorized(status) {
        return ("granted", true)
      }
      switch status {
      case .notDetermined:
        return ("prompt", true)
      case .denied, .restricted:
        return ("denied", false)
      default:
        return ("denied", false)
      }
    }()
    invoke.resolve([
      "state": state,
      "canAskAgain": canAskAgain
    ])
  }

  @objc public func requestPermission(_ invoke: Invoke) {
    let status = CNContactStore.authorizationStatus(for: .contacts)
    if isAuthorized(status) {
      invoke.resolve(["state": "granted", "canAskAgain": true])
      return
    }
    store.requestAccess(for: .contacts) { granted, _ in
      invoke.resolve([
        "state": granted ? "granted" : "denied",
        "canAskAgain": false
      ])
    }
  }

  @objc public func readContacts(_ invoke: Invoke) {
    let status = CNContactStore.authorizationStatus(for: .contacts)
    guard isAuthorized(status) else {
      invoke.reject("Contacts permission not granted")
      return
    }

    DispatchQueue.global(qos: .userInitiated).async {
      let keys: [CNKeyDescriptor] = [
        CNContactIdentifierKey as CNKeyDescriptor,
        CNContactGivenNameKey as CNKeyDescriptor,
        CNContactFamilyNameKey as CNKeyDescriptor,
        CNContactPhoneNumbersKey as CNKeyDescriptor,
        CNContactThumbnailImageDataKey as CNKeyDescriptor,
        CNContactImageDataAvailableKey as CNKeyDescriptor
      ]
      let request = CNContactFetchRequest(keysToFetch: keys)
      request.sortOrder = .givenName

      var entries: [[String: Any]] = []
      do {
        try self.store.enumerateContacts(with: request) { contact, _ in
          guard !contact.phoneNumbers.isEmpty else { return }
          let first = contact.givenName.trimmingCharacters(in: .whitespacesAndNewlines)
          let last = contact.familyName.trimmingCharacters(in: .whitespacesAndNewlines)
          let fullName = [first, last].filter { !$0.isEmpty }.joined(separator: " ")

          var avatarDataUrl: String? = nil
          if contact.imageDataAvailable, let data = contact.thumbnailImageData, data.count <= 128 * 1024 {
            avatarDataUrl = "data:image/jpeg;base64,\(data.base64EncodedString())"
          }

          for labeled in contact.phoneNumbers {
            let phone = labeled.value.stringValue.trimmingCharacters(in: .whitespacesAndNewlines)
            if phone.isEmpty { continue }
            var item: [String: Any] = [
              "id": "\(contact.identifier):\(phone)",
              "displayName": fullName.isEmpty ? phone : fullName,
              "firstName": first.isEmpty ? (fullName.isEmpty ? phone : fullName) : first,
              "phone": phone
            ]
            if !last.isEmpty {
              item["lastName"] = last
            }
            if let avatar = avatarDataUrl {
              item["avatarDataUrl"] = avatar
            }
            entries.append(item)
          }
        }
        invoke.resolve(["contacts": entries])
      } catch {
        invoke.reject("Failed to read contacts: \(error.localizedDescription)")
      }
    }
  }
}

@_cdecl("init_plugin_addressbook")
func initPlugin() -> Plugin {
  return AddressBookPlugin()
}
