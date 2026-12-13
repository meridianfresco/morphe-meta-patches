package app.morphe.patches.facebook.ads.reels

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.iface.value.StringEncodedValue

/**
 * In-feed Reels tray sponsored-card placer.
 *
 * `FBShortsSponsoredPool` places a sponsored reel into the horizontal in-feed Reels tray,
 * one slot at a time, via its public per-slot method:
 *
 *     public final A0V(LX/03Pk;LX/03V5;Ljava/util/List;I)LX/06UC;
 *
 * The class carries no `__redex_internal_original_name`, so it is anchored by the stable
 * English debug string it logs on placement reconciliation
 * ("UIIndex/PlacementIndices out of sync VesSize=%d, ..."), combined with the placer's
 * distinctive signature: two obfuscated object params, a `java.util.List`, an `int`,
 * returning an (obfuscated) object. This combination is unique in the APK.
 *
 * The caller null-checks the returned unit (`if-nez`) and simply skips placement when it is
 * null, so forcing a null return cleanly drops the ad while leaving organic reels untouched.
 */
internal object SponsoredReelsAdPlacerFingerprint : Fingerprint(
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    returnType = "L",
    parameters = listOf("L", "L", "Ljava/util/List;", "I"),
    custom = { _, classDef ->
        classDef.methods.any { method ->
            method.implementation?.instructions?.any { instruction ->
                instruction is ReferenceInstruction &&
                    (instruction.reference as? StringReference)?.string
                        ?.startsWith("UIIndex/PlacementIndices out of sync") == true
            } == true
        }
    },
)

/**
 * In-player Reels banner-ad fetch runnable.
 *
 * `ReelsBannerAdsFetchHelper$fetchBannerAds$fetchBannerAdsRunnable$1.run()` kicks off the
 * GraphQL fetch for the "Brand • Ad" banner-ad overlay card shown on top of organic reels.
 * Anchored by its retained `__redex_internal_original_name` (same technique as the story-ad
 * patch). Making `run()` return early blocks the banner-ad fetch.
 */
internal object ReelsBannerAdsFetchRunnableFingerprint : Fingerprint(
    returnType = "V",
    parameters = listOf(),
    custom = { method, classDef ->
        method.name == "run" &&
            classDef.fields.any { field ->
                field.name == "__redex_internal_original_name" &&
                    (field.initialValue as? StringEncodedValue)?.value ==
                        "ReelsBannerAdsFetchHelper\$fetchBannerAds\$fetchBannerAdsRunnable\$1"
            }
    },
)
