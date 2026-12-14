/*
 * Adds Google Maps "Share" link hosts (maps.app.goo.gl, app.goo.gl) to the app's
 * existing web-link intent-filter so those links open in this patched Maps app
 * instead of falling through to a browser.
 *
 * Google Maps' current Share button produces maps.app.goo.gl links, but neither the
 * stock Maps manifest nor the common side-by-side clones declare that host, so Android
 * cannot route it to the app. This patch adds it to the canonical https web-link filter.
 */
package app.morphe.patches.googlemaps.links

import app.morphe.patches.shared.compat.AppCompatibilities
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import org.w3c.dom.Element

@Suppress("unused")
val openShareLinksInAppPatch = resourcePatch(
    name = "Open Maps share links in-app",
    description = "Routes Google Maps \"Share\" links (maps.app.goo.gl / app.goo.gl) to this " +
        "patched Maps app instead of the browser, by adding them to its web-link intent-filter.",
) {
    compatibleWith(AppCompatibilities.GOOGLE_MAPS)

    execute {
        val hostsToAdd = listOf("maps.app.goo.gl", "app.goo.gl")

        document("AndroidManifest.xml").use { manifest ->
            val filters = manifest.getElementsByTagName("intent-filter")
            var hostsAdded = 0

            for (i in 0 until filters.length) {
                val filter = filters.item(i) as? Element ?: continue
                val dataNodes = filter.getElementsByTagName("data")

                var handlesHttps = false
                var declaresGooGl = false
                val existingHosts = HashSet<String>()

                for (j in 0 until dataNodes.length) {
                    val data = dataNodes.item(j) as? Element ?: continue
                    if (data.getAttribute("android:scheme") == "https") handlesHttps = true
                    val host = data.getAttribute("android:host")
                    if (host.isNotEmpty()) existingHosts.add(host)
                    if (host == "goo.gl") declaresGooGl = true
                }

                // Only extend the canonical web-link filter: one that already serves https
                // and already declares the Google short-link host. Never touch other filters.
                if (handlesHttps && declaresGooGl) {
                    for (host in hostsToAdd) {
                        if (host !in existingHosts) {
                            val data = manifest.createElement("data")
                            data.setAttribute("android:scheme", "https")
                            data.setAttribute("android:host", host)
                            filter.appendChild(data)
                            hostsAdded++
                        }
                    }
                }
            }

            if (hostsAdded == 0) {
                throw PatchException(
                    "Could not find the Maps web-link intent-filter to extend " +
                        "(expected an https filter already declaring host \"goo.gl\"). " +
                        "The target Maps version may structure its link filters differently.",
                )
            }
        }
    }
}
