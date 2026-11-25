package app.tauri.addressbook

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.util.Base64
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import app.tauri.PermissionState
import app.tauri.annotation.Command
import app.tauri.annotation.Permission
import app.tauri.annotation.PermissionCallback
import app.tauri.annotation.TauriPlugin
import app.tauri.plugin.Invoke
import app.tauri.plugin.JSArray
import app.tauri.plugin.JSObject
import app.tauri.plugin.Plugin

@TauriPlugin(
    permissions = [
        Permission(strings = [Manifest.permission.READ_CONTACTS], alias = "contacts")
    ]
)
class AddressBookPlugin(private val activity: Activity) : Plugin(activity) {

    @Command
    fun checkPermission(invoke: Invoke) {
        val granted = ContextCompat.checkSelfPermission(
            activity,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        val state = if (granted) "granted" else getPermissionState("contacts").toString().lowercase()
        val canAskAgain = if (granted) {
            true
        } else {
            ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.READ_CONTACTS
            ) || state == "prompt"
        }
        val ret = JSObject()
        ret.put("state", state)
        ret.put("canAskAgain", canAskAgain)
        invoke.resolve(ret)
    }

    @Command
    fun requestPermission(invoke: Invoke) {
        val granted = ContextCompat.checkSelfPermission(
            activity,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val ret = JSObject()
            ret.put("state", "granted")
            ret.put("canAskAgain", true)
            invoke.resolve(ret)
            return
        }
        requestPermissionForAlias("contacts", invoke, "onContactsPermissionResult")
    }

    @PermissionCallback
    private fun onContactsPermissionResult(invoke: Invoke) {
        val granted = getPermissionState("contacts") == PermissionState.GRANTED ||
            ContextCompat.checkSelfPermission(
                activity,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
        val state = if (granted) "granted" else "denied"
        val canAskAgain = if (granted) {
            true
        } else {
            ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.READ_CONTACTS
            )
        }
        val ret = JSObject()
        ret.put("state", state)
        ret.put("canAskAgain", canAskAgain)
        invoke.resolve(ret)
    }

    @Command
    fun readContacts(invoke: Invoke) {
        val granted = ContextCompat.checkSelfPermission(
            activity,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            invoke.reject("Contacts permission not granted")
            return
        }

        Thread {
            try {
                val entries = queryDeviceContacts()
                val ret = JSObject()
                ret.put("contacts", entries)
                invoke.resolve(ret)
            } catch (e: Exception) {
                invoke.reject("Failed to read contacts: ${e.message}")
            }
        }.start()
    }

    private data class ContactBucket(
        val id: String,
        var displayName: String = "",
        var firstName: String = "",
        var lastName: String? = null,
        var photoThumbUri: String? = null,
        val phones: LinkedHashSet<String> = linkedSetOf()
    )

    private fun queryDeviceContacts(): JSArray {
        val resolver = activity.contentResolver
        val projection = arrayOf(
            ContactsContract.Data.CONTACT_ID,
            ContactsContract.Data.MIMETYPE,
            ContactsContract.Data.DISPLAY_NAME,
            ContactsContract.Data.DATA1,
            ContactsContract.Data.DATA2,
            ContactsContract.Data.DATA3,
            ContactsContract.Data.PHOTO_THUMBNAIL_URI
        )
        val selection = "${ContactsContract.Data.MIMETYPE} IN (?, ?)"
        val selectionArgs = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
        )
        val sortOrder = "${ContactsContract.Data.DISPLAY_NAME} ASC"

        val buckets = linkedMapOf<String, ContactBucket>()

        resolver.query(
            ContactsContract.Data.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            val idxId = cursor.getColumnIndex(ContactsContract.Data.CONTACT_ID)
            val idxMime = cursor.getColumnIndex(ContactsContract.Data.MIMETYPE)
            val idxDisplay = cursor.getColumnIndex(ContactsContract.Data.DISPLAY_NAME)
            val idxData1 = cursor.getColumnIndex(ContactsContract.Data.DATA1)
            val idxData2 = cursor.getColumnIndex(ContactsContract.Data.DATA2)
            val idxData3 = cursor.getColumnIndex(ContactsContract.Data.DATA3)
            val idxPhoto = cursor.getColumnIndex(ContactsContract.Data.PHOTO_THUMBNAIL_URI)

            while (cursor.moveToNext()) {
                val contactId = cursor.getString(idxId) ?: continue
                val bucket = buckets.getOrPut(contactId) { ContactBucket(contactId) }

                val display = if (idxDisplay >= 0) cursor.getString(idxDisplay) else null
                if (!display.isNullOrBlank() && bucket.displayName.isBlank()) {
                    bucket.displayName = display.trim()
                }

                val thumb = if (idxPhoto >= 0) cursor.getString(idxPhoto) else null
                if (!thumb.isNullOrBlank() && bucket.photoThumbUri == null) {
                    bucket.photoThumbUri = thumb
                }

                val mime = if (idxMime >= 0) cursor.getString(idxMime) else null
                when (mime) {
                    ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                        val number = if (idxData1 >= 0) cursor.getString(idxData1) else null
                        if (!number.isNullOrBlank()) {
                            bucket.phones.add(number.trim())
                        }
                    }
                    ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> {
                        val given = if (idxData2 >= 0) cursor.getString(idxData2) else null
                        val family = if (idxData3 >= 0) cursor.getString(idxData3) else null
                        if (!given.isNullOrBlank() && bucket.firstName.isBlank()) {
                            bucket.firstName = given.trim()
                        }
                        if (!family.isNullOrBlank() && bucket.lastName.isNullOrBlank()) {
                            bucket.lastName = family.trim()
                        }
                    }
                }
            }
        }

        val result = JSArray()
        for (bucket in buckets.values) {
            if (bucket.phones.isEmpty()) continue
            val avatarDataUrl = bucket.photoThumbUri?.let { readThumbAsDataUrl(it) }
            val resolvedFirst = bucket.firstName.ifBlank { bucket.displayName }
            val resolvedDisplay = bucket.displayName.ifBlank {
                listOfNotNull(resolvedFirst.takeIf { it.isNotBlank() }, bucket.lastName).joinToString(" ")
            }

            for (phone in bucket.phones) {
                val obj = JSObject()
                obj.put("id", "${bucket.id}:$phone")
                obj.put("displayName", resolvedDisplay.ifBlank { phone })
                obj.put("firstName", resolvedFirst.ifBlank { phone })
                if (!bucket.lastName.isNullOrBlank()) {
                    obj.put("lastName", bucket.lastName)
                }
                obj.put("phone", phone)
                if (avatarDataUrl != null) {
                    obj.put("avatarDataUrl", avatarDataUrl)
                }
                result.put(obj)
            }
        }
        return result
    }

    private fun readThumbAsDataUrl(uriString: String): String? {
        return try {
            val uri = Uri.parse(uriString)
            activity.contentResolver.openInputStream(uri)?.use { stream ->
                val bytes = stream.readBytes()
                if (bytes.isEmpty() || bytes.size > 128 * 1024) return null
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                "data:image/jpeg;base64,$b64"
            }
        } catch (_: Exception) {
            null
        }
    }
}
