package com.darkwisp.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import com.darkwisp.app.nostr.catalogUrl

/** Android Custom Tabs protocol. The browser owns the page, cookies and origin
 * indicator. No WebView bridge, account identifier, signer or wallet access.
 * Browsers without Custom Tabs support handle the ordinary HTTPS intent. */
internal fun openCatalog(context: Context, link: String) {
    val safe = catalogUrl(link) ?: return
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safe)).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        putExtras(Bundle().apply { putBinder("android.support.customtabs.extra.SESSION", null) })
        putExtra("android.support.customtabs.extra.TITLE_VISIBILITY", 1)
        putExtra("android.support.customtabs.extra.SHARE_MENU_ITEM", true)
    }
    try {
        context.startActivity(intent)
    } catch (_: android.content.ActivityNotFoundException) {
        Toast.makeText(context,  "Bancarella ⚠", Toast.LENGTH_SHORT).show()
    } catch (_: SecurityException) {
        Toast.makeText(context,  "Bancarella ⚠", Toast.LENGTH_SHORT).show()
    }
}
