package app.morphe.patches.facebook.ads.reels

import app.morphe.patches.shared.compat.AppCompatibilities
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.returnEarly

private const val RESOLVE_ERROR =
    "Failed to resolve fingerprint. Universal (non-split) Facebook APKs from APKMirror are not " +
        "supported due to heavy Redex obfuscation. Please download the split APK bundle (.apkm) " +
        "and merge it with AntiSplit-M, or patch the split bundle directly."

@Suppress("unused")
val hideReelsFeedAdsPatch = bytecodePatch(
    name = "Hide in-feed Reels ads",
    description = "Removes sponsored cards from the in-feed horizontal Reels tray in the news " +
        "feed, while keeping the organic reels in the tray.",
) {
    compatibleWith(AppCompatibilities.FACEBOOK)

    execute {
        try {
            // FBShortsSponsoredPool.A0V(..) returns the sponsored reel unit to splice into the
            // tray. Returning null makes the caller take its own built-in "no ad" branch
            // (it null-checks the result), so the ad card is never inserted and organic reels
            // are unaffected.
            SponsoredReelsAdPlacerFingerprint.method.addInstructions(
                0,
                """
                const/4 v0, 0x0
                return-object v0
                """.trimIndent(),
            )
        } catch (e: Exception) {
            throw IllegalStateException(RESOLVE_ERROR, e)
        }
    }
}

@Suppress("unused")
val hideReelsBannerAdsPatch = bytecodePatch(
    name = "Hide Reels banner ads",
    description = "Blocks the in-player \"Brand • Ad\" banner-ad overlay fetch shown on top of " +
        "organic reels in the Reels player.",
) {
    compatibleWith(AppCompatibilities.FACEBOOK)

    execute {
        try {
            ReelsBannerAdsFetchRunnableFingerprint.method.returnEarly()
        } catch (e: Exception) {
            throw IllegalStateException(RESOLVE_ERROR, e)
        }
    }
}
