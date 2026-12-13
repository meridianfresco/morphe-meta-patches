/*
 * Forked from:
 * https://gitlab.com/ReVanced/revanced-patches/-/blob/main/patches/src/main/kotlin/app/revanced/patches/facebook/ads/mainfeed/Fingerprints.kt
 */
package app.morphe.patches.facebook.ads.mainfeed

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.OpcodesFilter
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode

/**
 * Locates the StoryVisibility getter (a static `(model) -> String` that routes on the unit
 * type via a run of `instance-of` / `if-nez` checks). HideSponsoredStoriesPatch injects the
 * v589 ad-data probe at the head of this method.
 */
internal object GetStoryVisibilityMethodMatchFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    returnType = "Ljava/lang/String;",
    filters = OpcodesFilter.opcodesToFilters(
        Opcode.INSTANCE_OF,
        Opcode.IF_NEZ,
        Opcode.CONST,
    ),
    custom = { method, _ ->
        val impl = method.implementation
        if (impl == null) {
            false
        } else {
            val instructions = impl.instructions
            val instanceOfCount = instructions.count { it.opcode == Opcode.INSTANCE_OF }
            val ifNezCount = instructions.count { it.opcode == Opcode.IF_NEZ }
            val constCount =
                instructions.count { it.opcode == Opcode.CONST || it.opcode == Opcode.CONST_STRING }
            instanceOfCount >= 3 && ifNezCount >= 3 && constCount >= 1
        }
    },
)
