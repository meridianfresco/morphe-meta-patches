/*
 * Forked from:
 * https://gitlab.com/ReVanced/revanced-patches/-/blob/main/patches/src/main/kotlin/app/revanced/patches/facebook/ads/mainfeed/HideSponsoredStoriesPatch.kt
 *
 * Reworked for Facebook katana. The upstream ReVanced approach (synthesize a `getSponsoredData`
 * helper from IDs pulled by a loose "template method" fingerprint, gated on `instance-of
 * GraphQLStory`) still *resolves* on newer builds but does NOT hide feed ads on-device — the
 * template fingerprint yields the wrong IDs and feed ad units are not all GraphQLStory.
 *
 * Instead we inject the field-level ad-data probe proven on-device: in the StoryVisibility
 * getter, if the unit carries the sponsored/ad sub-model
 * (BaseModelWithTree.getCachedModel(fieldId, adModelClass, typeId) != null) force visibility
 * "GONE". Those three values are Redex-assigned and change between app versions, and the ad
 * model has no stable name to fingerprint, so they are kept in a per-version table (see
 * FEED_AD_IDS). To support a new app version: find GraphQLStory's ad getter (a
 * `getCachedModel(I, <adModel>, I)` call) in that build, read its two int consts + const-class,
 * add an entry below, and add the version to AppCompatibilities.FACEBOOK.
 */
package app.morphe.patches.facebook.ads.mainfeed

import app.morphe.patches.shared.compat.AppCompatibilities
import app.morphe.patcher.extensions.InstructionExtensions.addInstructionsWithLabels
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch

/** Per-version feed ad-data identifiers: versionName -> (fieldId, adModelClassDescriptor, typeId). */
private val FEED_AD_IDS: Map<String, Triple<Int, String, Int>> = mapOf(
    "589.0.0.103.55" to Triple(-0x7ec7d10, "LX/04NV;", 0x1456568f),
)

@Suppress("unused")
val hideSponsoredStoriesPatch = bytecodePatch("Hide 'Sponsored Stories'") {
    compatibleWith(AppCompatibilities.FACEBOOK)

    execute {
        val version = packageMetadata.versionName
        val (fieldId, adModelClass, typeId) = FEED_AD_IDS[version]
            ?: throw PatchException(
                "Hide 'Sponsored Stories': feed ad-data IDs are not known for katana $version. " +
                    "Derive them from GraphQLStory's getCachedModel(I, <adModel>, I) ad getter and " +
                    "add an entry to FEED_AD_IDS (and the version to AppCompatibilities.FACEBOOK).",
            )

        val storyVisibilityMatch = try {
            GetStoryVisibilityMethodMatchFingerprint
        } catch (e: Exception) {
            throw PatchException(
                "Failed to resolve the StoryVisibility fingerprint. Universal (non-split) Facebook " +
                    "APKs from APKMirror are not supported due to heavy Redex obfuscation. Patch the " +
                    "split APK bundle (.apkm) instead.",
                e,
            )
        }

        // Probe the unit for its sponsored/ad sub-model; if present, force visibility "GONE"
        // (hijacking Facebook's own hide-ad channel), otherwise fall through unchanged.
        val insertionIndex = storyVisibilityMatch.instructionMatches.first().index
        storyVisibilityMatch.method.addInstructionsWithLabels(
            insertionIndex,
            """
            instance-of v0, p0, Lcom/facebook/graphql/modelutil/BaseModelWithTree;
            if-eqz v0, :resume_normal
            move-object v1, p0
            check-cast v1, Lcom/facebook/graphql/modelutil/BaseModelWithTree;
            const-class v2, $adModelClass
            const v3, $typeId
            const v0, $fieldId
            invoke-virtual {v1, v0, v2, v3}, Lcom/facebook/graphql/modelutil/BaseModelWithTree;->getCachedModel(ILjava/lang/Class;I)Lcom/facebook/graphql/modelutil/BaseModelWithTree;
            move-result-object v0
            if-eqz v0, :resume_normal
            const-string v0, "GONE"
            return-object v0
            :resume_normal
            nop
            """.trimIndent(),
        )
    }
}
